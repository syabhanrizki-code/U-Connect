-- 005d (WP-13, FOR-07): create private reports for visible posts or comments.
-- Lock order: account -> parent post -> comment.
BEGIN;

CREATE FUNCTION public.create_report(
  p_post_id uuid,
  p_comment_id uuid,
  p_reason text
)
RETURNS jsonb
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = ''
AS $$
DECLARE
  v_uid       uuid := (SELECT auth.uid());
  v_status    text;
  v_confirmed boolean;
  v_post_id   uuid;
  v_post_status text;
  v_comment_status text;
  v_locked_post_id uuid;
  v_reason    text := regexp_replace(p_reason, '^\s+|\s+$', '', 'g');
  v_report_id uuid;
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

  IF (p_post_id IS NOT NULL) = (p_comment_id IS NOT NULL)
     OR v_reason IS NULL OR char_length(v_reason) NOT BETWEEN 1 AND 500 THEN
    RAISE EXCEPTION USING ERRCODE = 'PT400', MESSAGE = 'INVALID_INPUT';
  END IF;

  IF p_post_id IS NOT NULL THEN
    SELECT p.status
      INTO v_post_status
    FROM public.discussion_posts p
    WHERE p.id = p_post_id
    FOR UPDATE;

    IF NOT FOUND OR v_post_status IS DISTINCT FROM 'visible' THEN
      RAISE EXCEPTION USING ERRCODE = 'PT404', MESSAGE = 'NOT_AVAILABLE';
    END IF;
  ELSE
    SELECT c.post_id
      INTO v_post_id
    FROM public.discussion_comments c
    WHERE c.id = p_comment_id;

    IF NOT FOUND THEN
      RAISE EXCEPTION USING ERRCODE = 'PT404', MESSAGE = 'NOT_AVAILABLE';
    END IF;

    SELECT p.status
      INTO v_post_status
    FROM public.discussion_posts p
    WHERE p.id = v_post_id
    FOR UPDATE;

    IF NOT FOUND OR v_post_status IS DISTINCT FROM 'visible' THEN
      RAISE EXCEPTION USING ERRCODE = 'PT404', MESSAGE = 'NOT_AVAILABLE';
    END IF;

    SELECT c.status, c.post_id
      INTO v_comment_status, v_locked_post_id
    FROM public.discussion_comments c
    WHERE c.id = p_comment_id
    FOR UPDATE;

    IF NOT FOUND OR v_comment_status IS DISTINCT FROM 'visible'
       OR v_locked_post_id IS DISTINCT FROM v_post_id THEN
      RAISE EXCEPTION USING ERRCODE = 'PT404', MESSAGE = 'NOT_AVAILABLE';
    END IF;
  END IF;

  INSERT INTO private.reports (reporter_id, post_id, comment_id, reason)
  VALUES (v_uid, p_post_id, p_comment_id, v_reason)
  RETURNING id INTO v_report_id;

  RETURN jsonb_build_object('id', v_report_id, 'status', 'pending');
END;
$$;

REVOKE ALL ON FUNCTION public.create_report(uuid, uuid, text)
  FROM PUBLIC, anon, authenticated;
GRANT EXECUTE ON FUNCTION public.create_report(uuid, uuid, text)
  TO authenticated;

COMMIT;

-- Manual verification after deployment:
-- * active account can report a visible post or visible comment (exactly one target).
-- * both-null targets, both-set targets, and spaces/Enter/Tab-only reasons are invalid.
-- * hidden/deleted targets return NOT_AVAILABLE.
-- * normal users cannot read private.reports; only trusted admin operations can review them.
