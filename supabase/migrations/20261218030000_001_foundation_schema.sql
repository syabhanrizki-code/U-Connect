-- =====================================================================
-- U-Connect | Migration 001 — Foundation schema
-- Owner  : Zaki (BE1)        Reviewer: Saka (BE2) + Saban (PM)
-- Sumber : DATABASE_API_SPEC (DOC-04) §01–10, §14 (auth_user_init), §20
-- Isi    : schema private, 9 tabel inti, constraint/FK/index,
--          trigger auth_user_init, baseline RLS + default deny.
-- Catatan:
--   * Belum ada policy SELECT. Policy butuh helper private.is_active()
--     (Migration 002), jadi sampai 002 semua tabel = DENY ALL ke client.
--   * Semua FK aplikasi ON DELETE RESTRICT (termasuk ke auth.users).
--   * Tidak ada data nyata/credential di file ini.
-- =====================================================================

BEGIN;

-- ---------------------------------------------------------------------
-- 0. Schema private (TIDAK boleh masuk Exposed schemas Data API)
-- ---------------------------------------------------------------------
CREATE SCHEMA IF NOT EXISTS private;
REVOKE ALL ON SCHEMA private FROM PUBLIC, anon, authenticated;

-- Default privileges: objek baru di public tidak otomatis bisa diakses client
ALTER DEFAULT PRIVILEGES IN SCHEMA public REVOKE ALL ON TABLES FROM anon, authenticated;
ALTER DEFAULT PRIVILEGES IN SCHEMA public REVOKE ALL ON SEQUENCES FROM anon, authenticated;
ALTER DEFAULT PRIVILEGES IN SCHEMA public REVOKE ALL ON FUNCTIONS FROM anon, authenticated;
ALTER DEFAULT PRIVILEGES REVOKE EXECUTE ON FUNCTIONS FROM PUBLIC;

-- ---------------------------------------------------------------------
-- 1. Akun: public.profiles & private.account_private
-- ---------------------------------------------------------------------
CREATE TABLE public.profiles (
  id          uuid PRIMARY KEY REFERENCES auth.users(id) ON DELETE RESTRICT,
  name        text,
  faculty     text,
  program     text,
  cohort      smallint,
  photo_path  text,
  created_at  timestamptz NOT NULL DEFAULT now(),
  updated_at  timestamptz NOT NULL DEFAULT now(),
  CONSTRAINT profiles_name_ck    CHECK (name    IS NULL OR char_length(btrim(name))    BETWEEN 1 AND 100),
  CONSTRAINT profiles_faculty_ck CHECK (faculty IS NULL OR char_length(btrim(faculty)) BETWEEN 1 AND 100),
  CONSTRAINT profiles_program_ck CHECK (program IS NULL OR char_length(btrim(program)) BETWEEN 1 AND 100),
  CONSTRAINT profiles_cohort_ck  CHECK (cohort  IS NULL OR cohort BETWEEN 2000 AND 2100)
);

CREATE TABLE private.account_private (
  user_id     uuid PRIMARY KEY REFERENCES auth.users(id) ON DELETE RESTRICT,
  npm         text,
  role        text NOT NULL DEFAULT 'student',
  status      text NOT NULL DEFAULT 'pending',
  updated_at  timestamptz NOT NULL DEFAULT now(),
  CONSTRAINT account_npm_uq     UNIQUE (npm),
  CONSTRAINT account_npm_ck     CHECK (npm IS NULL OR npm ~ '^[0-9]{4,30}$'),
  CONSTRAINT account_role_ck    CHECK (role   IN ('student','organizer')),
  CONSTRAINT account_status_ck  CHECK (status IN ('pending','active','rejected','restricted'))
);

