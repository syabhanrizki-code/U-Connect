-- =====================================================================
-- U-Connect | Migration 004a — WP-04 Home Dashboard & Discovery Read
-- Owner  : Saka (BE2)        Reviewer: Zaki (BE1) + Kevin (FE2) + Saban (PM)
-- Sumber : DATABASE_API_SPEC (DOC-04) §01, §04–05, §09–10, §15–16, §19
-- Isi    :
--   1) RPC public.list_activities(...) — untuk Home (WP-04) & Feed (WP-05)
--   2) RLS SELECT policy post_read pada public.discussion_posts —
--      untuk Home recent discussions (WP-04) & Forum feed (WP-10)
-- Catatan:
--   * Bergantung pada Migration 001 (tabel & REVOKE ALL baseline) dan
--     Migration 002 (helper private.is_active()).
--   * Tidak ada tabel/endpoint Home baru; ActivityDTO tanpa participant_count.
--   * Tidak ada data nyata, credential, atau dynamic SQL di file ini.
-- =====================================================================

BEGIN;

-- ---------------------------------------------------------------------
-- 1. RPC public.list_activities — DSC-01 (Home) & DSC-02..05 (Discovery)
--    Contract: POST /rest/v1/rpc/list_activities -> jsonb array
-- ---------------------------------------------------------------------
CREATE FUNCTION public.list_activities(
  p_upcoming boolean DEFAULT false,
  p_limit    integer DEFAULT 20,
  p_offset   integer DEFAULT 0,
  p_search   text    DEFAULT NULL,
  p_category text    DEFAULT NULL,
  p_type     text    DEFAULT NULL
)
RETURNS jsonb
LANGUAGE plpgsql
STABLE
SECURITY DEFINER
SET search_path = ''
AS $$
DECLARE
  v_uid        uuid := (SELECT auth.uid());
  v_limit      integer := COALESCE(p_limit, 20);
  v_offset     integer := COALESCE(p_offset, 0);
  v_upcoming   boolean := COALESCE(p_upcoming, false);
  v_search     text := nullif(btrim(p_search), '');
  v_category   text := nullif(btrim(p_category), '');
  v_type       text := nullif(btrim(p_type), '');
  v_server_now timestamptz := now();
  v_server_iso text;
  v_result     jsonb;
