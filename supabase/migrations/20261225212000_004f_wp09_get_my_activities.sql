-- 004f (WP-09): return the authenticated user's created or joined activities.
BEGIN;

CREATE FUNCTION public.get_my_activities(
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
           a.start_at, a.end_at, a.location, a.status, a.is_hidden,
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
