-- =====================================================================
-- U-Connect | Migration 002b — WP-02 Profile (ACC-05, ACC-06)
-- Owner  : Zaki (BE1)        Reviewer: Saka (BE2) + Hifdzi (FE1) + Saban (PM)
-- Sumber : DATABASE_API_SPEC (DOC-04) §03, §09–10, §12, §16, §19
-- Isi    :
--   1) RPC public.save_profile(p_name,p_faculty,p_program,p_cohort,p_npm)
--      -> ProfileDTO (tanpa NPM/email)
--   2) private.is_user_active(uuid) — helper policy (tanpa rekursi)
--   3) RLS SELECT policy profiles_read pada public.profiles
-- Catatan:
--   * Bergantung pada Migration 001 dan 002 (helper private.is_*).
--   * Tidak ada direct INSERT/UPDATE/DELETE pada profiles (grant tetap
--     dicabut dari baseline 001); mutation hanya lewat RPC.
--   * save_profile TIDAK menerima p_role / p_status.
--   * Tidak ada data nyata, credential, atau dynamic SQL di file ini.
-- =====================================================================

BEGIN;

-- ---------------------------------------------------------------------
-- 1. RPC save_profile — ACC-06
--    Aturan:
--      * confirmed + status pending/active; lock baris akun aktor (FOR UPDATE)
--      * name/faculty/program: wajib, trim 1–100; cohort: wajib, 2000–2100
--      * pending : p_npm boleh diisi/diubah (^[0-9]{4,30}$, leading zero
--                  terjaga sebagai text); p_npm null = NPM lama dipertahankan
--      * active  : p_npm WAJIB null (NPM terkunci); non-null -> FORBIDDEN
--      * NPM duplikat -> 409 NPM_EXISTS (pesan generik, tidak membocorkan
--        pemilik NPM)
-- ---------------------------------------------------------------------
CREATE FUNCTION public.save_profile(
  p_name    text,
  p_faculty text,
  p_program text,
  p_cohort  integer,
  p_npm     text DEFAULT NULL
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
  v_name      text := btrim(p_name);
  v_faculty   text := btrim(p_faculty);
  v_program   text := btrim(p_program);
  v_npm       text := nullif(btrim(p_npm), '');
  v_result    jsonb;
BEGIN
  IF v_uid IS NULL THEN
    RAISE EXCEPTION USING ERRCODE = 'PT401', MESSAGE = 'SESSION_REQUIRED';
  END IF;

  -- Lock baris akun aktor; status dibaca dari DB (bukan JWT)
  SELECT a.status, (u.email_confirmed_at IS NOT NULL)
    INTO v_status, v_confirmed
  FROM private.account_private a
  JOIN auth.users u ON u.id = a.user_id
  WHERE a.user_id = v_uid
  FOR UPDATE OF a;

  IF NOT FOUND THEN
    RAISE EXCEPTION USING ERRCODE = 'PT404', MESSAGE = 'NOT_AVAILABLE';
  END IF;

  IF v_confirmed IS NOT TRUE OR v_status NOT IN ('pending','active') THEN
    RAISE EXCEPTION USING ERRCODE = 'PT403', MESSAGE = 'ACCOUNT_NOT_ACTIVE';
  END IF;

  -- Validasi field profil
  IF v_name    IS NULL OR char_length(v_name)    NOT BETWEEN 1 AND 100
     OR v_faculty IS NULL OR char_length(v_faculty) NOT BETWEEN 1 AND 100
     OR v_program IS NULL OR char_length(v_program) NOT BETWEEN 1 AND 100
     OR p_cohort  IS NULL OR p_cohort NOT BETWEEN 2000 AND 2100 THEN
    RAISE EXCEPTION USING ERRCODE = 'PT400', MESSAGE = 'INVALID_INPUT';
  END IF;

  -- Aturan NPM
  IF v_status = 'active' THEN
    IF v_npm IS NOT NULL THEN
      RAISE EXCEPTION USING ERRCODE = 'PT403', MESSAGE = 'FORBIDDEN';
    END IF;
  ELSIF v_npm IS NOT NULL THEN
    IF v_npm !~ '^[0-9]{4,30}$' THEN
      RAISE EXCEPTION USING ERRCODE = 'PT400', MESSAGE = 'INVALID_INPUT';
    END IF;

    BEGIN
      UPDATE private.account_private
         SET npm = v_npm, updated_at = now()
       WHERE user_id = v_uid;
    EXCEPTION WHEN unique_violation THEN
      RAISE EXCEPTION USING ERRCODE = 'PT409', MESSAGE = 'NPM_EXISTS';
    END;
  END IF;

  UPDATE public.profiles
     SET name = v_name, faculty = v_faculty, program = v_program,
         cohort = p_cohort::smallint, updated_at = now()
   WHERE id = v_uid;

  SELECT jsonb_build_object(
           'id', p.id, 'name', p.name, 'faculty', p.faculty,
           'program', p.program, 'cohort', p.cohort,
           'photo_path', p.photo_path)
    INTO v_result
  FROM public.profiles p
  WHERE p.id = v_uid;

  RETURN v_result;
END;
$$;

REVOKE ALL ON FUNCTION public.save_profile(text, text, text, integer, text)
  FROM PUBLIC, anon, authenticated;
GRANT EXECUTE ON FUNCTION public.save_profile(text, text, text, integer, text)
  TO authenticated;

-- ---------------------------------------------------------------------
-- 2. Helper policy: apakah user target berstatus active?
--    Membaca private.account_private (BUKAN profiles) -> tidak ada rekursi.
-- ---------------------------------------------------------------------
CREATE FUNCTION private.is_user_active(p_user_id uuid)
RETURNS boolean
LANGUAGE sql
STABLE
SECURITY DEFINER
SET search_path = ''
AS $$
  SELECT EXISTS (
    SELECT 1
    FROM private.account_private a
    WHERE a.user_id = p_user_id
      AND a.status = 'active'
  );
$$;

REVOKE ALL ON FUNCTION private.is_user_active(uuid) FROM PUBLIC, anon, authenticated;
GRANT EXECUTE ON FUNCTION private.is_user_active(uuid) TO authenticated;

-- ---------------------------------------------------------------------
-- 3. RLS SELECT profiles (DOC-04 §09):
--    own (confirmed pending/active)  ATAU  viewer active + target active.
--    Kolom profiles tidak memuat NPM/email (ada di private / auth).
--    Tidak ada grant INSERT/UPDATE/DELETE.
-- ---------------------------------------------------------------------
GRANT SELECT ON public.profiles TO authenticated;

CREATE POLICY profiles_read ON public.profiles
  FOR SELECT TO authenticated
  USING (
    ((SELECT private.is_pending_or_active()) AND id = (SELECT auth.uid()))
    OR
    ((SELECT private.is_active()) AND private.is_user_active(id))
  );

COMMIT;

-- =====================================================================
-- VERIFIKASI MANUAL (setelah apply oleh Zaki di dev; bukan bagian migration)
-- =====================================================================
-- Postman (TOKEN_A / TOKEN_PENDING, apikey + Authorization: Bearer):
-- 1) TC-ACC-06 pending: POST {{BASE_URL}}/rest/v1/rpc/save_profile
--    {"p_name":"Uji P","p_faculty":"Teknik dan Sains","p_program":"Teknik Informatika",
--     "p_cohort":2026,"p_npm":"012345"}  -> 200 ProfileDTO (tanpa npm/email)
-- 2) NPM duplikat -> 409 NPM_EXISTS ; active kirim p_npm -> 403 FORBIDDEN
-- 3) TC-ACC-05: GET {{BASE_URL}}/rest/v1/profiles?id=eq.<id_B>&select=id,name,faculty,program,cohort,photo_path
--    (token A, B active) -> 1 baris ; target pending/restricted -> []
-- 4) SEC-03: PATCH /rest/v1/profiles?id=eq.<id> {"name":"x"} -> 403 42501
