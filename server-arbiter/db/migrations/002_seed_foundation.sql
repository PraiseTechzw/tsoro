-- Rema Digital Games — Foundation Reference Seed (Migration 002)
--
-- STRICT INTEGRITY RULES:
--   1. Idempotent (ON CONFLICT DO NOTHING) — safe to re-run without overwriting edits.
--   2. ZERO fabricated cultural reviewers, users, or admin assignments.
--   3. ZERO auto-approved cultural records. Traditional games remain UNVERIFIED
--      until reviewed by appointed human Zimbabwean cultural reviewers.
--   4. Draft 8x8 is accurately classified as INTERNATIONAL_EXISTING, not falsely
--      labeled as an indigenous Zimbabwean-origin game.

-- 1. Six RBAC roles
INSERT INTO roles (code, description) VALUES
  ('PLAYER', 'Standard registered player who can play matches, manage their profile, and view the archive.'),
  ('CONTRIBUTOR', 'Player permitted to submit community game records and regional variations for review.'),
  ('CULTURAL_REVIEWER', 'Human-appointed Zimbabwean cultural researcher or practitioner who reviews submissions.'),
  ('MODERATOR', 'Handles player reports, abusive content, and match-dispute triage.'),
  ('ADMIN', 'Manages platform operations, game catalogue metadata, taxonomy, and non-role settings.'),
  ('SUPER_ADMIN', 'Manages privileged RBAC role assignments, reviewer appointments, and system governance.')
ON CONFLICT (code) DO NOTHING;

-- 2. Fourteen Rema Digital Games taxonomy categories
INSERT INTO categories (slug, name, description, sort_order) VALUES
  ('strategy_board', 'Strategy & Board Games', 'Turn-based tactical games played on carved boards, grids, or earth pits.', 1),
  ('mancala_counting', 'Mancala & Counting Games', 'Seed- and stone-sowing families including Tsoro variants.', 2),
  ('alignment_mill', 'Alignment & Mill Games', 'Line-forming and geometric node games such as Yematatu and Yemutwelve.', 3),
  ('draughts_capture', 'Draughts & Capture Games', 'Diagonal or grid capture games including Draft and regional house rules.', 4),
  ('stone_pebble', 'Stone & Pebble Games', 'Dexterity, tossing, and counting games played with pebbles (e.g., Nhodo family).', 5),
  ('chasing_running', 'Chasing & Running Games', 'Physical tag, dodging, and speed games played outdoors.', 6),
  ('rhythm_clapping', 'Rhythm & Clapping Games', 'Coordination, song, and hand-clapping circle games.', 7),
  ('singing_circle', 'Singing & Circle Games', 'Communal song, call-and-response, and storytelling circle play.', 8),
  ('word_riddle', 'Word & Riddle Games', 'Oral wit, proverb, riddle, and language mastery games.', 9),
  ('memory_guessing', 'Memory & Guessing Games', 'Pattern recall, hidden-object, and deduction games.', 10),
  ('dexterity_skill', 'Dexterity & Skill Games', 'Balance, aiming, spinning, and fine-motor traditional games.', 11),
  ('roleplay_social', 'Roleplay & Social Games', 'Imaginative play reflecting everyday family and community life.', 12),
  ('educational_numeric', 'Educational & Numeric Games', 'Games teaching arithmetic, spatial reasoning, and planning.', 13),
  ('international_adapted', 'International & Adapted Games', 'Widely played international games adapted with local house rules.', 14)
ON CONFLICT (slug) DO NOTHING;

-- 3. Initial languages (Shona, Ndebele, English)
INSERT INTO languages (code, name, native_name, is_zimbabwean) VALUES
  ('en', 'English', 'English', FALSE),
  ('sn', 'Shona', 'ChiShona', TRUE),
  ('nd', 'Northern Ndebele', 'IsiNdebele', TRUE)
ON CONFLICT (code) DO NOTHING;

-- 4. Existing four playable games (accurate provenance; no fabricated claims)
INSERT INTO games (
  slug, canonical_name, family, summary, heritage_origin,
  min_players, max_players, verification_status, is_playable, is_published, engine_key
) VALUES
  (
    'tsoro_four_row',
    'Tsoro (4-Row)',
    'Mancala / Sowing',
    'Four-row stone-sowing strategy game implemented with 4x6 and 4x8 board variants, cascading turns, and opposite-pit captures.',
    'Southern African / Zimbabwean tradition (pending formal human cultural verification)',
    2, 2, 'UNVERIFIED', TRUE, TRUE, 'TSORO_FOUR_ROW'
  ),
  (
    'draft_eight_by_eight',
    'Draft (8x8)',
    'Draughts / Checkers',
    'Eight-by-eight draughts implementation supporting short or flying kings, optional backward captures, and house rules.',
    'International draughts game widely played in communities; local house rules such as Kufuridza require separate documentation.',
    2, 2, 'INTERNATIONAL_EXISTING', TRUE, TRUE, 'DRAFT'
  ),
  (
    'tsoro_yematatu',
    'Tsoro Yematatu',
    '3-in-a-Row Alignment',
    'Three-stone alignment game implemented on a 7-point triangular board with placement and sliding phases.',
    'Southern African / Zimbabwean tradition (pending formal human cultural verification)',
    2, 2, 'UNVERIFIED', TRUE, TRUE, 'YEMATATU'
  ),
  (
    'tsoro_yemutwelve',
    'Tsoro Yemutwelve',
    '12-Piece Mill / Alignment',
    'Concentric-square alignment game with 9 or 12 stones, optional diagonal mills, and protected mill capture rules.',
    'Southern African / Zimbabwean mill family tradition (pending formal human cultural verification)',
    2, 2, 'UNVERIFIED', TRUE, TRUE, 'YEMUTWELVE'
  )
ON CONFLICT (slug) DO NOTHING;

-- Link existing games to categories
INSERT INTO game_categories (game_id, category_slug)
SELECT g.id, c.slug
FROM games g
JOIN (VALUES
  ('tsoro_four_row', 'strategy_board'),
  ('tsoro_four_row', 'mancala_counting'),
  ('tsoro_four_row', 'educational_numeric'),
  ('draft_eight_by_eight', 'strategy_board'),
  ('draft_eight_by_eight', 'draughts_capture'),
  ('draft_eight_by_eight', 'international_adapted'),
  ('tsoro_yematatu', 'strategy_board'),
  ('tsoro_yematatu', 'alignment_mill'),
  ('tsoro_yemutwelve', 'strategy_board'),
  ('tsoro_yemutwelve', 'alignment_mill')
) AS map(game_slug, cat_slug) ON g.slug = map.game_slug
JOIN categories c ON c.slug = map.cat_slug
ON CONFLICT (game_id, category_slug) DO NOTHING;
