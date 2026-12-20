import test from 'node:test';
import assert from 'node:assert/strict';
import { TsoroServerArbiter, ABANDON_TIMEOUT_MS } from './arbiter.mjs';
import { createInitialDraftState, getLegalDraftMoves } from './engines/draftEngine.mjs';
import { createInitialYematatuState } from './engines/yematatuEngine.mjs';
import { createInitialYemutwelveState } from './engines/yemutwelveEngine.mjs';

// Atomic single-writer in-memory transactional store simulating Firestore optimistic concurrency.
function createInMemoryStore() {
  const docs = new Map();
  let chain = Promise.resolve();

  return {
    docs,
    runTransaction(fn) {
      const next = chain.then(async () => {
        const snapshot = new Map([...docs.entries()].map(([k, v]) => [k, structuredClone(v)]));
        const writes = [];
        const tx = {
          async get(path) {
            return snapshot.has(path) ? structuredClone(snapshot.get(path)) : null;
          },
          async query(collectionPrefix, predicate) {
            const out = [];
            for (const [k, v] of snapshot.entries()) {
              if (k.startsWith(`${collectionPrefix}/`) && !k.slice(collectionPrefix.length + 1).includes('/')) {
                if (predicate(v)) out.push(structuredClone(v));
              }
            }
            return out;
          },
          set(path, data) {
            writes.push({ op: 'set', path, data: structuredClone(data) });
          },
          delete(path) {
            writes.push({ op: 'delete', path });
          }
        };
        const result = await fn(tx);
        for (const w of writes) {
          if (w.op === 'set') docs.set(w.path, w.data);
          else docs.delete(w.path);
        }
        return result;
      });
      chain = next.catch(() => {});
      return next;
    }
  };
}

test('server ignores forged board, scores, and winner on TSORO_FOUR_ROW move', async () => {
  const store = createInMemoryStore();
  let now = 1_700_000_000_000;
  const arbiter = new TsoroServerArbiter(store, () => now);

  const room = await arbiter.createRoom('host1', { gameId: 'TSORO_FOUR_ROW', pitsPerRow: 8, startingStones: 2 });
  await arbiter.joinRoom('guest1', { roomCode: room.roomCode });

  // Attempt to forge instant victory and 99 captured stones
  const res = await arbiter.submitMove('host1', {
    roomCode: room.roomCode,
    moveId: 'move_forged_1',
    expectedStateVersion: 0,
    pitIdx: 0,
    hostCaptured: 99,
    guestCaptured: 0,
    winnerUid: 'host1',
    status: 'FINISHED',
    hostPits: Array(16).fill(0)
  });

  assert.equal(res.room.status, 'PLAYING');
  assert.equal(res.room.winnerUid, '');
  assert.notEqual(res.room.hostCaptured, 99);
  assert.equal(res.room.stateVersion, 1);
  assert.equal(res.room.currentTurnUid, 'guest1');
  assert.equal(res.room.moveCount, 1);
  // Conservation check: total stones = 64
  const total =
    res.room.hostPits.reduce((a, b) => a + b, 0) +
    res.room.guestPits.reduce((a, b) => a + b, 0) +
    res.room.hostCaptured +
    res.room.guestCaptured;
  assert.equal(total, 64);
});

test('server rejects duplicate moveId replays, out-of-turn moves, and non-members', async () => {
  const store = createInMemoryStore();
  const arbiter = new TsoroServerArbiter(store, () => 1_700_000_000_000);

  const room = await arbiter.createRoom('host1', { gameId: 'TSORO_FOUR_ROW' });
  await arbiter.joinRoom('guest1', { roomCode: room.roomCode });

  await arbiter.submitMove('host1', {
    roomCode: room.roomCode,
    moveId: 'mv_unique_001',
    expectedStateVersion: 0,
    pitIdx: 1
  });

  // Replay same moveId
  await assert.rejects(
    () => arbiter.submitMove('host1', {
      roomCode: room.roomCode,
      moveId: 'mv_unique_001',
      expectedStateVersion: 1,
      pitIdx: 2
    }),
    (err) => err.code === 'already-exists'
  );

  // Out-of-turn move by host1
  await assert.rejects(
    () => arbiter.submitMove('host1', {
      roomCode: room.roomCode,
      moveId: 'mv_out_of_turn',
      expectedStateVersion: 1,
      pitIdx: 2
    }),
    (err) => err.code === 'permission-denied'
  );

  // Non-member attempt
  await assert.rejects(
    () => arbiter.submitMove('intruder', {
      roomCode: room.roomCode,
      moveId: 'mv_intruder_01',
      expectedStateVersion: 1,
      pitIdx: 0
    }),
    (err) => err.code === 'permission-denied'
  );
});

