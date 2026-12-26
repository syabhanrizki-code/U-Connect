-- 002e (WP-02): save_profile otomatis mengaktifkan akun pending yang sudah
-- terverifikasi email dan melengkapi profil + NPM unik dalam satu transaksi.
-- Signature tidak berubah, sehingga REVOKE/GRANT lama tetap berlaku.
BEGIN;

CREATE OR REPLACE FUNCTION public.save_profile(
  p_name text,
  p_faculty text,
  p_program text,
  p_cohort integer,
  p_npm text DEFAULT NULL::text
)
RETURNS jsonb
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = ''
AS $function$
DECLARE
  v_uid           uuid := (SELECT auth.uid());
  v_status        text;
  v_confirmed     boolean;
  v_existing_npm  text;
  v_effective_npm text;
  v_name          text := regexp_replace(p_name, '^\s+|\s+$', '', 'g');
  v_faculty       text := regexp_replace(p_faculty, '^\s+|\s+$', '', 'g');
  v_program       text := regexp_replace(p_program, '^\s+|\s+$', '', 'g');
  v_npm           text := nullif(regexp_replace(p_npm, '^\s+|\s+$', '', 'g'), '');
  v_result        jsonb;
BEGIN
  IF v_uid IS NULL THEN
    RAISE EXCEPTION USING ERRCODE = 'PT401', MESSAGE = 'SESSION_REQUIRED';
  END IF;

  -- Lock baris akun aktor; status dibaca dari DB (bukan JWT)
  SELECT a.status, (u.email_confirmed_at IS NOT NULL), a.npm
    INTO v_status, v_confirmed, v_existing_npm
  FROM private.account_private a
  JOIN auth.users u ON u.id = a.user_id
  WHERE a.user_id = v_uid
  FOR UPDATE OF a;

  IF NOT FOUND THEN
    RAISE EXCEPTION USING ERRCODE = 'PT404', MESSAGE = 'NOT_AVAILABLE';
  END IF;

  IF v_confirmed IS NOT TRUE OR v_status NOT IN ('pending', 'active') THEN
    RAISE EXCEPTION USING ERRCODE = 'PT403', MESSAGE = 'ACCOUNT_NOT_ACTIVE';
  END IF;

  -- Validasi field profil
  IF v_name    IS NULL OR char_length(v_name)    NOT BETWEEN 1 AND 100
     OR v_faculty IS NULL OR char_length(v_faculty) NOT BETWEEN 1 AND 100
     OR v_program IS NULL OR char_length(v_program) NOT BETWEEN 1 AND 100
     OR p_cohort  IS NULL OR p_cohort NOT BETWEEN 2000 AND 2100 THEN
    RAISE EXCEPTION USING ERRCODE = 'PT400', MESSAGE = 'INVALID_INPUT';
  END IF;

  v_effective_npm := v_existing_npm;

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
      v_effective_npm := v_npm;
    EXCEPTION WHEN unique_violation THEN
      RAISE EXCEPTION USING ERRCODE = 'PT409', MESSAGE = 'NPM_EXISTS';
    END;
  END IF;

  UPDATE public.profiles
     SET name = v_name, faculty = v_faculty, program = v_program,
         cohort = p_cohort::smallint, updated_at = now()
   WHERE id = v_uid
  RETURNING jsonb_build_object(
           'id', id, 'name', name, 'faculty', faculty,
           'program', program, 'cohort', cohort,
           'photo_path', photo_path)
    INTO v_result;

  IF NOT FOUND THEN
    RAISE EXCEPTION USING ERRCODE = 'PT404', MESSAGE = 'NOT_AVAILABLE';
  END IF;

  -- Aktivasi otomatis untuk akun pending yang email-nya confirmed + profil & NPM lengkap
  IF v_status = 'pending' AND v_effective_npm IS NOT NULL THEN
    UPDATE private.account_private
       SET status = 'active', updated_at = now()
     WHERE user_id = v_uid;
  END IF;

  RETURN v_result;
END;
$function$;

COMMIT;
