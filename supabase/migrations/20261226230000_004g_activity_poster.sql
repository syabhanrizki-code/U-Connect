-- =====================================================================
-- U-Connect | Migration 004g — Optional Activity Poster (Storage + RPC)
-- Isi:
--   1) Tambah kolom nullable poster_path pada public.activities
--   2) Private Storage bucket 'activity-posters' (2 MiB, jpg/png/webp) + RLS
--   3) Update create_activity & edit_activity dengan p_poster_path opsional
--      (backward-compatible via DEFAULT NULL / p_clear_poster DEFAULT false)
--   4) Update list_activities & get_my_activities untuk menyertakan poster_path
--      (get_my_activities me-redact poster_path jadi NULL saat is_hidden = true)
-- =====================================================================

BEGIN;

-- 1. Kolom poster_path (opsional / nullable)
ALTER TABLE public.activities
  ADD COLUMN IF NOT EXISTS poster_path text;

-- 2. Private bucket activity-posters (selaras dengan profile-photos di 003)
INSERT INTO storage.buckets (id, name, public, file_size_limit, allowed_mime_types)
VALUES (
  'activity-posters',
  'activity-posters',
  false,
  2097152,
  ARRAY['image/jpeg', 'image/png', 'image/webp']
)
ON CONFLICT (id) DO UPDATE
  SET public = EXCLUDED.public,
      file_size_limit = EXCLUDED.file_size_limit,
      allowed_mime_types = EXCLUDED.allowed_mime_types;

-- Upload: hanya akun active, ke folder sendiri <auth.uid()>/<uuid>.<ext>
DROP POLICY IF EXISTS activity_posters_insert_own ON storage.objects;
CREATE POLICY activity_posters_insert_own ON storage.objects
  FOR INSERT TO authenticated
  WITH CHECK (
    bucket_id = 'activity-posters'
    AND (SELECT private.is_active())
    AND split_part(objects.name, '/', 1) = (SELECT auth.uid())::text
    AND objects.name ~ '^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}/[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}\.(jpg|png|webp)$'
  );

-- Baca: akun active untuk objek sendiri atau poster kegiatan yang boleh dilihat
DROP POLICY IF EXISTS activity_posters_select ON storage.objects;
CREATE POLICY activity_posters_select ON storage.objects
  FOR SELECT TO authenticated
  USING (
    bucket_id = 'activity-posters'
    AND (SELECT private.is_active())
    AND (
      split_part(objects.name, '/', 1) = (SELECT auth.uid())::text
      OR EXISTS (
        SELECT 1
        FROM public.activities a
        WHERE a.poster_path = objects.name
          AND NOT a.is_hidden
          AND (
            a.status = 'published'
            OR a.created_by = (SELECT auth.uid())
            OR private.is_activity_participant(a.id)
          )
      )
    )
  );

-- Sengaja tanpa policy UPDATE/DELETE: objek immutable, cleanup oleh operator.

-- 3. Update create_activity (drop overload lama agar tidak ambigu di PostgREST)
DROP FUNCTION IF EXISTS public.create_activity(text, text, text, text, timestamptz, timestamptz, text);

CREATE FUNCTION public.create_activity(
  p_title text,
  p_description text,
  p_type text,
  p_category text,
  p_start_at timestamptz,
  p_end_at timestamptz,
  p_location text,
  p_poster_path text DEFAULT NULL
)
RETURNS jsonb
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = ''
AS $function$
DECLARE
  v_uid         uuid := (SELECT auth.uid());
  v_status      text;
  v_role        text;
  v_confirmed   boolean;
  v_title       text := btrim(p_title);
  v_description text := btrim(p_description);
  v_location    text := btrim(p_location);
  v_poster_path text := nullif(btrim(p_poster_path), '');
  v_result      jsonb;
