-- 004c (WP-06/07, ACT-02..04): edit_activity, cancel_activity, RLS SELECT activities.
-- Lock order: private.account_private (actor) -> public.activities (target).

CREATE FUNCTION public.edit_activity(
  p_activity_id uuid,
  p_title text,
  p_description text,
  p_category text,
  p_start_at timestamptz,
  p_end_at timestamptz,
  p_location text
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

  UPDATE public.activities
     SET title = v_title, description = v_description, category = p_category,
         start_at = p_start_at, end_at = p_end_at, location = v_location,
         updated_at = now()
   WHERE id = p_activity_id
  RETURNING jsonb_build_object(
    'id', id, 'created_by', created_by, 'title', title,
    'description', description, 'type', type, 'category', category,
    'start_at', start_at, 'end_at', end_at, 'location', location,
    'status', status, 'is_hidden', is_hidden,
    'created_at', created_at, 'updated_at', updated_at)
  INTO v_result;

  RETURN v_result;
END;
$function$;

CREATE FUNCTION public.cancel_activity(p_activity_id uuid)
RETURNS jsonb
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = ''
AS $function$
DECLARE
  v_uid       uuid := (SELECT auth.uid());
  v_status    text;
  v_confirmed boolean;
  v_act       public.activities%ROWTYPE;
BEGIN
  IF v_uid IS NULL THEN
    RAISE EXCEPTION USING ERRCODE = 'PT401', MESSAGE = 'SESSION_REQUIRED';
  END IF;

  SELECT a.status, (u.email_confirmed_at IS NOT NULL)
    INTO v_status, v_confirmed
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

  IF v_act.status = 'published' THEN
    UPDATE public.activities
       SET status = 'cancelled', updated_at = now()
     WHERE id = p_activity_id;
  END IF;

  RETURN jsonb_build_object('id', p_activity_id, 'status', 'cancelled');
END;
$function$;

-- Helper definer: policy activities tidak perlu membaca participants lewat RLS
CREATE FUNCTION private.is_activity_participant(p_activity_id uuid)
RETURNS boolean
LANGUAGE sql
STABLE
SECURITY DEFINER
SET search_path = ''
AS $function$
  SELECT EXISTS (
    SELECT 1 FROM public.activity_participants p
    WHERE p.activity_id = p_activity_id AND p.user_id = (SELECT auth.uid())
  );
$function$;

REVOKE ALL ON FUNCTION public.edit_activity(uuid,text,text,text,timestamptz,timestamptz,text) FROM PUBLIC, anon, authenticated;
REVOKE ALL ON FUNCTION public.cancel_activity(uuid) FROM PUBLIC, anon, authenticated;
REVOKE ALL ON FUNCTION private.is_activity_participant(uuid) FROM PUBLIC, anon, authenticated;
GRANT EXECUTE ON FUNCTION public.edit_activity(uuid,text,text,text,timestamptz,timestamptz,text) TO authenticated;
GRANT EXECUTE ON FUNCTION public.cancel_activity(uuid) TO authenticated;
GRANT EXECUTE ON FUNCTION private.is_activity_participant(uuid) TO authenticated;

REVOKE ALL ON TABLE public.activities FROM anon, authenticated;
GRANT SELECT ON TABLE public.activities TO authenticated;

CREATE POLICY activity_read ON public.activities
  FOR SELECT TO authenticated
  USING (
    (SELECT private.is_active())
    AND NOT is_hidden
    AND (
      status = 'published'
      OR created_by = (SELECT auth.uid())
      OR private.is_activity_participant(id)
    )
  );
