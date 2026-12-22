-- Rema Digital Games — Initial PostgreSQL Relational Schema (Migration 001)
-- System of Record for identity metadata, RBAC, cultural archive, games catalogue,
-- match history, ratings, social graphs, moderation, and audit logging.
--
-- Boundary Note:
--   - Firebase Auth owns credentials & token verification (users.auth_provider_uid).
--   - Firestore owns ephemeral real-time room snapshots during active matches.
--   - PostgreSQL owns durable relational records, RBAC, archive provenance, and audit logs.
--
-- All IDs use UUID (gen_random_uuid() via pgcrypto). All timestamps use TIMESTAMPTZ (UTC).

CREATE EXTENSION IF NOT EXISTS pgcrypto;

-- 1. Schema migration tracking (also ensured by migrator.mjs)
CREATE TABLE IF NOT EXISTS schema_migrations (
  version TEXT PRIMARY KEY,
  checksum TEXT NOT NULL,
  applied_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

-- 2. Identity, profiles & RBAC
CREATE TABLE IF NOT EXISTS users (
  id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  auth_provider TEXT NOT NULL DEFAULT 'firebase' CHECK (auth_provider IN ('firebase')),
  auth_provider_uid TEXT NOT NULL UNIQUE,
  email TEXT UNIQUE,
  email_verified BOOLEAN NOT NULL DEFAULT FALSE,
  status TEXT NOT NULL DEFAULT 'active' CHECK (status IN ('active', 'suspended', 'deleted')),
  created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
  updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE IF NOT EXISTS profiles (
  user_id UUID PRIMARY KEY REFERENCES users(id) ON DELETE CASCADE,
  username TEXT NOT NULL UNIQUE CHECK (username ~ '^[a-z0-9_]{3,24}$'),
  display_name TEXT NOT NULL CHECK (char_length(display_name) BETWEEN 1 AND 48),
  avatar_key TEXT NOT NULL DEFAULT 'mukwa_default',
  country_code CHAR(2),
  preferred_language TEXT NOT NULL DEFAULT 'en',
  bio TEXT CHECK (bio IS NULL OR char_length(bio) <= 280),
  created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
  updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE IF NOT EXISTS roles (
  code TEXT PRIMARY KEY CHECK (code IN (
    'PLAYER',
    'CONTRIBUTOR',
    'CULTURAL_REVIEWER',
    'MODERATOR',
    'ADMIN',
    'SUPER_ADMIN'
  )),
  description TEXT NOT NULL,
  created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE IF NOT EXISTS user_roles (
  user_id UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
  role_code TEXT NOT NULL REFERENCES roles(code) ON DELETE RESTRICT,
  granted_by UUID REFERENCES users(id) ON DELETE SET NULL,
  reason TEXT,
  granted_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
  PRIMARY KEY (user_id, role_code)
);

-- 3. Cultural Taxonomy: categories, languages, regions
CREATE TABLE IF NOT EXISTS categories (
  slug TEXT PRIMARY KEY CHECK (slug ~ '^[a-z0-9_]{2,48}$'),
  name TEXT NOT NULL UNIQUE,
  description TEXT NOT NULL,
  sort_order INTEGER NOT NULL DEFAULT 0,
  created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE IF NOT EXISTS languages (
  code TEXT PRIMARY KEY CHECK (code ~ '^[a-z]{2,3}(-[A-Z]{2})?$'),
  name TEXT NOT NULL UNIQUE,
  native_name TEXT NOT NULL,
  is_zimbabwean BOOLEAN NOT NULL DEFAULT FALSE,
  created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE IF NOT EXISTS regions (
  id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  country_code CHAR(2) NOT NULL DEFAULT 'ZW',
  province TEXT NOT NULL,
  community_name TEXT,
  created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
  UNIQUE (country_code, province, community_name)
);

-- 4. Games catalogue & cultural preservation
CREATE TABLE IF NOT EXISTS games (
  id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  slug TEXT NOT NULL UNIQUE CHECK (slug ~ '^[a-z0-9_]{2,64}$'),
  canonical_name TEXT NOT NULL,
  family TEXT NOT NULL,
  summary TEXT NOT NULL,
  heritage_origin TEXT NOT NULL,
  min_players SMALLINT NOT NULL CHECK (min_players >= 1),
  max_players SMALLINT NOT NULL CHECK (max_players >= min_players),
  verification_status TEXT NOT NULL DEFAULT 'UNVERIFIED' CHECK (verification_status IN (
    'UNVERIFIED',
    'DOCUMENTED',
    'DIGITALLY_ADAPTED',
    'COMMUNITY_VERIFIED',
    'INTERNATIONAL_EXISTING'
  )),
  is_playable BOOLEAN NOT NULL DEFAULT FALSE,
  is_published BOOLEAN NOT NULL DEFAULT FALSE,
  engine_key TEXT,
  created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
  updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE IF NOT EXISTS game_names (
  id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  game_id UUID NOT NULL REFERENCES games(id) ON DELETE CASCADE,
  language_code TEXT NOT NULL REFERENCES languages(code) ON DELETE RESTRICT,
  region_id UUID REFERENCES regions(id) ON DELETE SET NULL,
  local_name TEXT NOT NULL,
  is_primary BOOLEAN NOT NULL DEFAULT FALSE,
  notes TEXT,
  created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE IF NOT EXISTS game_categories (
  game_id UUID NOT NULL REFERENCES games(id) ON DELETE CASCADE,
  category_slug TEXT NOT NULL REFERENCES categories(slug) ON DELETE RESTRICT,
  PRIMARY KEY (game_id, category_slug)
);

CREATE TABLE IF NOT EXISTS game_regions (
  game_id UUID NOT NULL REFERENCES games(id) ON DELETE CASCADE,
  region_id UUID NOT NULL REFERENCES regions(id) ON DELETE CASCADE,
  PRIMARY KEY (game_id, region_id)
);

CREATE TABLE IF NOT EXISTS game_variations (
  id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  game_id UUID NOT NULL REFERENCES games(id) ON DELETE CASCADE,
  slug TEXT NOT NULL CHECK (slug ~ '^[a-z0-9_]{2,64}$'),
  name TEXT NOT NULL,
  region_id UUID REFERENCES regions(id) ON DELETE SET NULL,
  description TEXT NOT NULL,
  ruleset_json JSONB NOT NULL DEFAULT '{}'::jsonb,
  verification_status TEXT NOT NULL DEFAULT 'UNVERIFIED' CHECK (verification_status IN (
    'UNVERIFIED',
    'DOCUMENTED',
    'DIGITALLY_ADAPTED',
    'COMMUNITY_VERIFIED',
    'INTERNATIONAL_EXISTING'
  )),
  created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
  UNIQUE (game_id, slug)
);

CREATE TABLE IF NOT EXISTS game_rules (
  id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  game_id UUID NOT NULL REFERENCES games(id) ON DELETE CASCADE,
  variation_id UUID REFERENCES game_variations(id) ON DELETE CASCADE,
  language_code TEXT NOT NULL REFERENCES languages(code) ON DELETE RESTRICT,
  version_no INTEGER NOT NULL DEFAULT 1 CHECK (version_no >= 1),
  title TEXT NOT NULL,
  body_markdown TEXT NOT NULL,
  created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE IF NOT EXISTS cultural_sources (
  id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  game_id UUID NOT NULL REFERENCES games(id) ON DELETE CASCADE,
  source_type TEXT NOT NULL CHECK (source_type IN (
    'ORAL_HISTORY',
    'ACADEMIC_PAPER',
    'BOOK',
    'ARCHIVE_RECORD',
    'COMMUNITY_PRACTITIONER',
    'DIGITAL_REFERENCE'
  )),
  title TEXT NOT NULL,
  author_or_custodian TEXT,
  publication_year SMALLINT,
  reference_url TEXT,
  citation_notes TEXT,
  added_by UUID REFERENCES users(id) ON DELETE SET NULL,
  created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE IF NOT EXISTS media_assets (
  id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  game_id UUID REFERENCES games(id) ON DELETE SET NULL,
  asset_type TEXT NOT NULL CHECK (asset_type IN ('IMAGE', 'AUDIO', 'DIAGRAM', 'VIDEO')),
  storage_key TEXT NOT NULL UNIQUE,
  alt_text TEXT NOT NULL,
  attribution TEXT,
  license TEXT,
  created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

-- 5. Seasons, authoritative match history & statistics
CREATE TABLE IF NOT EXISTS seasons (
  id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  code TEXT NOT NULL UNIQUE CHECK (code ~ '^[A-Za-z0-9_-]{2,32}$'),
  name TEXT NOT NULL,
  starts_at TIMESTAMPTZ NOT NULL,
  ends_at TIMESTAMPTZ NOT NULL CHECK (ends_at > starts_at),
  is_active BOOLEAN NOT NULL DEFAULT FALSE,
  created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE IF NOT EXISTS game_sessions (
  id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  game_id UUID NOT NULL REFERENCES games(id) ON DELETE RESTRICT,
  variation_id UUID REFERENCES game_variations(id) ON DELETE SET NULL,
  season_id UUID REFERENCES seasons(id) ON DELETE SET NULL,
  firestore_room_id TEXT UNIQUE,
  room_code TEXT,
  mode TEXT NOT NULL CHECK (mode IN ('ONLINE_RANKED', 'ONLINE_CASUAL', 'LOCAL_PASS_PLAY', 'VS_AI')),
  status TEXT NOT NULL DEFAULT 'ACTIVE' CHECK (status IN (
    'WAITING',
    'ACTIVE',
    'FINISHED',
    'ABANDONED',
    'FORFEITED'
  )),
  state_version INTEGER NOT NULL DEFAULT 0 CHECK (state_version >= 0),
  rules_snapshot JSONB NOT NULL DEFAULT '{}'::jsonb,
  started_at TIMESTAMPTZ,
  ended_at TIMESTAMPTZ,
  created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
  updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE IF NOT EXISTS session_players (
  session_id UUID NOT NULL REFERENCES game_sessions(id) ON DELETE CASCADE,
  user_id UUID NOT NULL REFERENCES users(id) ON DELETE RESTRICT,
  seat SMALLINT NOT NULL CHECK (seat IN (1, 2)),
  display_name_snapshot TEXT NOT NULL,
  rating_before INTEGER,
  rating_after INTEGER,
  PRIMARY KEY (session_id, user_id),
  UNIQUE (session_id, seat)
);

CREATE TABLE IF NOT EXISTS game_moves (
  id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  session_id UUID NOT NULL REFERENCES game_sessions(id) ON DELETE CASCADE,
  move_id TEXT NOT NULL,
  seq_no INTEGER NOT NULL CHECK (seq_no >= 1),
  actor_user_id UUID REFERENCES users(id) ON DELETE SET NULL,
  move_payload JSONB NOT NULL,
  state_version_after INTEGER NOT NULL CHECK (state_version_after >= 1),
  created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
  UNIQUE (session_id, move_id),
  UNIQUE (session_id, seq_no)
);

CREATE TABLE IF NOT EXISTS game_results (
  session_id UUID PRIMARY KEY REFERENCES game_sessions(id) ON DELETE CASCADE,
  winner_user_id UUID REFERENCES users(id) ON DELETE SET NULL,
  outcome TEXT NOT NULL CHECK (outcome IN (
    'PLAYER_ONE_WIN',
    'PLAYER_TWO_WIN',
    'DRAW',
    'TIMEOUT_WIN',
    'FORFEIT_WIN',
    'ABORTED'
  )),
  summary_json JSONB NOT NULL DEFAULT '{}'::jsonb,
  recorded_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE IF NOT EXISTS player_statistics (
  user_id UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
  game_id UUID NOT NULL REFERENCES games(id) ON DELETE CASCADE,
  season_id UUID REFERENCES seasons(id) ON DELETE SET NULL,
  rating INTEGER NOT NULL DEFAULT 1200 CHECK (rating BETWEEN 100 AND 4000),
  matches_played INTEGER NOT NULL DEFAULT 0 CHECK (matches_played >= 0),
  wins INTEGER NOT NULL DEFAULT 0 CHECK (wins >= 0),
  losses INTEGER NOT NULL DEFAULT 0 CHECK (losses >= 0),
  draws INTEGER NOT NULL DEFAULT 0 CHECK (draws >= 0),
  updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
  PRIMARY KEY (user_id, game_id)
);

-- 6. Social graph, invitations, achievements
CREATE TABLE IF NOT EXISTS friends (
  user_id UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
  friend_user_id UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
  status TEXT NOT NULL DEFAULT 'PENDING' CHECK (status IN ('PENDING', 'ACCEPTED', 'BLOCKED')),
  requested_by UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
  created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
  updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
  PRIMARY KEY (user_id, friend_user_id),
  CHECK (user_id <> friend_user_id)
);

CREATE TABLE IF NOT EXISTS invitations (
  id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  session_id UUID NOT NULL REFERENCES game_sessions(id) ON DELETE CASCADE,
  from_user_id UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
  to_user_id UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
  status TEXT NOT NULL DEFAULT 'PENDING' CHECK (status IN ('PENDING', 'ACCEPTED', 'DECLINED', 'EXPIRED')),
  expires_at TIMESTAMPTZ NOT NULL,
  created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE IF NOT EXISTS achievements (
  code TEXT PRIMARY KEY CHECK (code ~ '^[a-z0-9_]{3,64}$'),
  name TEXT NOT NULL,
  description TEXT NOT NULL,
  game_id UUID REFERENCES games(id) ON DELETE SET NULL,
  created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE IF NOT EXISTS user_achievements (
  user_id UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
  achievement_code TEXT NOT NULL REFERENCES achievements(code) ON DELETE RESTRICT,
  session_id UUID REFERENCES game_sessions(id) ON DELETE SET NULL,
  unlocked_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
  PRIMARY KEY (user_id, achievement_code)
);

-- 7. Community cultural submissions & human-led review workflow
CREATE TABLE IF NOT EXISTS cultural_submissions (
  id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  submitted_by UUID NOT NULL REFERENCES users(id) ON DELETE RESTRICT,
  existing_game_id UUID REFERENCES games(id) ON DELETE SET NULL,
  proposed_name TEXT NOT NULL,
  language_code TEXT REFERENCES languages(code) ON DELETE SET NULL,
  region_text TEXT,
  rules_markdown TEXT NOT NULL,
  sources_markdown TEXT,
  status TEXT NOT NULL DEFAULT 'SUBMITTED' CHECK (status IN (
    'DRAFT',
    'SUBMITTED',
    'UNDER_REVIEW',
    'CHANGES_REQUESTED',
    'APPROVED_DOCUMENTED',
    'REJECTED'
  )),
  created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
  updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE IF NOT EXISTS submission_reviews (
  id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  submission_id UUID NOT NULL REFERENCES cultural_submissions(id) ON DELETE CASCADE,
  reviewer_user_id UUID NOT NULL REFERENCES users(id) ON DELETE RESTRICT,
  decision TEXT NOT NULL CHECK (decision IN (
    'START_REVIEW',
    'REQUEST_CHANGES',
    'APPROVE_DOCUMENTED',
    'REJECT'
  )),
  notes TEXT NOT NULL,
  reviewed_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

-- 8. Moderation, notifications & immutable audit log
CREATE TABLE IF NOT EXISTS moderation_reports (
  id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  reporter_user_id UUID NOT NULL REFERENCES users(id) ON DELETE RESTRICT,
  target_type TEXT NOT NULL CHECK (target_type IN ('USER', 'SUBMISSION', 'SESSION', 'CONTENT')),
  target_id TEXT NOT NULL,
  reason TEXT NOT NULL,
  status TEXT NOT NULL DEFAULT 'OPEN' CHECK (status IN ('OPEN', 'IN_REVIEW', 'RESOLVED', 'DISMISSED')),
  resolved_by UUID REFERENCES users(id) ON DELETE SET NULL,
  resolution_notes TEXT,
  created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
  resolved_at TIMESTAMPTZ
);

CREATE TABLE IF NOT EXISTS notifications (
  id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  user_id UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
  type TEXT NOT NULL,
  title TEXT NOT NULL,
  body TEXT NOT NULL,
  payload_json JSONB NOT NULL DEFAULT '{}'::jsonb,
  read_at TIMESTAMPTZ,
  created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE IF NOT EXISTS audit_logs (
  id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  actor_user_id UUID REFERENCES users(id) ON DELETE SET NULL,
  actor_role TEXT,
  action TEXT NOT NULL,
  entity_type TEXT NOT NULL,
  entity_id TEXT,
  metadata_json JSONB NOT NULL DEFAULT '{}'::jsonb,
  created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

-- 9. Indexes for catalogue filtering, leaderboards, sessions & audit lookups
CREATE INDEX IF NOT EXISTS idx_games_verification_status ON games (verification_status);
CREATE INDEX IF NOT EXISTS idx_games_published_playable ON games (is_published, is_playable);
CREATE INDEX IF NOT EXISTS idx_game_names_game_lang ON game_names (game_id, language_code);
CREATE INDEX IF NOT EXISTS idx_game_categories_slug ON game_categories (category_slug);
CREATE INDEX IF NOT EXISTS idx_game_sessions_status_updated ON game_sessions (status, updated_at DESC);
CREATE INDEX IF NOT EXISTS idx_game_sessions_game_mode ON game_sessions (game_id, mode);
CREATE INDEX IF NOT EXISTS idx_game_moves_session_seq ON game_moves (session_id, seq_no);
CREATE INDEX IF NOT EXISTS idx_player_stats_leaderboard ON player_statistics (game_id, rating DESC);
CREATE INDEX IF NOT EXISTS idx_submissions_status_created ON cultural_submissions (status, created_at DESC);
CREATE INDEX IF NOT EXISTS idx_moderation_reports_status ON moderation_reports (status, created_at DESC);
CREATE INDEX IF NOT EXISTS idx_notifications_user_unread ON notifications (user_id, created_at DESC) WHERE read_at IS NULL;
CREATE INDEX IF NOT EXISTS idx_audit_logs_entity ON audit_logs (entity_type, entity_id, created_at DESC);
CREATE INDEX IF NOT EXISTS idx_audit_logs_actor ON audit_logs (actor_user_id, created_at DESC);
CREATE INDEX IF NOT EXISTS idx_games_rules_search ON game_rules USING GIN (to_tsvector('english', title || ' ' || body_markdown));
