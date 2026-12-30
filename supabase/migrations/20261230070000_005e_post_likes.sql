-- =====================================================================
-- U-Connect | Migration 005e — Discussion Post Likes (Threads-style)
-- Isi:
--   1) Tabel public.discussion_post_likes (post_id, user_id, created_at)
--   2) RLS SELECT untuk akun aktif (post visible)
--   3) RPC public.toggle_post_like(p_post_id uuid) -> jsonb { liked, like_count }
-- =====================================================================

BEGIN;

CREATE TABLE IF NOT EXISTS public.discussion_post_likes (
  post_id    uuid NOT NULL REFERENCES public.discussion_posts(id) ON DELETE CASCADE,
  user_id    uuid NOT NULL REFERENCES public.profiles(id) ON DELETE CASCADE,
  created_at timestamptz NOT NULL DEFAULT now(),
  PRIMARY KEY (post_id, user_id)
);

CREATE INDEX IF NOT EXISTS discussion_post_likes_post_idx
  ON public.discussion_post_likes (post_id);

CREATE INDEX IF NOT EXISTS discussion_post_likes_user_idx
  ON public.discussion_post_likes (user_id);

REVOKE ALL ON TABLE public.discussion_post_likes FROM PUBLIC, anon, authenticated;
GRANT SELECT ON TABLE public.discussion_post_likes TO authenticated;

ALTER TABLE public.discussion_post_likes ENABLE ROW LEVEL SECURITY;

DROP POLICY IF EXISTS post_likes_read ON public.discussion_post_likes;
CREATE POLICY post_likes_read ON public.discussion_post_likes
  FOR SELECT TO authenticated
  USING (
    (SELECT private.is_active())
    AND EXISTS (
      SELECT 1
      FROM public.discussion_posts p
      WHERE p.id = discussion_post_likes.post_id
        AND p.status = 'visible'
    )
  );

CREATE OR REPLACE FUNCTION public.toggle_post_like(p_post_id uuid)
RETURNS jsonb
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = ''
AS $$
DECLARE
  v_uid        uuid := (SELECT auth.uid());
  v_status     text;
  v_confirmed  boolean;
  v_post_ok    boolean;
  v_liked      boolean;
  v_like_count integer;
BEGIN
  IF v_uid IS NULL THEN
    RAISE EXCEPTION USING ERRCODE = 'PT401', MESSAGE = 'SESSION_REQUIRED';
  END IF;

  IF p_post_id IS NULL THEN
    RAISE EXCEPTION USING ERRCODE = 'PT400', MESSAGE = 'INVALID_INPUT';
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

  SELECT (p.status = 'visible')
    INTO v_post_ok
  FROM public.discussion_posts p
  WHERE p.id = p_post_id
  FOR SHARE;

  IF NOT FOUND OR v_post_ok IS NOT TRUE THEN
    RAISE EXCEPTION USING ERRCODE = 'PT404', MESSAGE = 'NOT_AVAILABLE';
  END IF;

  IF EXISTS (
    SELECT 1
    FROM public.discussion_post_likes l
    WHERE l.post_id = p_post_id AND l.user_id = v_uid
  ) THEN
    DELETE FROM public.discussion_post_likes
    WHERE post_id = p_post_id AND user_id = v_uid;
    v_liked := false;
  ELSE
    INSERT INTO public.discussion_post_likes (post_id, user_id)
    VALUES (p_post_id, v_uid)
    ON CONFLICT (post_id, user_id) DO NOTHING;
    v_liked := true;
  END IF;

  SELECT count(*)::integer
    INTO v_like_count
  FROM public.discussion_post_likes l
  WHERE l.post_id = p_post_id;

  RETURN jsonb_build_object(
    'post_id', p_post_id,
    'liked', v_liked,
    'like_count', v_like_count
  );
END;
$$;

REVOKE ALL ON FUNCTION public.toggle_post_like(uuid) FROM PUBLIC, anon, authenticated;
GRANT EXECUTE ON FUNCTION public.toggle_post_like(uuid) TO authenticated;

COMMIT;