test('concurrent move submissions: only one succeeds per stateVersion', async () => {
  const store = createInMemoryStore();
  const arbiter = new TsoroServerArbiter(store, () => 1_700_000_000_000);

  const room = await arbiter.createRoom('host1', { gameId: 'TSORO_FOUR_ROW' });
  await arbiter.joinRoom('guest1', { roomCode: room.roomCode });

  const outcomes = await Promise.allSettled([
    arbiter.submitMove('host1', { roomCode: room.roomCode, moveId: 'race_mv_a', expectedStateVersion: 0, pitIdx: 0 }),
    arbiter.submitMove('host1', { roomCode: room.roomCode, moveId: 'race_mv_b', expectedStateVersion: 0, pitIdx: 1 })
  ]);

  const fulfilled = outcomes.filter((o) => o.status === 'fulfilled');
  const rejected = outcomes.filter((o) => o.status === 'rejected');
  assert.equal(fulfilled.length, 1);
  assert.equal(rejected.length, 1);
  assert.equal(rejected[0].reason.code, 'aborted');
});

test('simultaneous room joins: only one guest claims the seat', async () => {
  const store = createInMemoryStore();
  const arbiter = new TsoroServerArbiter(store, () => 1_700_000_000_000);

  const room = await arbiter.createRoom('host1', { gameId: 'TSORO_FOUR_ROW' });

  const outcomes = await Promise.allSettled([
    arbiter.joinRoom('guestA', { roomCode: room.roomCode }),
    arbiter.joinRoom('guestB', { roomCode: room.roomCode }),
    arbiter.joinRoom('guestC', { roomCode: room.roomCode })
  ]);

  const fulfilled = outcomes.filter((o) => o.status === 'fulfilled');
  const rejected = outcomes.filter((o) => o.status === 'rejected');
  assert.equal(fulfilled.length, 1);
  assert.equal(rejected.length, 2);
  const stored = store.docs.get(`rooms/${room.roomCode}`);
  assert.equal(stored.status, 'PLAYING');
  assert.equal(stored.memberUids.length, 2);
});

test('simultaneous matchmaking pairs two players cleanly with no orphan tickets', async () => {
  const store = createInMemoryStore();
  const arbiter = new TsoroServerArbiter(store, () => 1_700_000_000_000);

  const [r1, r2] = await Promise.all([
    arbiter.enqueueOrMatch('p1', { gameId: 'TSORO_FOUR_ROW', pitsPerRow: 8, startingStones: 2 }),
    arbiter.enqueueOrMatch('p2', { gameId: 'TSORO_FOUR_ROW', pitsPerRow: 8, startingStones: 2 })
  ]);

  const matchedCount = [r1, r2].filter((r) => r.matched).length;
  assert.equal(matchedCount, 1);
  const matched = r1.matched ? r1 : r2;
  assert.equal(matched.room.status, 'PLAYING');
  assert.deepEqual(matched.room.memberUids.sort(), ['p1', 'p2']);
});

test('abandonment timeout rejects premature claim (< 90s) and settles Elo at >= 90s', async () => {
  const store = createInMemoryStore();
  let now = 1_700_000_000_000;
  const arbiter = new TsoroServerArbiter(store, () => now);

  const room = await arbiter.createRoom('host1', { gameId: 'TSORO_FOUR_ROW' });
  await arbiter.joinRoom('guest1', { roomCode: room.roomCode });

  now += 60_000; // Only 60s elapsed — must reject!
  await assert.rejects(
    () => arbiter.claimAbandonmentTimeout('host1', { roomCode: room.roomCode }),
    (err) => err.code === 'failed-precondition'
  );

  now += ABANDON_TIMEOUT_MS - 60_000; // Now exactly 90s elapsed
  const res = await arbiter.claimAbandonmentTimeout('host1', { roomCode: room.roomCode });
  assert.equal(res.room.status, 'FINISHED');
  assert.equal(res.room.winnerUid, 'host1');
  assert.equal(res.room.endReason, 'ABANDON_TIMEOUT');
  assert.ok(res.ratings.host.ratingAfter > 1200);
  assert.ok(res.ratings.guest.ratingAfter < 1200);
  assert.ok(store.docs.has('leaderboards/tsoro_four_row_all_time/entries/host1'));
  assert.ok(store.docs.has('leaderboards/tsoro_four_row_all_time/entries/guest1'));
});

test('simultaneous rematch requests create exactly ONE rematch room and alternate first turn', async () => {
  const store = createInMemoryStore();
  const arbiter = new TsoroServerArbiter(store, () => 1_700_000_000_000);

  const room = await arbiter.createRoom('host1', { gameId: 'TSORO_FOUR_ROW' });
  await arbiter.joinRoom('guest1', { roomCode: room.roomCode });
  await arbiter.forfeitMatch('guest1', { roomCode: room.roomCode });

  const [resH, resG] = await Promise.all([
    arbiter.requestOrAcceptRematch('host1', { roomCode: room.roomCode }),
    arbiter.requestOrAcceptRematch('guest1', { roomCode: room.roomCode })
  ]);

  const created = [resH, resG].filter((r) => r.created);
  assert.equal(created.length, 1);
  const newCode = created[0].roomCode;
  assert.equal(store.docs.get(`rooms/${room.roomCode}`).rematchRoomCode, newCode);
  assert.equal(store.docs.get(`rooms/${newCode}`).currentTurnUid, 'guest1');
});

