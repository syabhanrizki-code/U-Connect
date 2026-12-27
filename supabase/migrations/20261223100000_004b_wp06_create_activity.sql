-- 004b (WP-06, ACT-01): create_activity.
-- Lock order: account -> activity (create belum punya target activity).
CREATE FUNCTION public.create_activity(
  p_title text,
  p_description text,
  p_type text,
  p_category text,
  p_start_at timestamptz,
  p_end_at timestamptz,
  p_location text
)
RETURNS jsonb
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = ''
AS $function$
DECLARE
  v_uid         uuid := (SELECT auth.uid());
  v_status      text;
  v_role        text;
  v_confirmed   boolean;
  v_title       text := btrim(p_title);
  v_description text := btrim(p_description);
  v_location    text := btrim(p_location);
  v_result      jsonb;
BEGIN
  IF v_uid IS NULL THEN
    RAISE EXCEPTION USING ERRCODE = 'PT401', MESSAGE = 'SESSION_REQUIRED';
  END IF;

  SELECT a.status, a.role, (u.email_confirmed_at IS NOT NULL)
    INTO v_status, v_role, v_confirmed
  FROM private.account_private a
  JOIN auth.users u ON u.id = a.user_id
  WHERE a.user_id = v_uid
  FOR UPDATE OF a;

  IF NOT FOUND OR v_confirmed IS NOT TRUE OR v_status <> 'active' THEN
    RAISE EXCEPTION USING ERRCODE = 'PT403', MESSAGE = 'ACCOUNT_NOT_ACTIVE';
  END IF;

  IF v_title IS NULL OR char_length(v_title) NOT BETWEEN 1 AND 120
     OR v_description IS NULL OR char_length(v_description) NOT BETWEEN 1 AND 2000
     OR v_location IS NULL OR char_length(v_location) NOT BETWEEN 1 AND 200
     OR p_type IS NULL OR p_type NOT IN ('campus_event','open_activity')
     OR p_category IS NULL OR p_category NOT IN ('academic','organization','sports','social','other')
     OR p_start_at IS NULL OR NOT isfinite(p_start_at)
     OR p_end_at IS NULL OR NOT isfinite(p_end_at)
     OR p_end_at <= p_start_at THEN
    RAISE EXCEPTION USING ERRCODE = 'PT400', MESSAGE = 'INVALID_INPUT';
  END IF;

  IF p_type = 'campus_event' AND v_role IS DISTINCT FROM 'organizer' THEN
    RAISE EXCEPTION USING ERRCODE = 'PT403', MESSAGE = 'FORBIDDEN';
  END IF;

  -- Dicek setelah lock: waktu tunggu lock ikut diperhitungkan
  IF p_end_at <= clock_timestamp() THEN
    RAISE EXCEPTION USING ERRCODE = 'PT400', MESSAGE = 'INVALID_INPUT';
  END IF;

  INSERT INTO public.activities
    (created_by, title, description, type, category, start_at, end_at, location)
  VALUES
    (v_uid, v_title, v_description, p_type, p_category, p_start_at, p_end_at, v_location)
  RETURNING jsonb_build_object(
    'id', id, 'created_by', created_by, 'title', title,
    'description', description, 'type', type, 'category', category,
    'start_at', start_at, 'end_at', end_at, 'location', location,
    'status', status, 'is_hidden', is_hidden,
    'created_at', created_at, 'updated_at', updated_at)
  INTO v_result;

  RETURN v_result;
END;
$function$;

REVOKE ALL ON FUNCTION public.create_activity(text,text,text,text,timestamptz,timestamptz,text) FROM PUBLIC, anon, authenticated;
GRANT EXECUTE ON FUNCTION public.create_activity(text,text,text,text,timestamptz,timestamptz,text) TO authenticated;
