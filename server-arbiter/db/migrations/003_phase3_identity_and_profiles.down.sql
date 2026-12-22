-- Rema Digital Games — Rollback for Migration 003 (Phase 3 Identity & Profiles)
-- Preserves existing users/profiles rows while removing newly added columns and indexes.

DROP INDEX IF EXISTS idx_profiles_favourite_categories_gin;
DROP INDEX IF EXISTS idx_profiles_preferred_language;
DROP INDEX IF EXISTS idx_profiles_country_code;
DROP INDEX IF EXISTS idx_profiles_username_lower_unique;

ALTER TABLE users
  DROP COLUMN IF EXISTS auth_provider_type,
  DROP COLUMN IF EXISTS last_auth_sync_at;

ALTER TABLE profiles
  DROP COLUMN IF EXISTS username_updated_at,
  DROP COLUMN IF EXISTS profile_completed_at,
  DROP COLUMN IF EXISTS gameplay_preferences,
  DROP COLUMN IF EXISTS favourite_categories,
  DROP COLUMN IF EXISTS onboarding_completed;

ALTER TABLE roles DROP CONSTRAINT IF EXISTS roles_code_check;
ALTER TABLE roles ADD CONSTRAINT roles_code_check CHECK (code IN (
  'SUPER_ADMIN',
  'ADMIN',
  'GAME_CURATOR',
  'CULTURAL_REVIEWER',
  'MODERATOR',
  'PLAYER',
  'CONTRIBUTOR'
));

INSERT INTO roles (code, description) VALUES
  ('CONTRIBUTOR', 'Player permitted to submit community game records and regional variations for review.')
ON CONFLICT (code) DO NOTHING;

INSERT INTO user_roles (user_id, role_code, granted_by, reason, granted_at)
SELECT user_id, 'CONTRIBUTOR', granted_by,
       COALESCE(reason, 'Reverted from GAME_CURATOR in Migration 003 rollback'), granted_at
FROM user_roles
WHERE role_code = 'GAME_CURATOR'
ON CONFLICT (user_id, role_code) DO NOTHING;

DELETE FROM user_roles WHERE role_code = 'GAME_CURATOR';
DELETE FROM roles WHERE code = 'GAME_CURATOR';

ALTER TABLE roles DROP CONSTRAINT IF EXISTS roles_code_check;
ALTER TABLE roles ADD CONSTRAINT roles_code_check CHECK (code IN (
  'PLAYER',
  'CONTRIBUTOR',
  'CULTURAL_REVIEWER',
  'MODERATOR',
  'ADMIN',
  'SUPER_ADMIN'
));
