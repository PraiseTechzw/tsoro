// Firebase Cloud Functions 2nd Gen entrypoint for TSORO server-authoritative multiplayer.
// Deploy with: cd server-arbiter && npm install && firebase deploy --only functions
// Then switch Firestore rules to /firestore.production.locked.rules.

import { initializeApp } from 'firebase-admin/app';
import { getFirestore } from 'firebase-admin/firestore';
import { onCall, HttpsError } from 'firebase-functions/v2/https';
import { TsoroServerArbiter, ArbiterError } from './arbiter.mjs';

const DATABASE_ID =
  process.env.FIRESTORE_DATABASE_ID ||
  'ai-studio-android-tsoro-7d1fb997-8664-47c7-93b1-88085b0b5fad';

initializeApp();
const db = getFirestore(DATABASE_ID);

function createFirestoreStoreAdapter(firestore) {
  return {
    async runTransaction(fn) {
      return firestore.runTransaction(async (adminTx) => {
        const pendingWrites = [];
        const adapterTx = {
          async get(docPath) {
            const snap = await adminTx.get(firestore.doc(docPath));
            return snap.exists ? snap.data() : null;
          },
          async query(collectionPath, predicate) {
            const snap = await adminTx.get(
              firestore.collection(collectionPath).where('status', '==', 'SEARCHING').limit(25)
            );
            return snap.docs.map((d) => d.data()).filter(predicate);
          },
          set(docPath, data) {
            pendingWrites.push({ type: 'set', docPath, data });
          },
          delete(docPath) {
            pendingWrites.push({ type: 'delete', docPath });
          }
        };
        const result = await fn(adapterTx);
        for (const w of pendingWrites) {
          if (w.type === 'set') adminTx.set(firestore.doc(w.docPath), w.data);
          else adminTx.delete(firestore.doc(w.docPath));
        }
        return result;
      });
    }
  };
}

const arbiter = new TsoroServerArbiter(createFirestoreStoreAdapter(db));

function wrap(handler) {
  return onCall({ region: 'europe-west2', enforceAppCheck: true }, async (request) => {
    if (!request.auth?.uid) {
      throw new HttpsError('unauthenticated', 'Sign in with Google to use online multiplayer.');
    }
    try {
      return await handler(request.auth.uid, request.data ?? {});
    } catch (err) {
      if (err instanceof ArbiterError) {
        throw new HttpsError(err.code, err.message);
      }
      console.error('Unhandled arbiter error:', err);
      throw new HttpsError('internal', 'Server validation error.');
    }
  });
}

export const tsoroCreateRoom = wrap((uid, data) => arbiter.createRoom(uid, data));
export const tsoroJoinRoom = wrap((uid, data) => arbiter.joinRoom(uid, data));
export const tsoroEnqueueOrMatch = wrap((uid, data) => arbiter.enqueueOrMatch(uid, data));
export const tsoroSubmitMove = wrap((uid, data) => arbiter.submitMove(uid, data));
export const tsoroClaimTimeout = wrap((uid, data) => arbiter.claimAbandonmentTimeout(uid, data));
export const tsoroForfeitMatch = wrap((uid, data) => arbiter.forfeitMatch(uid, data));
export const tsoroRequestRematch = wrap((uid, data) => arbiter.requestOrAcceptRematch(uid, data));
