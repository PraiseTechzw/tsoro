-- Rema Digital Games — Phase 3: Identity, Extended Player Profiles & Canonical RBAC (Migration 003)
--
-- NON-DESTRUCTIVE MIGRATION:
--   - Does not drop tables or delete existing user/profile/game data.
--   - Aligns the 6 canonical RBAC roles with Phase 3 & architecture docs:
--     SUPER_ADMIN, ADMIN, GAME_CURATOR, CULTURAL_REVIEWER, MODERATOR, PLAYER.
--   - Transitions any legacy 'CONTRIBUTOR' role rows safely to 'GAME_CURATOR'.
--   - Adds profile completion, onboarding, favourite categories, and gameplay preference columns.

-- 1. Align roles CHECK constraint to include GAME_CURATOR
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

-- Seed GAME_CURATOR role idempotently
INSERT INTO roles (code, description) VALUES
  ('GAME_CURATOR', 'Curates game catalogue entries, regional variations, and draft cultural submissions for human review.')
ON CONFLICT (code) DO NOTHING;

-- Safely transition any legacy CONTRIBUTOR role assignments to GAME_CURATOR
INSERT INTO user_roles (user_id, role_code, granted_by, reason, granted_at)
SELECT user_id, 'GAME_CURATOR', granted_by,
       COALESCE(reason, 'Migrated from legacy CONTRIBUTOR role in Phase 3'), granted_at
FROM user_roles
WHERE role_code = 'CONTRIBUTOR'
ON CONFLICT (user_id, role_code) DO NOTHING;

DELETE FROM user_roles WHERE role_code = 'CONTRIBUTOR';
DELETE FROM roles WHERE code = 'CONTRIBUTOR';

-- Tighten constraint strictly to the 6 canonical Rema RBAC roles
ALTER TABLE roles DROP CONSTRAINT IF EXISTS roles_code_check;
ALTER TABLE roles ADD CONSTRAINT roles_code_check CHECK (code IN (
  'SUPER_ADMIN',
  'ADMIN',
  'GAME_CURATOR',
  'CULTURAL_REVIEWER',
  'MODERATOR',
  'PLAYER'
));

-- 2. Extend player profiles table with Phase 3 onboarding & preference fields
ALTER TABLE profiles
  ADD COLUMN IF NOT EXISTS onboarding_completed BOOLEAN NOT NULL DEFAULT FALSE,
  ADD COLUMN IF NOT EXISTS favourite_categories TEXT[] NOT NULL DEFAULT '{}'::text[],
  ADD COLUMN IF NOT EXISTS gameplay_preferences JSONB NOT NULL DEFAULT '{}'::jsonb,
  ADD COLUMN IF NOT EXISTS profile_completed_at TIMESTAMPTZ,
  ADD COLUMN IF NOT EXISTS username_updated_at TIMESTAMPTZ;

-- Enforce case-insensitive unique usernames
CREATE UNIQUE INDEX IF NOT EXISTS idx_profiles_username_lower_unique
  ON profiles (lower(username));

CREATE INDEX IF NOT EXISTS idx_profiles_country_code ON profiles (country_code);
CREATE INDEX IF NOT EXISTS idx_profiles_preferred_language ON profiles (preferred_language);
CREATE INDEX IF NOT EXISTS idx_profiles_favourite_categories_gin
  ON profiles USING GIN (favourite_categories);

-- Ensure users table tracks last sign-in sync timestamp for session auditing
ALTER TABLE users
  ADD COLUMN IF NOT EXISTS last_auth_sync_at TIMESTAMPTZ,
  ADD COLUMN IF NOT EXISTS auth_provider_type TEXT NOT NULL DEFAULT 'unknown';
