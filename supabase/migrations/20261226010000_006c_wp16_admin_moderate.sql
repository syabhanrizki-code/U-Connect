-- 006a WP-16 (ADM-03): operator menyembunyikan activity/post/comment (SQL Editor saja).
-- Lock order: parent -> child.
BEGIN;

CREATE FUNCTION private.admin_moderate(
  p_target_type text, p_target_id uuid, p_operator_ref text, p_reason text)
RETURNS jsonb
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = ''
AS $$
DECLARE
  v_status  text;
  v_post_id uuid;
  v_reason  text := regexp_replace(p_reason, '^\s+|\s+$', '', 'g');
BEGIN
  IF NOT EXISTS (SELECT 1 FROM private.admin_operators o
                 WHERE o.operator_ref = btrim(p_operator_ref) AND o.is_active) THEN
    RAISE EXCEPTION USING ERRCODE = 'PT403', MESSAGE = 'OPERATOR_NOT_REGISTERED';
  END IF;

  IF p_target_id IS NULL OR p_target_type IS NULL
     OR p_target_type NOT IN ('activity', 'post', 'comment')
     OR v_reason IS NULL
     OR char_length(v_reason) NOT BETWEEN 1 AND 900 THEN
    RAISE EXCEPTION USING ERRCODE = 'PT400', MESSAGE = 'INVALID_INPUT';
  END IF;

  IF p_target_type = 'activity' THEN
    PERFORM 1 FROM public.activities WHERE id = p_target_id FOR UPDATE;
    IF NOT FOUND THEN
      RAISE EXCEPTION USING ERRCODE = 'PT404', MESSAGE = 'NOT_AVAILABLE';
    END IF;
    UPDATE public.activities SET is_hidden = true, updated_at = now()
     WHERE id = p_target_id;

  ELSIF p_target_type = 'post' THEN
    SELECT status INTO v_status FROM public.discussion_posts
     WHERE id = p_target_id FOR UPDATE;
    IF NOT FOUND THEN
      RAISE EXCEPTION USING ERRCODE = 'PT404', MESSAGE = 'NOT_AVAILABLE';
    END IF;
    IF v_status = 'deleted' THEN
      RAISE EXCEPTION USING ERRCODE = 'PT409', MESSAGE = 'INVALID_STATUS_TRANSITION';
    END IF;
    UPDATE public.discussion_posts SET status = 'hidden', updated_at = now()
     WHERE id = p_target_id;

  ELSE
    SELECT post_id INTO v_post_id FROM public.discussion_comments
     WHERE id = p_target_id;
    IF NOT FOUND THEN
      RAISE EXCEPTION USING ERRCODE = 'PT404', MESSAGE = 'NOT_AVAILABLE';
    END IF;
    PERFORM 1 FROM public.discussion_posts WHERE id = v_post_id FOR UPDATE;
    SELECT status INTO v_status FROM public.discussion_comments
     WHERE id = p_target_id FOR UPDATE;
    -- baris bisa hilang selagi menunggu lock
    IF NOT FOUND THEN
      RAISE EXCEPTION USING ERRCODE = 'PT404', MESSAGE = 'NOT_AVAILABLE';
    END IF;
    IF v_status = 'deleted' THEN
      RAISE EXCEPTION USING ERRCODE = 'PT409', MESSAGE = 'INVALID_STATUS_TRANSITION';
    END IF;
    UPDATE public.discussion_comments SET status = 'hidden'
     WHERE id = p_target_id;
  END IF;

  INSERT INTO private.admin_audit
         (operator_ref, action, target_type, target_id, decision)
  VALUES (btrim(p_operator_ref), 'moderate', p_target_type, p_target_id,
          'hidden: ' || v_reason);

  RETURN jsonb_build_object('target_type', p_target_type,
                            'target_id', p_target_id, 'hidden', true);
END;
$$;

REVOKE ALL ON FUNCTION private.admin_moderate(text, uuid, text, text)
  FROM PUBLIC, anon, authenticated;

COMMIT;
