-- =====================================================================
-- U-Connect | Migration 002 — Account helpers, get_me, admin_verify
-- Owner  : Zaki (BE1)        Reviewer: Saka (BE2) + Saban (PM)
-- Sumber : DATABASE_API_SPEC (DOC-04) §09–12, §14, §19
-- Isi    : private.is_confirmed / is_pending_or_active / is_active,
--          public.get_me() (RPC), private.admin_operators (daftar operator),
--          private.admin_verify() + private.admin_restrict() (fungsi operator,
--          BUKAN REST; restrict dibutuhkan untuk akun uji 'restricted' PoC).
-- Belum  : save_profile (WP-02), admin_authorize/moderate/review_report (WP-16),
--          policy SELECT per tabel (migration 004+).
-- Catatan:
--   * Semua fungsi SECURITY DEFINER memakai SET search_path = '' dan
--     nama objek fully qualified.
--   * Status akun SELALU dibaca dari DB pada request saat ini, bukan JWT.
--   * Fungsi admin tidak diberi EXECUTE ke client; operator memakai
--     SQL Editor (role postgres).
-- =====================================================================

BEGIN;

-- ---------------------------------------------------------------------
-- 1. Helper RLS / gate (dipakai policy dan RPC)
-- ---------------------------------------------------------------------
CREATE FUNCTION private.is_confirmed()
RETURNS boolean
LANGUAGE sql
STABLE
SECURITY DEFINER
SET search_path = ''
AS $$
  SELECT EXISTS (
    SELECT 1
    FROM auth.users u
    WHERE u.id = (SELECT auth.uid())
      AND u.email_confirmed_at IS NOT NULL
  );
$$;

CREATE FUNCTION private.is_pending_or_active()
RETURNS boolean
LANGUAGE sql
STABLE
SECURITY DEFINER
SET search_path = ''
AS $$
  SELECT EXISTS (
    SELECT 1
    FROM auth.users u
    JOIN private.account_private a ON a.user_id = u.id
    WHERE u.id = (SELECT auth.uid())
      AND u.email_confirmed_at IS NOT NULL
      AND a.status IN ('pending','active')
  );
$$;

CREATE FUNCTION private.is_active()
RETURNS boolean
LANGUAGE sql
STABLE
SECURITY DEFINER
SET search_path = ''
AS $$
  SELECT EXISTS (
    SELECT 1
    FROM auth.users u
    JOIN private.account_private a ON a.user_id = u.id
    WHERE u.id = (SELECT auth.uid())
      AND u.email_confirmed_at IS NOT NULL
      AND a.status = 'active'
  );
$$;

REVOKE ALL ON FUNCTION private.is_confirmed()         FROM PUBLIC, anon, authenticated;
REVOKE ALL ON FUNCTION private.is_pending_or_active() FROM PUBLIC, anon, authenticated;
REVOKE ALL ON FUNCTION private.is_active()            FROM PUBLIC, anon, authenticated;

-- Policy RLS dievaluasi dengan hak role pemanggil -> authenticated butuh
-- USAGE schema private + EXECUTE helper. Tabel private tetap tertutup.
GRANT USAGE ON SCHEMA private TO authenticated;
GRANT EXECUTE ON FUNCTION private.is_confirmed()         TO authenticated;
GRANT EXECUTE ON FUNCTION private.is_pending_or_active() TO authenticated;
GRANT EXECUTE ON FUNCTION private.is_active()            TO authenticated;

-- ---------------------------------------------------------------------
-- 2. RPC get_me() — gate status akun untuk aplikasi (DOC-04 §12)
--    pending/active : id,email,email_confirmed,status,role,server_now,npm,profile
--    rejected/restricted : role, npm, profile = null (status-only)
-- ---------------------------------------------------------------------
CREATE FUNCTION public.get_me()
RETURNS jsonb
LANGUAGE plpgsql
STABLE
SECURITY DEFINER
SET search_path = ''
AS $$
DECLARE
  v_uid     uuid := (SELECT auth.uid());
  v_email   text;
  v_confirm boolean;
  v_status  text;
  v_role    text;
  v_npm     text;
  v_prof    jsonb;
  v_full    boolean;