-- ---------------------------------------------------------------------
-- 2. Kegiatan: activities & activity_participants
-- ---------------------------------------------------------------------
CREATE TABLE public.activities (
  id           uuid PRIMARY KEY DEFAULT gen_random_uuid(),
  created_by   uuid NOT NULL REFERENCES public.profiles(id) ON DELETE RESTRICT,
  title        text NOT NULL,
  description  text NOT NULL,
  type         text NOT NULL,
  category     text NOT NULL,
  start_at     timestamptz NOT NULL,
  end_at       timestamptz NOT NULL,
  location     text NOT NULL,
  status       text NOT NULL DEFAULT 'published',
  is_hidden    boolean NOT NULL DEFAULT false,
  created_at   timestamptz NOT NULL DEFAULT now(),
  updated_at   timestamptz NOT NULL DEFAULT now(),
  CONSTRAINT activity_title_ck    CHECK (char_length(btrim(title))       BETWEEN 1 AND 120),
  CONSTRAINT activity_desc_ck     CHECK (char_length(btrim(description)) BETWEEN 1 AND 2000),
  CONSTRAINT activity_type_ck     CHECK (type     IN ('campus_event','open_activity')),
  CONSTRAINT activity_category_ck CHECK (category IN ('academic','organization','sports','social','other')),
  CONSTRAINT activity_location_ck CHECK (char_length(btrim(location))    BETWEEN 1 AND 200),
  CONSTRAINT activity_status_ck   CHECK (status   IN ('published','cancelled')),
  CONSTRAINT activity_time_ck     CHECK (end_at > start_at)
);

CREATE TABLE public.activity_participants (
  activity_id  uuid NOT NULL REFERENCES public.activities(id) ON DELETE RESTRICT,
  user_id      uuid NOT NULL REFERENCES public.profiles(id)   ON DELETE RESTRICT,
  joined_at    timestamptz NOT NULL DEFAULT now(),
  PRIMARY KEY (activity_id, user_id)
);

-- ---------------------------------------------------------------------
-- 3. Forum: discussion_posts & discussion_comments
-- ---------------------------------------------------------------------
CREATE TABLE public.discussion_posts (
  id          uuid PRIMARY KEY DEFAULT gen_random_uuid(),
  author_id   uuid NOT NULL REFERENCES public.profiles(id) ON DELETE RESTRICT,
  title       text NOT NULL,
  body        text NOT NULL,
  category    text NOT NULL,
  status      text NOT NULL DEFAULT 'visible',
  created_at  timestamptz NOT NULL DEFAULT now(),
  updated_at  timestamptz NOT NULL DEFAULT now(),
  CONSTRAINT post_title_ck    CHECK (char_length(btrim(title)) BETWEEN 1 AND 120),
  CONSTRAINT post_body_ck     CHECK (char_length(btrim(body))  BETWEEN 1 AND 4000),
  CONSTRAINT post_category_ck CHECK (category IN ('general','academic','campus_information','qa','lost_found')),
  CONSTRAINT post_status_ck   CHECK (status   IN ('visible','hidden','deleted'))
);

CREATE TABLE public.discussion_comments (
  id          uuid PRIMARY KEY DEFAULT gen_random_uuid(),
  post_id     uuid NOT NULL REFERENCES public.discussion_posts(id) ON DELETE RESTRICT,
  author_id   uuid NOT NULL REFERENCES public.profiles(id)         ON DELETE RESTRICT,
  body        text NOT NULL,
  status      text NOT NULL DEFAULT 'visible',
  created_at  timestamptz NOT NULL DEFAULT now(),
  CONSTRAINT comment_body_ck   CHECK (char_length(btrim(body)) BETWEEN 1 AND 1000),
  CONSTRAINT comment_status_ck CHECK (status IN ('visible','hidden','deleted'))
);