BEGIN
  IF v_uid IS NULL THEN
    RAISE EXCEPTION USING ERRCODE = 'PT401', MESSAGE = 'SESSION_REQUIRED';
  END IF;

  SELECT a.status, a.role, (u.email_confirmed_at IS NOT NULL)
    INTO v_status, v_role, v_confirmed
  FROM private.account_private a
  JOIN auth.users u ON u.id = a.user_id
  WHERE a.user_id = v_uid
  FOR UPDATE OF a;

  IF NOT FOUND OR v_confirmed IS NOT TRUE OR v_status <> 'active' THEN
    RAISE EXCEPTION USING ERRCODE = 'PT403', MESSAGE = 'ACCOUNT_NOT_ACTIVE';
  END IF;

  IF v_title IS NULL OR char_length(v_title) NOT BETWEEN 1 AND 120
     OR v_description IS NULL OR char_length(v_description) NOT BETWEEN 1 AND 2000
     OR v_location IS NULL OR char_length(v_location) NOT BETWEEN 1 AND 200
     OR p_type IS NULL OR p_type NOT IN ('campus_event','open_activity')
     OR p_category IS NULL OR p_category NOT IN ('academic','organization','sports','social','other')
     OR p_start_at IS NULL OR NOT isfinite(p_start_at)
     OR p_end_at IS NULL OR NOT isfinite(p_end_at)
     OR p_end_at <= p_start_at THEN
    RAISE EXCEPTION USING ERRCODE = 'PT400', MESSAGE = 'INVALID_INPUT';
  END IF;

  IF p_type = 'campus_event' AND v_role IS DISTINCT FROM 'organizer' THEN
    RAISE EXCEPTION USING ERRCODE = 'PT403', MESSAGE = 'FORBIDDEN';
  END IF;

  -- Validasi poster opsional jika dikirim
  IF v_poster_path IS NOT NULL THEN
    IF v_poster_path !~ '^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}/[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}\.(jpg|png|webp)$' THEN
      RAISE EXCEPTION USING ERRCODE = 'PT400', MESSAGE = 'INVALID_INPUT';
    END IF;
    IF split_part(v_poster_path, '/', 1) <> v_uid::text THEN
      RAISE EXCEPTION USING ERRCODE = 'PT403', MESSAGE = 'FORBIDDEN';
    END IF;
    IF NOT EXISTS (
      SELECT 1 FROM storage.objects o
      WHERE o.bucket_id = 'activity-posters' AND o.name = v_poster_path
    ) THEN
      RAISE EXCEPTION USING ERRCODE = 'PT404', MESSAGE = 'NOT_AVAILABLE';
    END IF;
  END IF;

  -- Dicek setelah lock: waktu tunggu lock ikut diperhitungkan
  IF p_end_at <= clock_timestamp() THEN
    RAISE EXCEPTION USING ERRCODE = 'PT400', MESSAGE = 'INVALID_INPUT';
  END IF;

  INSERT INTO public.activities
    (created_by, title, description, type, category, start_at, end_at, location, poster_path)
  VALUES
    (v_uid, v_title, v_description, p_type, p_category, p_start_at, p_end_at, v_location, v_poster_path)
  RETURNING jsonb_build_object(
    'id', id, 'created_by', created_by, 'title', title,
    'description', description, 'type', type, 'category', category,
    'start_at', start_at, 'end_at', end_at, 'location', location,
    'poster_path', poster_path,
    'status', status, 'is_hidden', is_hidden,
    'created_at', created_at, 'updated_at', updated_at)
  INTO v_result;

  RETURN v_result;
END;
$function$;

REVOKE ALL ON FUNCTION public.create_activity(text, text, text, text, timestamptz, timestamptz, text, text)
  FROM PUBLIC, anon, authenticated;
GRANT EXECUTE ON FUNCTION public.create_activity(text, text, text, text, timestamptz, timestamptz, text, text)
  TO authenticated;

-- 4. Update edit_activity (drop overload lama agar tidak ambigu di PostgREST)
DROP FUNCTION IF EXISTS public.edit_activity(uuid, text, text, text, timestamptz, timestamptz, text);

CREATE FUNCTION public.edit_activity(
  p_activity_id uuid,
  p_title text,
  p_description text,
  p_category text,
  p_start_at timestamptz,
  p_end_at timestamptz,
  p_location text,
  p_poster_path text DEFAULT NULL,
  p_clear_poster boolean DEFAULT false
)
RETURNS jsonb
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = ''
AS $function$
DECLARE
  v_uid         uuid := (SELECT auth.uid());
  v_status      text;
  v_role        text;
  v_confirmed   boolean;
  v_act         public.activities%ROWTYPE;
  v_title       text := btrim(p_title);
  v_description text := btrim(p_description);
  v_location    text := btrim(p_location);
  v_poster_path text := nullif(btrim(p_poster_path), '');
  v_next_poster text;
  v_result      jsonb;