BEGIN
  IF v_uid IS NULL THEN
    RAISE EXCEPTION USING ERRCODE = 'PT401', MESSAGE = 'SESSION_REQUIRED';
  END IF;

  SELECT u.email, (u.email_confirmed_at IS NOT NULL),
         a.status, a.role, a.npm
    INTO v_email, v_confirm, v_status, v_role, v_npm
  FROM auth.users u
  JOIN private.account_private a ON a.user_id = u.id
  WHERE u.id = v_uid;

  IF NOT FOUND THEN
    RAISE EXCEPTION USING ERRCODE = 'PT404', MESSAGE = 'NOT_AVAILABLE';
  END IF;

  v_full := v_status IN ('pending','active');

  IF v_full THEN
    SELECT jsonb_build_object(
             'id', p.id, 'name', p.name, 'faculty', p.faculty,
             'program', p.program, 'cohort', p.cohort,
             'photo_path', p.photo_path)
      INTO v_prof
    FROM public.profiles p
    WHERE p.id = v_uid;
  END IF;

  RETURN jsonb_build_object(
    'id',              v_uid,
    'email',           v_email,
    'email_confirmed', v_confirm,
    'status',          v_status,
    'role',            CASE WHEN v_full THEN v_role END,
    'server_now',      to_char(now() AT TIME ZONE 'UTC',
                               'YYYY-MM-DD"T"HH24:MI:SS.US"Z"'),
    'npm',             CASE WHEN v_full THEN v_npm END,
    'profile',         CASE WHEN v_full THEN v_prof END
  );
END;
$$;

REVOKE ALL ON FUNCTION public.get_me() FROM PUBLIC, anon, authenticated;
GRANT EXECUTE ON FUNCTION public.get_me() TO authenticated;

-- ---------------------------------------------------------------------
-- 3. Daftar operator terdaftar (dikelola PM, non-client)
--    KEPUTUSAN DESAIN BARU (tidak ada di data dictionary DOC-04):
--    DOC-04 §14 minta operator_ref dicocokkan ke "daftar operator di
--    konfigurasi privat" -> diwujudkan sebagai tabel private kecil.
--    Mohon direview Saka + Saban. Isi diisi PM lewat SQL Editor, mis:
--      INSERT INTO private.admin_operators (operator_ref) VALUES ('<ref>');
--    (tidak ada seed nyata di migration)
-- ---------------------------------------------------------------------
CREATE TABLE private.admin_operators (
  operator_ref  text PRIMARY KEY,
  is_active     boolean NOT NULL DEFAULT true,
  created_at    timestamptz NOT NULL DEFAULT now(),
  CONSTRAINT admin_operator_ref_ck
    CHECK (char_length(btrim(operator_ref)) BETWEEN 1 AND 100)
);
ALTER TABLE private.admin_operators ENABLE ROW LEVEL SECURITY;
REVOKE ALL ON private.admin_operators FROM PUBLIC, anon, authenticated;

-- ---------------------------------------------------------------------
-- 4. admin_verify — ADM-01 (fungsi operator privat, TIDAK lewat REST)
--    pending -> active | rejected. Audit ditulis dalam transaksi yang sama.
--    Pemakaian (SQL Editor):
--      SELECT private.admin_verify('<user_uuid>', 'active', '<operator_ref>',
--                                  'bukti mahasiswa valid');
-- ---------------------------------------------------------------------
CREATE FUNCTION private.admin_verify(
  p_user_id      uuid,
  p_decision     text,
  p_operator_ref text,
  p_reason       text
)
RETURNS jsonb
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = ''
AS $$
DECLARE
  v_status   text;
  v_npm      text;
  v_confirm  boolean;
  v_complete boolean;
BEGIN
  -- operator harus terdaftar dan aktif
  IF NOT EXISTS (
    SELECT 1 FROM private.admin_operators o
    WHERE o.operator_ref = btrim(p_operator_ref) AND o.is_active
  ) THEN
    RAISE EXCEPTION USING ERRCODE = 'PT403', MESSAGE = 'OPERATOR_NOT_REGISTERED';
  END IF;

  IF p_user_id IS NULL OR p_decision IS NULL
     OR p_decision NOT IN ('active','rejected')
     OR p_reason IS NULL
     OR char_length(btrim(p_reason)) NOT BETWEEN 1 AND 900 THEN
    RAISE EXCEPTION USING ERRCODE = 'PT400', MESSAGE = 'INVALID_INPUT';
  END IF;

  -- lock baris akun, lalu baca ulang status setelah lock
  SELECT a.status, a.npm
    INTO v_status, v_npm
  FROM private.account_private a
  WHERE a.user_id = p_user_id
  FOR UPDATE;

  IF NOT FOUND THEN
    RAISE EXCEPTION USING ERRCODE = 'PT404', MESSAGE = 'NOT_AVAILABLE';
  END IF;

  IF v_status <> 'pending' THEN
    RAISE EXCEPTION USING ERRCODE = 'PT409', MESSAGE = 'INVALID_STATUS_TRANSITION';
  END IF;

  IF p_decision = 'active' THEN
    SELECT (u.email_confirmed_at IS NOT NULL) INTO v_confirm
    FROM auth.users u WHERE u.id = p_user_id;

    SELECT (p.name IS NOT NULL AND p.faculty IS NOT NULL
            AND p.program IS NOT NULL AND p.cohort IS NOT NULL)
      INTO v_complete
    FROM public.profiles p WHERE p.id = p_user_id;

    IF COALESCE(v_confirm, false) IS NOT TRUE THEN
      RAISE EXCEPTION USING ERRCODE = 'PT409', MESSAGE = 'EMAIL_NOT_CONFIRMED';
    END IF;
    IF COALESCE(v_complete, false) IS NOT TRUE OR v_npm IS NULL THEN
      RAISE EXCEPTION USING ERRCODE = 'PT409', MESSAGE = 'PROFILE_INCOMPLETE';
    END IF;
  END IF;

  UPDATE private.account_private
     SET status = p_decision, updated_at = now()
   WHERE user_id = p_user_id;

  INSERT INTO private.admin_audit
         (operator_ref, action, target_type, target_id, decision)
  VALUES (btrim(p_operator_ref), 'verify', 'account', p_user_id,
          p_decision || ': ' || btrim(p_reason));

  RETURN jsonb_build_object('user_id', p_user_id, 'status', p_decision);