BEGIN
  -- Gate autentikasi & akun aktif (dibaca dari DB, bukan JWT metadata)
  IF v_uid IS NULL THEN
    RAISE EXCEPTION USING ERRCODE = 'PT401', MESSAGE = 'SESSION_REQUIRED';
  END IF;

  IF NOT (SELECT private.is_active()) THEN
    RAISE EXCEPTION USING ERRCODE = 'PT403', MESSAGE = 'ACCOUNT_NOT_ACTIVE';
  END IF;

  -- Validasi pagination & input allowlist sebelum query
  IF v_limit < 1 OR v_limit > 50 OR v_offset < 0 THEN
    RAISE EXCEPTION USING ERRCODE = 'PT400', MESSAGE = 'INVALID_INPUT';
  END IF;

  IF v_search IS NOT NULL AND char_length(v_search) > 120 THEN
    RAISE EXCEPTION USING ERRCODE = 'PT400', MESSAGE = 'INVALID_INPUT';
  END IF;

  IF v_category IS NOT NULL
     AND v_category NOT IN ('academic','organization','sports','social','other') THEN
    RAISE EXCEPTION USING ERRCODE = 'PT400', MESSAGE = 'INVALID_INPUT';
  END IF;

  IF v_type IS NOT NULL
     AND v_type NOT IN ('campus_event','open_activity') THEN
    RAISE EXCEPTION USING ERRCODE = 'PT400', MESSAGE = 'INVALID_INPUT';
  END IF;

  v_server_iso := to_char(v_server_now AT TIME ZONE 'UTC',
                          'YYYY-MM-DD"T"HH24:MI:SS.US"Z"');

  -- Fixed SQL; strpos menjaga '%' dan '_' diperlakukan sebagai karakter literal
  SELECT COALESCE(
    jsonb_agg(
      jsonb_build_object(
        'id',               q.id,
        'created_by',       q.created_by,
        'title',            q.title,
        'description',      q.description,
        'type',             q.type,
        'category',         q.category,
        'start_at',         to_char(q.start_at   AT TIME ZONE 'UTC', 'YYYY-MM-DD"T"HH24:MI:SS.US"Z"'),
        'end_at',           to_char(q.end_at     AT TIME ZONE 'UTC', 'YYYY-MM-DD"T"HH24:MI:SS.US"Z"'),
        'location',         q.location,
        'status',           q.status,
        'is_hidden',        q.is_hidden,
        'created_at',       to_char(q.created_at AT TIME ZONE 'UTC', 'YYYY-MM-DD"T"HH24:MI:SS.US"Z"'),
        'updated_at',       to_char(q.updated_at AT TIME ZONE 'UTC', 'YYYY-MM-DD"T"HH24:MI:SS.US"Z"'),
        'server_now',       v_server_iso,
        'effective_status', CASE
                              WHEN q.start_at > v_server_now THEN 'upcoming'
                              ELSE 'ongoing'
                            END
      )
      ORDER BY q.start_at ASC, q.id ASC
    ),
    '[]'::jsonb
  )
  INTO v_result
  FROM (
    SELECT a.id, a.created_by, a.title, a.description, a.type, a.category,
           a.start_at, a.end_at, a.location, a.status, a.is_hidden,
           a.created_at, a.updated_at
    FROM public.activities a
    WHERE a.status = 'published'
      AND NOT a.is_hidden
      AND a.end_at > v_server_now
      AND (NOT v_upcoming OR a.start_at > v_server_now)
      AND (v_category IS NULL OR a.category = v_category)
      AND (v_type     IS NULL OR a.type     = v_type)
      AND (v_search   IS NULL OR strpos(lower(a.title), lower(v_search)) > 0)
    ORDER BY a.start_at ASC, a.id ASC
    LIMIT v_limit OFFSET v_offset
  ) q;

  RETURN v_result;
END;
$$;

REVOKE ALL ON FUNCTION public.list_activities(boolean, integer, integer, text, text, text)
  FROM PUBLIC, anon, authenticated;
GRANT EXECUTE ON FUNCTION public.list_activities(boolean, integer, integer, text, text, text)
  TO authenticated;

-- ---------------------------------------------------------------------
-- 2. RLS SELECT untuk public.discussion_posts (Home & Forum Read)
--    Baseline REVOKE ALL sudah dilakukan di Migration 001.
--    Hanya akun active yang boleh membaca post dengan status = 'visible'.
-- ---------------------------------------------------------------------
GRANT SELECT ON public.discussion_posts TO authenticated;

CREATE POLICY post_read ON public.discussion_posts
  FOR SELECT TO authenticated
  USING (
    (SELECT private.is_active()) AND status = 'visible'
  );

COMMIT;

-- =====================================================================
-- VERIFIKASI MANUAL (setelah apply oleh Zaki di dev; bukan bagian migration)
-- =====================================================================
-- 1) Postman WP-04 Home Upcoming:
--    POST {{BASE_URL}}/rest/v1/rpc/list_activities
--    {"p_upcoming":true,"p_limit":5,"p_offset":0,"p_search":null,"p_category":null,"p_type":null}
-- 2) Postman WP-04 Home Recent Discussions:
--    GET {{BASE_URL}}/rest/v1/discussion_posts?select=*&order=created_at.desc,id.desc&limit=5
-- 3) Uji negatif: TOKEN_PENDING / TOKEN_RESTRICTED -> 403 ACCOUNT_NOT_ACTIVE / []
--    dan tanpa token -> 401.
