-- 004d (WP-08, ACT-05..06): join_activity and leave_activity.
-- Lock order: actor account -> target activity.
BEGIN;

CREATE FUNCTION public.join_activity(p_activity_id uuid)
RETURNS jsonb
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = ''
AS $$
DECLARE
  v_uid       uuid := (SELECT auth.uid());
  v_status    text;
  v_confirmed boolean;
  v_activity  public.activities%ROWTYPE;
  v_joined_at timestamptz;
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

  IF NOT FOUND THEN
    RAISE EXCEPTION USING ERRCODE = 'PT404', MESSAGE = 'NOT_AVAILABLE';
  END IF;

  IF v_confirmed IS NOT TRUE OR v_status IS DISTINCT FROM 'active' THEN
    RAISE EXCEPTION USING ERRCODE = 'PT403', MESSAGE = 'ACCOUNT_NOT_ACTIVE';
  END IF;

  SELECT a.*
    INTO v_activity
  FROM public.activities a
  WHERE a.id = p_activity_id
  FOR UPDATE;

  IF NOT FOUND THEN
    RAISE EXCEPTION USING ERRCODE = 'PT404', MESSAGE = 'NOT_AVAILABLE';
  END IF;

  IF v_activity.status IS DISTINCT FROM 'published'
     OR v_activity.is_hidden
     OR v_activity.end_at <= clock_timestamp() THEN
    RAISE EXCEPTION USING ERRCODE = 'PT409', MESSAGE = 'ACTIVITY_CLOSED';
  END IF;

  BEGIN
    INSERT INTO public.activity_participants (activity_id, user_id)
    VALUES (p_activity_id, v_uid)
    RETURNING joined_at INTO v_joined_at;
  EXCEPTION WHEN unique_violation THEN
    RAISE EXCEPTION USING ERRCODE = 'PT409', MESSAGE = 'ALREADY_JOINED';
  END;

  RETURN jsonb_build_object(
    'activity_id', p_activity_id,
    'user_id', v_uid,
    'joined_at', to_char(v_joined_at AT TIME ZONE 'UTC',
                         'YYYY-MM-DD"T"HH24:MI:SS.US"Z"')
  );
END;
$$;

REVOKE ALL ON FUNCTION public.join_activity(uuid) FROM PUBLIC, anon, authenticated;
GRANT EXECUTE ON FUNCTION public.join_activity(uuid) TO authenticated;

CREATE FUNCTION public.leave_activity(p_activity_id uuid)
RETURNS jsonb
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = ''
AS $$
DECLARE
  v_uid       uuid := (SELECT auth.uid());
  v_status    text;
  v_confirmed boolean;
  v_activity  public.activities%ROWTYPE;
  v_deleted   uuid;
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

  IF NOT FOUND THEN
    RAISE EXCEPTION USING ERRCODE = 'PT404', MESSAGE = 'NOT_AVAILABLE';
  END IF;

  IF v_confirmed IS NOT TRUE OR v_status IS DISTINCT FROM 'active' THEN
    RAISE EXCEPTION USING ERRCODE = 'PT403', MESSAGE = 'ACCOUNT_NOT_ACTIVE';
  END IF;

  SELECT a.*
    INTO v_activity
  FROM public.activities a
  WHERE a.id = p_activity_id
  FOR UPDATE;

  IF NOT FOUND THEN
    RAISE EXCEPTION USING ERRCODE = 'PT404', MESSAGE = 'NOT_AVAILABLE';
  END IF;

  IF v_activity.status IS DISTINCT FROM 'published'
     OR v_activity.is_hidden
     OR v_activity.end_at <= clock_timestamp() THEN
    RAISE EXCEPTION USING ERRCODE = 'PT409', MESSAGE = 'ACTIVITY_CLOSED';
  END IF;

  DELETE FROM public.activity_participants
  WHERE activity_id = p_activity_id AND user_id = v_uid
  RETURNING activity_id INTO v_deleted;

  IF NOT FOUND THEN
    RAISE EXCEPTION USING ERRCODE = 'PT409', MESSAGE = 'NOT_JOINED';
  END IF;

  RETURN jsonb_build_object('ok', true);
END;
$$;

REVOKE ALL ON FUNCTION public.leave_activity(uuid) FROM PUBLIC, anon, authenticated;
GRANT EXECUTE ON FUNCTION public.leave_activity(uuid) TO authenticated;

COMMIT;
