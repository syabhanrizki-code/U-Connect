-- 006b (WP-15, NOT-01, NOT-04..05): notifications read RLS, mark_notification_read, and get_unread_count.
BEGIN;

REVOKE ALL ON TABLE public.notifications FROM PUBLIC, anon, authenticated;
GRANT SELECT ON TABLE public.notifications TO authenticated;

CREATE POLICY notifications_read_own ON public.notifications
  FOR SELECT TO authenticated
  USING (
    (SELECT private.is_active())
    AND recipient_id = (SELECT auth.uid())
  );

CREATE FUNCTION public.mark_notification_read(p_notification_id uuid)
RETURNS jsonb
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = ''
AS $$
DECLARE
  v_uid        uuid := (SELECT auth.uid());
  v_status     text;
  v_confirmed  boolean;
  v_id         uuid;
  v_recipient  uuid;
  v_kind       text;
  v_target_id  uuid;
  v_actor_id   uuid;
  v_created_at timestamptz;
  v_read_at    timestamptz;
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

  IF p_notification_id IS NULL THEN
    RAISE EXCEPTION USING ERRCODE = 'PT400', MESSAGE = 'INVALID_INPUT';
  END IF;

  SELECT n.id, n.recipient_id, n.kind, n.target_id, n.source_actor_id,
         n.created_at, n.read_at
    INTO v_id, v_recipient, v_kind, v_target_id, v_actor_id,
         v_created_at, v_read_at
  FROM public.notifications n
  WHERE n.id = p_notification_id
    AND n.recipient_id = v_uid
  FOR UPDATE;

  IF NOT FOUND THEN
    RAISE EXCEPTION USING ERRCODE = 'PT404', MESSAGE = 'NOT_AVAILABLE';
  END IF;

  UPDATE public.notifications n
     SET read_at = COALESCE(n.read_at, clock_timestamp())
   WHERE n.id = v_id
  RETURNING n.read_at INTO v_read_at;

  RETURN jsonb_build_object(
    'id', v_id,
    'recipient_id', v_recipient,
    'kind', v_kind,
    'target_id', v_target_id,
    'source_actor_id', v_actor_id,
    'created_at', to_char(v_created_at AT TIME ZONE 'UTC',
                          'YYYY-MM-DD"T"HH24:MI:SS.US"Z"'),
    'read_at', to_char(v_read_at AT TIME ZONE 'UTC',
                       'YYYY-MM-DD"T"HH24:MI:SS.US"Z"')
  );
END;
$$;

REVOKE ALL ON FUNCTION public.mark_notification_read(uuid)
  FROM PUBLIC, anon, authenticated;
GRANT EXECUTE ON FUNCTION public.mark_notification_read(uuid)
  TO authenticated;

CREATE FUNCTION public.get_unread_count()
RETURNS jsonb
LANGUAGE plpgsql
STABLE
SECURITY DEFINER
SET search_path = ''
AS $$
DECLARE
  v_uid   uuid := (SELECT auth.uid());
  v_count bigint;
BEGIN
  IF v_uid IS NULL THEN
    RAISE EXCEPTION USING ERRCODE = 'PT401', MESSAGE = 'SESSION_REQUIRED';
  END IF;

  IF NOT (SELECT private.is_active()) THEN
    RAISE EXCEPTION USING ERRCODE = 'PT403', MESSAGE = 'ACCOUNT_NOT_ACTIVE';
  END IF;

  SELECT count(*) INTO v_count
  FROM public.notifications n
  WHERE n.recipient_id = v_uid
    AND n.read_at IS NULL;

  RETURN jsonb_build_object('count', v_count);
END;
$$;

REVOKE ALL ON FUNCTION public.get_unread_count()
  FROM PUBLIC, anon, authenticated;
GRANT EXECUTE ON FUNCTION public.get_unread_count()
  TO authenticated;

COMMIT;