BEGIN
  IF v_uid IS NULL THEN
    RAISE EXCEPTION USING ERRCODE = 'PT401', MESSAGE = 'SESSION_REQUIRED';
  END IF;

  SELECT a.status, a.role, (u.email_confirmed_at IS NOT NULL)
    INTO v_status, v_role, v_confirmed
  FROM private.account_private a
  JOIN auth.users u ON u.id = a.user_id
  WHERE a.user_id = v_uid
  FOR UPDATE OF a;

  IF NOT FOUND OR v_confirmed IS NOT TRUE OR v_status <> 'active' THEN
    RAISE EXCEPTION USING ERRCODE = 'PT403', MESSAGE = 'ACCOUNT_NOT_ACTIVE';
  END IF;

  SELECT * INTO v_act FROM public.activities WHERE id = p_activity_id FOR UPDATE;

  IF NOT FOUND OR v_act.is_hidden THEN
    RAISE EXCEPTION USING ERRCODE = 'PT404', MESSAGE = 'NOT_AVAILABLE';
  END IF;
  IF v_act.created_by <> v_uid THEN
    RAISE EXCEPTION USING ERRCODE = 'PT403', MESSAGE = 'FORBIDDEN';
  END IF;
  IF v_act.status <> 'published' OR v_act.end_at <= clock_timestamp() THEN
    RAISE EXCEPTION USING ERRCODE = 'PT409', MESSAGE = 'ACTIVITY_CLOSED';
  END IF;
  IF v_act.type = 'campus_event' AND v_role IS DISTINCT FROM 'organizer' THEN
    RAISE EXCEPTION USING ERRCODE = 'PT403', MESSAGE = 'FORBIDDEN';
  END IF;

  IF v_title IS NULL OR char_length(v_title) NOT BETWEEN 1 AND 120
     OR v_description IS NULL OR char_length(v_description) NOT BETWEEN 1 AND 2000
     OR v_location IS NULL OR char_length(v_location) NOT BETWEEN 1 AND 200
     OR p_category IS NULL OR p_category NOT IN ('academic','organization','sports','social','other')
     OR p_start_at IS NULL OR NOT isfinite(p_start_at)
     OR p_end_at IS NULL OR NOT isfinite(p_end_at)
     OR p_end_at <= p_start_at
     OR p_end_at <= clock_timestamp() THEN
    RAISE EXCEPTION USING ERRCODE = 'PT400', MESSAGE = 'INVALID_INPUT';
  END IF;

  -- Tentukan poster_path baru: hapus jika p_clear_poster = true, ganti jika p_poster_path diisi, atau pertahankan
  IF COALESCE(p_clear_poster, false) THEN
    v_next_poster := NULL;
  ELSIF v_poster_path IS NOT NULL THEN
    IF v_poster_path IS DISTINCT FROM v_act.poster_path THEN
      IF v_poster_path !~ '^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}/[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}\.(jpg|png|webp)$' THEN
        RAISE EXCEPTION USING ERRCODE = 'PT400', MESSAGE = 'INVALID_INPUT';
      END IF;
      IF split_part(v_poster_path, '/', 1) <> v_uid::text THEN
        RAISE EXCEPTION USING ERRCODE = 'PT403', MESSAGE = 'FORBIDDEN';
      END IF;
      IF NOT EXISTS (
        SELECT 1 FROM storage.objects o
        WHERE o.bucket_id = 'activity-posters' AND o.name = v_poster_path
      ) THEN
        RAISE EXCEPTION USING ERRCODE = 'PT404', MESSAGE = 'NOT_AVAILABLE';
      END IF;
    END IF;
    v_next_poster := v_poster_path;
  ELSE
    v_next_poster := v_act.poster_path;
  END IF;

  UPDATE public.activities
     SET title = v_title,
         description = v_description,
         category = p_category,
         start_at = p_start_at,
         end_at = p_end_at,
         location = v_location,
         poster_path = v_next_poster,
         updated_at = now()
   WHERE id = p_activity_id
  RETURNING jsonb_build_object(
    'id', id, 'created_by', created_by, 'title', title,
    'description', description, 'type', type, 'category', category,
    'start_at', start_at, 'end_at', end_at, 'location', location,
    'poster_path', poster_path,
    'status', status, 'is_hidden', is_hidden,
    'created_at', created_at, 'updated_at', updated_at)
  INTO v_result;

  RETURN v_result;
END;
$function$;

REVOKE ALL ON FUNCTION public.edit_activity(uuid, text, text, text, timestamptz, timestamptz, text, text, boolean)
  FROM PUBLIC, anon, authenticated;
GRANT EXECUTE ON FUNCTION public.edit_activity(uuid, text, text, text, timestamptz, timestamptz, text, text, boolean)
  TO authenticated;

