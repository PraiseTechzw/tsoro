/**
 * Cultural catalogue repository (read-only public queries with parameterized SQL).
 * All sort columns are strictly allowlisted; no user input is concatenated into SQL.
 */

const ALLOWED_SORT_COLUMNS = Object.freeze({
  name: "g.canonical_name ASC",
  newest: "g.created_at DESC",
  players: "g.max_players DESC, g.canonical_name ASC",
});

export function createCatalogueRepository(db) {
  async function listCategories() {
    const result = await db.query(
      `SELECT slug, name, description, sort_order
       FROM categories
       ORDER BY sort_order ASC, name ASC`
    );
    return result.rows ?? [];
  }

  async function listLanguages() {
    const result = await db.query(
      `SELECT code, name, native_name, is_zimbabwean
       FROM languages
       ORDER BY is_zimbabwean DESC, name ASC`
    );
    return result.rows ?? [];
  }

  /**
   * Lists published games with optional category, verification status, playable, and search filters.
   */
  async function listGames({
    categorySlug = null,
    verificationStatus = null,
    playableOnly = false,
    search = null,
    sort = "name",
    limit = 50,
    offset = 0,
  } = {}) {
    const safeLimit = Math.min(Math.max(Number.parseInt(String(limit), 10) || 50, 1), 100);
    const safeOffset = Math.max(Number.parseInt(String(offset), 10) || 0, 0);
    const orderBy = ALLOWED_SORT_COLUMNS[sort] ?? ALLOWED_SORT_COLUMNS.name;

    const conditions = ["g.is_published = TRUE"];
    const params = [];

    if (playableOnly) {
      conditions.push("g.is_playable = TRUE");
    }
    if (verificationStatus) {
      params.push(verificationStatus);
      conditions.push(`g.verification_status = $${params.length}`);
    }
    if (categorySlug) {
      params.push(categorySlug);
      conditions.push(
        `EXISTS (SELECT 1 FROM game_categories gc WHERE gc.game_id = g.id AND gc.category_slug = $${params.length})`
      );
    }
    if (search && search.trim()) {
      params.push(`%${search.trim()}%`);
      conditions.push(
        `(g.canonical_name ILIKE $${params.length} OR g.summary ILIKE $${params.length} OR g.family ILIKE $${params.length})`
      );
    }

    params.push(safeLimit, safeOffset);

    const result = await db.query(
      `SELECT g.id, g.slug, g.canonical_name, g.family, g.summary, g.heritage_origin,
              g.min_players, g.max_players, g.verification_status, g.is_playable, g.engine_key
       FROM games g
       WHERE ${conditions.join(" AND ")}
       ORDER BY ${orderBy}
       LIMIT $${params.length - 1} OFFSET $${params.length}`,
      params
    );
    return result.rows ?? [];
  }

  async function getGameBySlug(slug) {
    if (!slug || typeof slug !== "string") return null;
    const gameRes = await db.query(
      `SELECT id, slug, canonical_name, family, summary, heritage_origin,
              min_players, max_players, verification_status, is_playable, is_published, engine_key
       FROM games
       WHERE slug = $1 AND is_published = TRUE`,
      [slug]
    );
    const game = gameRes.rows?.[0];
    if (!game) return null;

    const [categoriesRes, variationsRes, sourcesRes] = await Promise.all([
      db.query(
        `SELECT c.slug, c.name
         FROM game_categories gc
         JOIN categories c ON c.slug = gc.category_slug
         WHERE gc.game_id = $1
         ORDER BY c.sort_order ASC`,
        [game.id]
      ),
      db.query(
        `SELECT id, slug, name, description, ruleset_json, verification_status
         FROM game_variations
         WHERE game_id = $1
         ORDER BY name ASC`,
        [game.id]
      ),
      db.query(
        `SELECT id, source_type, title, author_or_custodian, publication_year, reference_url, citation_notes
         FROM cultural_sources
         WHERE game_id = $1
         ORDER BY created_at ASC`,
        [game.id]
      ),
    ]);

    return {
      ...game,
      categories: categoriesRes.rows ?? [],
      variations: variationsRes.rows ?? [],
      sources: sourcesRes.rows ?? [],
    };
  }

  return Object.freeze({
    listCategories,
    listLanguages,
    listGames,
    getGameBySlug,
  });
}
