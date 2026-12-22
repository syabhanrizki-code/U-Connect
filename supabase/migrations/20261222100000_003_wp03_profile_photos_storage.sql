-- 003 WP-03 (ACC-07): private bucket profile-photos + policy Storage (DOC-04 §13)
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
COMMIT;