-- ---------------------------------------------------------------------
-- 4. Notifikasi & laporan
--    notifications.target_id / source_actor_id = referensi logis (tanpa FK)
--    supaya notifikasi tetap terbaca walau target sudah tidak tersedia.
-- ---------------------------------------------------------------------
CREATE TABLE public.notifications (
  id               uuid PRIMARY KEY DEFAULT gen_random_uuid(),
  recipient_id     uuid NOT NULL REFERENCES public.profiles(id) ON DELETE RESTRICT,
  kind             text NOT NULL,
  target_id        uuid NOT NULL,
  source_actor_id  uuid NOT NULL,
  created_at       timestamptz NOT NULL DEFAULT now(),
  read_at          timestamptz DEFAULT NULL,
  CONSTRAINT notification_kind_ck CHECK (kind IN ('new_comment','new_participant'))
);

CREATE TABLE private.reports (
  id           uuid PRIMARY KEY DEFAULT gen_random_uuid(),
  reporter_id  uuid NOT NULL REFERENCES public.profiles(id) ON DELETE RESTRICT,
  post_id      uuid REFERENCES public.discussion_posts(id)    ON DELETE RESTRICT,
  comment_id   uuid REFERENCES public.discussion_comments(id) ON DELETE RESTRICT,
  reason       text NOT NULL,
  status       text NOT NULL DEFAULT 'pending',
  decision     text,
  reviewed_by  text,
  reviewed_at  timestamptz,
  created_at   timestamptz NOT NULL DEFAULT now(),
  CONSTRAINT report_reason_ck CHECK (char_length(btrim(reason)) BETWEEN 1 AND 500),
  CONSTRAINT report_status_ck CHECK (status IN ('pending','reviewed','resolved')),
  CONSTRAINT report_target_ck CHECK ((post_id IS NOT NULL) <> (comment_id IS NOT NULL)),
  CONSTRAINT report_review_ck CHECK (
    (status = 'pending' AND decision IS NULL AND reviewed_by IS NULL
       AND reviewed_at IS NULL)
    OR
    (status IN ('reviewed','resolved') AND decision IS NOT NULL
       AND reviewed_by IS NOT NULL AND reviewed_at IS NOT NULL
       AND char_length(btrim(decision)) BETWEEN 1 AND 1000)
  )
);

-- ---------------------------------------------------------------------
-- 5. Audit operator (ditulis oleh fungsi admin privat, bukan client)
-- ---------------------------------------------------------------------
CREATE TABLE private.admin_audit (
  id            uuid PRIMARY KEY DEFAULT gen_random_uuid(),
  operator_ref  text NOT NULL,
  db_actor      text NOT NULL DEFAULT session_user,
  action        text NOT NULL,
  target_type   text NOT NULL,
  target_id     uuid NOT NULL,
  decision      text NOT NULL,
  occurred_at   timestamptz NOT NULL DEFAULT now(),
  CONSTRAINT audit_operator_ck CHECK (char_length(btrim(operator_ref)) BETWEEN 1 AND 100),
  CONSTRAINT audit_action_ck   CHECK (action IN ('verify','authorize','moderate','review_report','restrict')),
  CONSTRAINT audit_target_ck   CHECK (target_type IN ('account','activity','post','comment','report')),
  CONSTRAINT audit_decision_ck CHECK (char_length(btrim(decision)) BETWEEN 1 AND 1000)
);

-- ---------------------------------------------------------------------
-- 6. Index awal (DOC-04 §07)
-- ---------------------------------------------------------------------
CREATE INDEX activities_feed_idx
  ON public.activities (status, is_hidden, end_at, start_at, id);
CREATE INDEX activities_creator_idx
  ON public.activities (created_by, created_at);
CREATE INDEX activity_participants_user_idx
  ON public.activity_participants (user_id, activity_id);
CREATE INDEX discussion_posts_feed_idx
  ON public.discussion_posts (status, created_at DESC, id);
CREATE INDEX discussion_comments_post_idx
  ON public.discussion_comments (post_id, status, created_at, id);
CREATE INDEX notifications_recipient_idx
  ON public.notifications (recipient_id, created_at DESC, id);