test('server validates DRAFT, YEMATATU, and YEMUTWELVE moves authoritatively', async () => {
  const store = createInMemoryStore();
  const arbiter = new TsoroServerArbiter(store, () => 1_700_000_000_000);

  // DRAFT 8x8
  const draftRoom = await arbiter.createRoom('h1', { gameId: 'DRAFT' });
  await arbiter.joinRoom('g1', { roomCode: draftRoom.roomCode });
  const legalDraft = getLegalDraftMoves(createInitialDraftState());
  const d1 = await arbiter.submitMove('h1', {
    roomCode: draftRoom.roomCode,
    moveId: 'draft_mv_01',
    expectedStateVersion: 0,
    move: { from: legalDraft[0].from, to: legalDraft[0].to }
  });
  assert.equal(d1.room.currentTurnUid, 'g1');
  await assert.rejects(
    () => arbiter.submitMove('g1', {
      roomCode: draftRoom.roomCode,
      moveId: 'draft_mv_bad',
      expectedStateVersion: 1,
      move: { from: { row: 0, col: 0 }, to: { row: 7, col: 7 } }
    }),
    (err) => err.code === 'invalid-argument'
  );

  // YEMATATU — complete real winning line (0, 1, 4) and verify Elo settlement
  const yemRoom = await arbiter.createRoom('h2', { gameId: 'YEMATATU' });
  await arbiter.joinRoom('g2', { roomCode: yemRoom.roomCode });
  await arbiter.submitMove('h2', { roomCode: yemRoom.roomCode, moveId: 'ym_1', expectedStateVersion: 0, move: { type: 'PLACE', to: 0 } });
  await arbiter.submitMove('g2', { roomCode: yemRoom.roomCode, moveId: 'ym_2', expectedStateVersion: 1, move: { type: 'PLACE', to: 2 } });
  await arbiter.submitMove('h2', { roomCode: yemRoom.roomCode, moveId: 'ym_3', expectedStateVersion: 2, move: { type: 'PLACE', to: 1 } });
  await arbiter.submitMove('g2', { roomCode: yemRoom.roomCode, moveId: 'ym_4', expectedStateVersion: 3, move: { type: 'PLACE', to: 3 } });
  const yemWin = await arbiter.submitMove('h2', { roomCode: yemRoom.roomCode, moveId: 'ym_5', expectedStateVersion: 4, move: { type: 'PLACE', to: 4 } });
  assert.equal(yemWin.room.status, 'FINISHED');
  assert.equal(yemWin.room.winnerUid, 'h2');
  assert.ok(yemWin.ratings.host.ratingAfter > 1200);

  // YEMUTWELVE — form mill (0, 1, 2) triggers pendingCapture and keeps turn with host
  const y12Room = await arbiter.createRoom('h3', { gameId: 'YEMUTWELVE' });
  await arbiter.joinRoom('g3', { roomCode: y12Room.roomCode });
  await arbiter.submitMove('h3', { roomCode: y12Room.roomCode, moveId: 'y12_1', expectedStateVersion: 0, move: { type: 'PLACE', to: 0 } });
  await arbiter.submitMove('g3', { roomCode: y12Room.roomCode, moveId: 'y12_2', expectedStateVersion: 1, move: { type: 'PLACE', to: 8 } });
  await arbiter.submitMove('h3', { roomCode: y12Room.roomCode, moveId: 'y12_3', expectedStateVersion: 2, move: { type: 'PLACE', to: 1 } });
  await arbiter.submitMove('g3', { roomCode: y12Room.roomCode, moveId: 'y12_4', expectedStateVersion: 3, move: { type: 'PLACE', to: 9 } });
  const millRes = await arbiter.submitMove('h3', { roomCode: y12Room.roomCode, moveId: 'y12_5', expectedStateVersion: 4, move: { type: 'PLACE', to: 2 } });
  assert.equal(millRes.room.engineState.pendingCapture, true);
  assert.equal(millRes.room.currentTurnUid, 'h3');
  const capRes = await arbiter.submitMove('h3', { roomCode: y12Room.roomCode, moveId: 'y12_6', expectedStateVersion: 5, move: { type: 'CAPTURE', target: 8 } });
  assert.equal(capRes.room.engineState.pendingCapture, false);
  assert.equal(capRes.room.hostCaptured, 1);
  assert.equal(capRes.room.currentTurnUid, 'g3');
});
