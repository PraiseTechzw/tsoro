-- Rema Digital Games — Rollback for Migration 001 (Initial Schema)
-- Drops tables in strict reverse dependency order.
-- Intended for staging/recovery rollback testing; never run casually against production data.

DROP INDEX IF EXISTS idx_games_rules_search;
DROP INDEX IF EXISTS idx_audit_logs_actor;
DROP INDEX IF EXISTS idx_audit_logs_entity;
DROP INDEX IF EXISTS idx_notifications_user_unread;
DROP INDEX IF EXISTS idx_moderation_reports_status;
DROP INDEX IF EXISTS idx_submissions_status_created;
DROP INDEX IF EXISTS idx_player_stats_leaderboard;
DROP INDEX IF EXISTS idx_game_moves_session_seq;
DROP INDEX IF EXISTS idx_game_sessions_game_mode;
DROP INDEX IF EXISTS idx_game_sessions_status_updated;
DROP INDEX IF EXISTS idx_game_categories_slug;
DROP INDEX IF EXISTS idx_game_names_game_lang;
DROP INDEX IF EXISTS idx_games_published_playable;
DROP INDEX IF EXISTS idx_games_verification_status;

DROP TABLE IF EXISTS audit_logs;
DROP TABLE IF EXISTS notifications;
DROP TABLE IF EXISTS moderation_reports;
DROP TABLE IF EXISTS submission_reviews;
DROP TABLE IF EXISTS cultural_submissions;
DROP TABLE IF EXISTS user_achievements;
DROP TABLE IF EXISTS achievements;
DROP TABLE IF EXISTS invitations;
DROP TABLE IF EXISTS friends;
DROP TABLE IF EXISTS player_statistics;
DROP TABLE IF EXISTS game_results;
DROP TABLE IF EXISTS game_moves;
DROP TABLE IF EXISTS session_players;
DROP TABLE IF EXISTS game_sessions;
DROP TABLE IF EXISTS seasons;
DROP TABLE IF EXISTS media_assets;
DROP TABLE IF EXISTS cultural_sources;
DROP TABLE IF EXISTS game_rules;
DROP TABLE IF EXISTS game_variations;
DROP TABLE IF EXISTS game_regions;
DROP TABLE IF EXISTS game_categories;
DROP TABLE IF EXISTS game_names;
DROP TABLE IF EXISTS games;
DROP TABLE IF EXISTS regions;
DROP TABLE IF EXISTS languages;
DROP TABLE IF EXISTS categories;
DROP TABLE IF EXISTS user_roles;
DROP TABLE IF EXISTS roles;
DROP TABLE IF EXISTS profiles;
DROP TABLE IF EXISTS users;
