-- Rema Digital Games — Rollback for Migration 002 (Foundation Seed)
-- Only deletes the exact seeded reference rows created by 002_seed_foundation.sql.

DELETE FROM game_categories
WHERE game_id IN (
  SELECT id FROM games WHERE slug IN (
    'tsoro_four_row',
    'draft_eight_by_eight',
    'tsoro_yematatu',
    'tsoro_yemutwelve'
  )
);

DELETE FROM games
WHERE slug IN (
  'tsoro_four_row',
  'draft_eight_by_eight',
  'tsoro_yematatu',
  'tsoro_yemutwelve'
);

DELETE FROM languages WHERE code IN ('en', 'sn', 'nd');

DELETE FROM categories
WHERE slug IN (
  'strategy_board',
  'mancala_counting',
  'alignment_mill',
  'draughts_capture',
  'stone_pebble',
  'chasing_running',
  'rhythm_clapping',
  'singing_circle',
  'word_riddle',
  'memory_guessing',
  'dexterity_skill',
  'roleplay_social',
  'educational_numeric',
  'international_adapted'
);

DELETE FROM roles
WHERE code IN (
  'PLAYER',
  'CONTRIBUTOR',
  'CULTURAL_REVIEWER',
  'MODERATOR',
  'ADMIN',
  'SUPER_ADMIN'
);
