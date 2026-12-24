-- =====================================================================
-- U-Connect | Migration 005a — WP-10 Forum Comments Read RLS
-- Owner  : Saka (BE2)        Reviewer: Zaki (BE1) + Kevin (FE2) + Saban (PM)
-- Sumber : DATABASE_API_SPEC (DOC-04) §05, §09–10, §18, §23
-- Isi    :
--   GRANT SELECT + RLS policy comment_read pada public.discussion_comments.
-- Catatan:
--   * Bergantung pada Migration 001 (tabel, ENABLE RLS, REVOKE ALL baseline),
--     Migration 002 (helper private.is_active()), dan Migration 004a (policy
--     post_read pada public.discussion_posts).
--   * Komentar hanya boleh dibaca akun active bila status komentar = 'visible'
--     DAN parent post di public.discussion_posts juga berstatus 'visible'.
--   * Tidak ada direct INSERT/UPDATE/DELETE dari client (mutasi lewat RPC WP-12).
--   * Tidak ada data nyata, credential, atau dynamic SQL di file ini.
-- =====================================================================

BEGIN;

-- Baseline REVOKE ALL dan ENABLE ROW LEVEL SECURITY sudah ada di Migration 001.
GRANT SELECT ON public.discussion_comments TO authenticated;

CREATE POLICY comment_read ON public.discussion_comments
  FOR SELECT TO authenticated
  USING (
    (SELECT private.is_active())
    AND status = 'visible'
    AND EXISTS (
      SELECT 1
      FROM public.discussion_posts p
      WHERE p.id = public.discussion_comments.post_id
        AND p.status = 'visible'
    )
  );

COMMIT;

-- =====================================================================
-- VERIFIKASI MANUAL (setelah apply oleh Zaki di dev; bukan bagian migration)
-- =====================================================================
-- 1) Postman WP-10 Comments (TOKEN_A, parent post visible):
--    GET {{BASE_URL}}/rest/v1/discussion_comments?post_id=eq.{{POST_ID}}&order=created_at.asc,id.asc&limit=20&offset=0
--    Harapan: HTTP 200 JSON array (komentar visible saja, urut terlama ke terbaru).
-- 2) Uji negatif parent hidden/deleted:
--    GET {{BASE_URL}}/rest/v1/discussion_comments?post_id=eq.<HIDDEN_OR_DELETED_POST_ID>
--    Harapan: HTTP 200 [] (komentar tidak bocor).
-- 3) Uji negatif TOKEN_PENDING / TOKEN_RESTRICTED -> [] atau ditolak; tanpa token -> 401.