END;
$$;

-- Tidak ada GRANT EXECUTE: hanya owner (postgres / SQL Editor) yang bisa.
REVOKE ALL ON FUNCTION private.admin_verify(uuid, text, text, text)
  FROM PUBLIC, anon, authenticated;

-- ---------------------------------------------------------------------
-- 5. admin_restrict — ADM-05 (fungsi operator privat, TIDAK lewat REST)
--    active -> restricted. Karena status dibaca dari DB tiap request,
--    sesi/token lama akun ini langsung ditolak setelah commit.
--    Pemakaian (SQL Editor):
--      SELECT private.admin_restrict('<user_uuid>', '<operator_ref>', 'alasan');
-- ---------------------------------------------------------------------
CREATE FUNCTION private.admin_restrict(
  p_user_id      uuid,
  p_operator_ref text,
  p_reason       text
)
RETURNS jsonb
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = ''
AS $$
DECLARE
  v_status text;
BEGIN
  IF NOT EXISTS (
    SELECT 1 FROM private.admin_operators o
    WHERE o.operator_ref = btrim(p_operator_ref) AND o.is_active
  ) THEN
    RAISE EXCEPTION USING ERRCODE = 'PT403', MESSAGE = 'OPERATOR_NOT_REGISTERED';
  END IF;

  IF p_user_id IS NULL OR p_reason IS NULL
     OR char_length(btrim(p_reason)) NOT BETWEEN 1 AND 900 THEN
    RAISE EXCEPTION USING ERRCODE = 'PT400', MESSAGE = 'INVALID_INPUT';
  END IF;

  SELECT a.status INTO v_status
  FROM private.account_private a
  WHERE a.user_id = p_user_id
  FOR UPDATE;

  IF NOT FOUND THEN
    RAISE EXCEPTION USING ERRCODE = 'PT404', MESSAGE = 'NOT_AVAILABLE';
  END IF;

  IF v_status <> 'active' THEN
    RAISE EXCEPTION USING ERRCODE = 'PT409', MESSAGE = 'INVALID_STATUS_TRANSITION';
  END IF;

  UPDATE private.account_private
     SET status = 'restricted', updated_at = now()
   WHERE user_id = p_user_id;

  INSERT INTO private.admin_audit
         (operator_ref, action, target_type, target_id, decision)
  VALUES (btrim(p_operator_ref), 'restrict', 'account', p_user_id,
          'restricted: ' || btrim(p_reason));

  RETURN jsonb_build_object('user_id', p_user_id, 'status', 'restricted');
END;
$$;

REVOKE ALL ON FUNCTION private.admin_restrict(uuid, text, text)
  FROM PUBLIC, anon, authenticated;

COMMIT;

-- =====================================================================
-- VERIFIKASI (jalankan manual setelah apply; bukan bagian migration)
-- =====================================================================
-- 1) Fungsi di schema public yang bisa dipanggil client (harus hanya get_me):
--    SELECT routine_name FROM information_schema.routines
--    WHERE routine_schema = 'public' AND routine_name NOT LIKE 'pg\_%';
-- 2) admin_verify tidak ada di REST: POST /rest/v1/rpc/admin_verify -> 404.
-- 3) Postman: POST {{BASE_URL}}/rest/v1/rpc/get_me  body {}  (JWT akun A/B/pending/restricted)
