-- 005c (WP-12, FOR-06): create comments and soft-delete owned comments.
-- Lock order: account -> parent post -> comment.
-- Comment notifications are handled separately by the WP-14 trigger migration.
BEGIN;

CREATE FUNCTION public.create_comment(
  p_post_id uuid,
  p_body text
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
  v_post_status text;
  v_body      text := regexp_replace(p_body, '^\s+|\s+$', '', 'g');
  v_result    jsonb;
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

  IF p_post_id IS NULL THEN
    RAISE EXCEPTION USING ERRCODE = 'PT400', MESSAGE = 'INVALID_INPUT';
  END IF;

  IF v_body IS NULL OR char_length(v_body) NOT BETWEEN 1 AND 1000 THEN
    RAISE EXCEPTION USING ERRCODE = 'PT400', MESSAGE = 'INVALID_INPUT';
  END IF;

  SELECT p.status
    INTO v_post_status
  FROM public.discussion_posts p
  WHERE p.id = p_post_id
  FOR UPDATE;

  IF NOT FOUND OR v_post_status IS DISTINCT FROM 'visible' THEN
    RAISE EXCEPTION USING ERRCODE = 'PT404', MESSAGE = 'NOT_AVAILABLE';
  END IF;

  INSERT INTO public.discussion_comments (post_id, author_id, body, status)
  VALUES (p_post_id, v_uid, v_body, 'visible')
  RETURNING jsonb_build_object(
    'id', id,
    'post_id', post_id,
    'author_id', author_id,
    'body', body,
    'status', status,
    'created_at', to_char(created_at AT TIME ZONE 'UTC',
                          'YYYY-MM-DD"T"HH24:MI:SS.US"Z"')
  ) INTO v_result;

  RETURN v_result;
END;
$$;

REVOKE ALL ON FUNCTION public.create_comment(uuid, text)
  FROM PUBLIC, anon, authenticated;
GRANT EXECUTE ON FUNCTION public.create_comment(uuid, text)
  TO authenticated;

CREATE FUNCTION public.delete_comment(p_comment_id uuid)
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
  v_author_id uuid;
  v_comment_status text;
  v_locked_post_id uuid;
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

  IF p_comment_id IS NULL THEN
    RAISE EXCEPTION USING ERRCODE = 'PT400', MESSAGE = 'INVALID_INPUT';
  END IF;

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

  SELECT c.author_id, c.status, c.post_id
    INTO v_author_id, v_comment_status, v_locked_post_id
  FROM public.discussion_comments c
  WHERE c.id = p_comment_id
  FOR UPDATE;

  IF NOT FOUND OR v_comment_status IS DISTINCT FROM 'visible'
     OR v_locked_post_id IS DISTINCT FROM v_post_id THEN
    RAISE EXCEPTION USING ERRCODE = 'PT404', MESSAGE = 'NOT_AVAILABLE';
  END IF;

  IF v_author_id <> v_uid THEN
    RAISE EXCEPTION USING ERRCODE = 'PT403', MESSAGE = 'FORBIDDEN';
  END IF;

  UPDATE public.discussion_comments
     SET status = 'deleted'
   WHERE id = p_comment_id;

  RETURN jsonb_build_object('ok', true);
END;
$$;

REVOKE ALL ON FUNCTION public.delete_comment(uuid)
  FROM PUBLIC, anon, authenticated;
GRANT EXECUTE ON FUNCTION public.delete_comment(uuid)
  TO authenticated;

COMMIT;

-- Manual verification after deployment:
-- * active account can create a nonblank comment on a visible post.
-- * spaces, Enter-only, and Tab-only bodies return INVALID_INPUT.
-- * only the comment owner can soft-delete; another account gets FORBIDDEN.
-- * deleted comments and comments under unavailable posts return NOT_AVAILABLE.