CREATE INDEX notifications_unread_idx
  ON public.notifications (recipient_id) WHERE read_at IS NULL;
CREATE INDEX reports_status_idx   ON private.reports (status, created_at);
CREATE INDEX reports_post_idx     ON private.reports (post_id);
CREATE INDEX reports_comment_idx  ON private.reports (comment_id);
CREATE INDEX admin_audit_target_idx
  ON private.admin_audit (target_type, target_id, occurred_at);

-- ---------------------------------------------------------------------
-- 7. Trigger auth_user_init (DOC-04 §12, §14)
--    AFTER INSERT auth.users -> profil kosong + akun private pending/student.
--    Tidak membaca raw_user_meta_data. Jika gagal, signup ikut rollback.
-- ---------------------------------------------------------------------
CREATE FUNCTION private.auth_user_init()
RETURNS trigger
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = ''
AS $$
BEGIN
  INSERT INTO public.profiles (id) VALUES (NEW.id);
  INSERT INTO private.account_private (user_id) VALUES (NEW.id);
  RETURN NEW;
END;
$$;

REVOKE ALL ON FUNCTION private.auth_user_init() FROM PUBLIC, anon, authenticated;

CREATE TRIGGER auth_user_init
  AFTER INSERT ON auth.users
  FOR EACH ROW EXECUTE FUNCTION private.auth_user_init();

-- ---------------------------------------------------------------------
-- 8. Baseline RLS + DEFAULT DENY (sebelum ada policy/grant apa pun)
--    Grant minimum + policy ditambahkan per migration berikutnya.
-- ---------------------------------------------------------------------
ALTER TABLE public.profiles              ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.activities            ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.activity_participants ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.discussion_posts      ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.discussion_comments   ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.notifications         ENABLE ROW LEVEL SECURITY;
ALTER TABLE private.account_private      ENABLE ROW LEVEL SECURITY;
ALTER TABLE private.reports              ENABLE ROW LEVEL SECURITY;
ALTER TABLE private.admin_audit          ENABLE ROW LEVEL SECURITY;

REVOKE ALL ON public.profiles              FROM PUBLIC, anon, authenticated;
REVOKE ALL ON public.activities            FROM PUBLIC, anon, authenticated;
REVOKE ALL ON public.activity_participants FROM PUBLIC, anon, authenticated;
REVOKE ALL ON public.discussion_posts      FROM PUBLIC, anon, authenticated;
REVOKE ALL ON public.discussion_comments   FROM PUBLIC, anon, authenticated;
REVOKE ALL ON public.notifications         FROM PUBLIC, anon, authenticated;
REVOKE ALL ON private.account_private      FROM PUBLIC, anon, authenticated;
REVOKE ALL ON private.reports              FROM PUBLIC, anon, authenticated;
REVOKE ALL ON private.admin_audit          FROM PUBLIC, anon, authenticated;

COMMIT;

-- =====================================================================
-- VERIFIKASI (jalankan manual setelah apply; bukan bagian migration)
-- =====================================================================
-- 1) Semua tabel punya RLS aktif (kolom rls_enabled harus true semua):
--    SELECT n.nspname AS schema, c.relname AS tabel, c.relrowsecurity AS rls_enabled
--    FROM pg_class c JOIN pg_namespace n ON n.oid = c.relnamespace
--    WHERE c.relkind = 'r' AND n.nspname IN ('public','private')
--    ORDER BY 1, 2;
--
-- 2) Tidak ada grant tabel ke anon/authenticated (harus 0 baris):
--    SELECT grantee, table_schema, table_name, privilege_type
--    FROM information_schema.role_table_grants
--    WHERE table_schema IN ('public','private')
--      AND grantee IN ('anon','authenticated','PUBLIC');
--
-- 3) Trigger terpasang di auth.users:
--    SELECT tgname FROM pg_trigger
--    WHERE tgrelid = 'auth.users'::regclass AND NOT tgisinternal;
