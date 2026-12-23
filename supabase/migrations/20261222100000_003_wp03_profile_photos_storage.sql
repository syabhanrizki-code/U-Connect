-- 003 WP-03 (ACC-07): private bucket profile-photos, policy Storage, set_profile_photo (DOC-04 §13)
BEGIN;

INSERT INTO storage.buckets (id, name, public, file_size_limit, allowed_mime_types)
VALUES ('profile-photos', 'profile-photos', false, 2097152,
        ARRAY['image/jpeg', 'image/png', 'image/webp'])
ON CONFLICT (id) DO UPDATE
  SET public = EXCLUDED.public,
      file_size_limit = EXCLUDED.file_size_limit,
      allowed_mime_types = EXCLUDED.allowed_mime_types;

-- Upload: hanya akun active (email confirmed), ke folder sendiri, nama <uuid>.<ext>
CREATE POLICY profile_photos_insert_own ON storage.objects
  FOR INSERT TO authenticated
  WITH CHECK (
    bucket_id = 'profile-photos'
    AND (SELECT private.is_active())
    AND split_part(objects.name, '/', 1) = (SELECT auth.uid())::text
    AND objects.name ~ '^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}/[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}\.(jpg|png|webp)$'
  );

-- Baca: objek sendiri, atau foto yang sedang dipakai profil akun active.
-- objects.name wajib dikualifikasi karena profiles juga punya kolom name.
CREATE POLICY profile_photos_select ON storage.objects
  FOR SELECT TO authenticated
  USING (
    bucket_id = 'profile-photos'
    AND (SELECT private.is_active())
    AND (
      split_part(objects.name, '/', 1) = (SELECT auth.uid())::text
      OR EXISTS (
        SELECT 1 FROM public.profiles p
        WHERE p.photo_path = objects.name
          AND p.id::text = split_part(objects.name, '/', 1)
          AND private.is_user_active(p.id)
      )
    )
  );

-- Sengaja tanpa policy UPDATE/DELETE: objek immutable, cleanup oleh operator.
-- ACC-07: pasang foto yang sudah ter-upload ke profil sendiri
CREATE OR REPLACE FUNCTION public.set_profile_photo(p_path text)
RETURNS jsonb
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = ''
AS $$
DECLARE
  v_uid       uuid := (SELECT auth.uid());
  v_status    text;
  v_confirmed boolean;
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

  IF v_confirmed IS NOT TRUE OR v_status IS DISTINCT FROM 'active' THEN
    RAISE EXCEPTION USING ERRCODE = 'PT403', MESSAGE = 'ACCOUNT_NOT_ACTIVE';
  END IF;

  IF p_path IS NULL
     OR p_path !~ '^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}/[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}\.(jpg|png|webp)$' THEN
    RAISE EXCEPTION USING ERRCODE = 'PT400', MESSAGE = 'INVALID_INPUT';
  END IF;

  IF split_part(p_path, '/', 1) <> v_uid::text THEN
    RAISE EXCEPTION USING ERRCODE = 'PT403', MESSAGE = 'FORBIDDEN';
  END IF;

  IF NOT EXISTS (SELECT 1 FROM storage.objects o
                 WHERE o.bucket_id = 'profile-photos' AND o.name = p_path) THEN
    RAISE EXCEPTION USING ERRCODE = 'PT404', MESSAGE = 'NOT_AVAILABLE';
  END IF;

  UPDATE public.profiles p
     SET photo_path = p_path, updated_at = now()
   WHERE p.id = v_uid
  RETURNING jsonb_build_object(
    'id', p.id, 'name', p.name, 'faculty', p.faculty,
    'program', p.program, 'cohort', p.cohort, 'photo_path', p.photo_path)
  INTO v_result;

  IF v_result IS NULL THEN
    RAISE EXCEPTION USING ERRCODE = 'PT404', MESSAGE = 'NOT_AVAILABLE';
  END IF;

  RETURN v_result;
END;
$$;

REVOKE ALL ON FUNCTION public.set_profile_photo(text) FROM PUBLIC, anon, authenticated;
GRANT EXECUTE ON FUNCTION public.set_profile_photo(text) TO authenticated;

COMMIT;