-- 5. Update list_activities untuk menyertakan poster_path
CREATE OR REPLACE FUNCTION public.list_activities(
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
  IF v_uid IS NULL THEN
    RAISE EXCEPTION USING ERRCODE = 'PT401', MESSAGE = 'SESSION_REQUIRED';
  END IF;

  IF NOT (SELECT private.is_active()) THEN
    RAISE EXCEPTION USING ERRCODE = 'PT403', MESSAGE = 'ACCOUNT_NOT_ACTIVE';
  END IF;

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
        'poster_path',      q.poster_path,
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
           a.start_at, a.end_at, a.location, a.poster_path, a.status, a.is_hidden,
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

-- 6. Update get_my_activities (tetap redact poster_path saat is_hidden = true)
CREATE OR REPLACE FUNCTION public.get_my_activities(
  p_kind text,
  p_limit integer DEFAULT 20,
  p_offset integer DEFAULT 0
)
RETURNS jsonb
LANGUAGE plpgsql
STABLE
SECURITY DEFINER
SET search_path = ''
AS $$
DECLARE
  v_uid        uuid := (SELECT auth.uid());
  v_kind       text := btrim(p_kind);
  v_limit      integer := COALESCE(p_limit, 20);
  v_offset     integer := COALESCE(p_offset, 0);
  v_server_now timestamptz := now();
  v_server_iso text;
  v_result     jsonb;
BEGIN
  IF v_uid IS NULL THEN
    RAISE EXCEPTION USING ERRCODE = 'PT401', MESSAGE = 'SESSION_REQUIRED';
  END IF;

  IF NOT (SELECT private.is_active()) THEN
    RAISE EXCEPTION USING ERRCODE = 'PT403', MESSAGE = 'ACCOUNT_NOT_ACTIVE';
  END IF;

  IF v_kind IS NULL OR v_kind NOT IN ('created', 'joined')
     OR v_limit < 1 OR v_limit > 50 OR v_offset < 0 THEN
    RAISE EXCEPTION USING ERRCODE = 'PT400', MESSAGE = 'INVALID_INPUT';
  END IF;

  v_server_iso := to_char(v_server_now AT TIME ZONE 'UTC',
                          'YYYY-MM-DD"T"HH24:MI:SS.US"Z"');

  SELECT COALESCE(
    jsonb_agg(
      jsonb_build_object(
        'id', q.id,
        'created_by', CASE WHEN q.is_hidden THEN NULL ELSE q.created_by END,
        'title', CASE WHEN q.is_hidden THEN NULL ELSE q.title END,
        'description', CASE WHEN q.is_hidden THEN NULL ELSE q.description END,
        'type', CASE WHEN q.is_hidden THEN NULL ELSE q.type END,
        'category', CASE WHEN q.is_hidden THEN NULL ELSE q.category END,
        'start_at', CASE WHEN q.is_hidden THEN NULL ELSE
          to_char(q.start_at AT TIME ZONE 'UTC', 'YYYY-MM-DD"T"HH24:MI:SS.US"Z"') END,
        'end_at', CASE WHEN q.is_hidden THEN NULL ELSE
          to_char(q.end_at AT TIME ZONE 'UTC', 'YYYY-MM-DD"T"HH24:MI:SS.US"Z"') END,
        'location', CASE WHEN q.is_hidden THEN NULL ELSE q.location END,
        'poster_path', CASE WHEN q.is_hidden THEN NULL ELSE q.poster_path END,
        'status', q.status,
        'is_hidden', q.is_hidden,
        'created_at', CASE WHEN q.is_hidden THEN NULL ELSE
          to_char(q.created_at AT TIME ZONE 'UTC', 'YYYY-MM-DD"T"HH24:MI:SS.US"Z"') END,
        'updated_at', CASE WHEN q.is_hidden THEN NULL ELSE
          to_char(q.updated_at AT TIME ZONE 'UTC', 'YYYY-MM-DD"T"HH24:MI:SS.US"Z"') END,
        'server_now', v_server_iso,
        'effective_status', CASE
          WHEN q.is_hidden THEN 'hidden'
          WHEN q.status = 'cancelled' THEN 'cancelled'
          WHEN q.end_at <= v_server_now THEN 'ended'
          WHEN q.start_at > v_server_now THEN 'upcoming'
          ELSE 'ongoing'
        END
      )
      ORDER BY q.created_at DESC, q.id DESC
    ),
    '[]'::jsonb
  )
  INTO v_result
  FROM (
    SELECT a.id, a.created_by, a.title, a.description, a.type, a.category,
           a.start_at, a.end_at, a.location, a.poster_path, a.status, a.is_hidden,
           a.created_at, a.updated_at
    FROM public.activities a
    WHERE (
      (v_kind = 'created' AND a.created_by = v_uid)
      OR
      (v_kind = 'joined' AND EXISTS (
        SELECT 1
        FROM public.activity_participants ap
        WHERE ap.activity_id = a.id AND ap.user_id = v_uid
      ))
    )
    ORDER BY a.created_at DESC, a.id DESC
    LIMIT v_limit OFFSET v_offset
  ) q;

  RETURN v_result;
END;
$$;

REVOKE ALL ON FUNCTION public.get_my_activities(text, integer, integer)
  FROM PUBLIC, anon, authenticated;
GRANT EXECUTE ON FUNCTION public.get_my_activities(text, integer, integer)
  TO authenticated;

COMMIT;
