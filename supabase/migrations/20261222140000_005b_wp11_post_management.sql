BEGIN;

CREATE FUNCTION public.create_post(
  p_title text,
  p_body text,
  p_category text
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
  v_title     text := regexp_replace(p_title, '^\s+|\s+$', '', 'g');
  v_body      text := regexp_replace(p_body, '^\s+|\s+$', '', 'g');
  v_category  text := btrim(p_category);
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

  IF v_title IS NULL OR char_length(v_title) NOT BETWEEN 1 AND 120
     OR v_body IS NULL OR char_length(v_body) NOT BETWEEN 1 AND 4000
     OR v_category IS NULL
     OR v_category NOT IN ('general', 'academic', 'campus_information', 'qa', 'lost_found') THEN
    RAISE EXCEPTION USING ERRCODE = 'PT400', MESSAGE = 'INVALID_INPUT';
  END IF;

  INSERT INTO public.discussion_posts (author_id, title, body, category, status)
  VALUES (v_uid, v_title, v_body, v_category, 'visible')
  RETURNING jsonb_build_object(
    'id', id,
    'author_id', author_id,
    'title', title,
    'body', body,
    'category', category,
    'status', status,
    'created_at', to_char(created_at AT TIME ZONE 'UTC',
                          'YYYY-MM-DD"T"HH24:MI:SS.US"Z"'),
    'updated_at', to_char(updated_at AT TIME ZONE 'UTC',
                          'YYYY-MM-DD"T"HH24:MI:SS.US"Z"')
  ) INTO v_result;

  RETURN v_result;
END;
$$;

REVOKE ALL ON FUNCTION public.create_post(text, text, text)
  FROM PUBLIC, anon, authenticated;
GRANT EXECUTE ON FUNCTION public.create_post(text, text, text)
  TO authenticated;

CREATE FUNCTION public.edit_post(
  p_post_id uuid,
  p_title text,
  p_body text,
  p_category text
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
  v_author_id uuid;
  v_post_status text;
  v_title     text := regexp_replace(p_title, '^\s+|\s+$', '', 'g');
  v_body      text := regexp_replace(p_body, '^\s+|\s+$', '', 'g');
  v_category  text := btrim(p_category);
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

  SELECT p.author_id, p.status
    INTO v_author_id, v_post_status
  FROM public.discussion_posts p
  WHERE p.id = p_post_id
  FOR UPDATE;

  IF NOT FOUND OR v_post_status IS DISTINCT FROM 'visible' THEN
    RAISE EXCEPTION USING ERRCODE = 'PT404', MESSAGE = 'NOT_AVAILABLE';
  END IF;

  IF v_author_id <> v_uid THEN
    RAISE EXCEPTION USING ERRCODE = 'PT403', MESSAGE = 'FORBIDDEN';
  END IF;

  IF v_title IS NULL OR char_length(v_title) NOT BETWEEN 1 AND 120
     OR v_body IS NULL OR char_length(v_body) NOT BETWEEN 1 AND 4000
     OR v_category IS NULL
     OR v_category NOT IN ('general', 'academic', 'campus_information', 'qa', 'lost_found') THEN
    RAISE EXCEPTION USING ERRCODE = 'PT400', MESSAGE = 'INVALID_INPUT';
  END IF;

  UPDATE public.discussion_posts p
     SET title = v_title,
         body = v_body,
         category = v_category,
         updated_at = clock_timestamp()
   WHERE p.id = p_post_id
  RETURNING jsonb_build_object(
    'id', p.id,
    'author_id', p.author_id,
    'title', p.title,
    'body', p.body,
    'category', p.category,
    'status', p.status,
    'created_at', to_char(p.created_at AT TIME ZONE 'UTC',
                          'YYYY-MM-DD"T"HH24:MI:SS.US"Z"'),
    'updated_at', to_char(p.updated_at AT TIME ZONE 'UTC',
                          'YYYY-MM-DD"T"HH24:MI:SS.US"Z"')
  ) INTO v_result;

  RETURN v_result;
END;
$$;

REVOKE ALL ON FUNCTION public.edit_post(uuid, text, text, text)
  FROM PUBLIC, anon, authenticated;
GRANT EXECUTE ON FUNCTION public.edit_post(uuid, text, text, text)
  TO authenticated;

CREATE FUNCTION public.delete_post(p_post_id uuid)
RETURNS jsonb
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = ''
AS $$
DECLARE
  v_uid       uuid := (SELECT auth.uid());
  v_status    text;
  v_confirmed boolean;
  v_author_id uuid;
  v_post_status text;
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

  SELECT p.author_id, p.status
    INTO v_author_id, v_post_status
  FROM public.discussion_posts p
  WHERE p.id = p_post_id
  FOR UPDATE;

  IF NOT FOUND OR v_post_status IS DISTINCT FROM 'visible' THEN
    RAISE EXCEPTION USING ERRCODE = 'PT404', MESSAGE = 'NOT_AVAILABLE';
  END IF;

  IF v_author_id <> v_uid THEN
    RAISE EXCEPTION USING ERRCODE = 'PT403', MESSAGE = 'FORBIDDEN';
  END IF;

  UPDATE public.discussion_posts
     SET status = 'deleted', updated_at = clock_timestamp()
   WHERE id = p_post_id;

  RETURN jsonb_build_object('ok', true);
END;
$$;

REVOKE ALL ON FUNCTION public.delete_post(uuid)
  FROM PUBLIC, anon, authenticated;
GRANT EXECUTE ON FUNCTION public.delete_post(uuid)
  TO authenticated;

COMMIT;
