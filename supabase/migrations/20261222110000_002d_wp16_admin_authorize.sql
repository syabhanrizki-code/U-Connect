-- 002d WP-16 (ADM-02): operator mengubah role student/organizer (SQL Editor saja)
BEGIN;

CREATE OR REPLACE FUNCTION private.admin_authorize(
  p_user_id uuid, p_role text, p_operator_ref text, p_reason text)
RETURNS jsonb
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = ''
AS $$
DECLARE
  v_status text;
BEGIN
  IF NOT EXISTS (SELECT 1 FROM private.admin_operators o
                 WHERE o.operator_ref = btrim(p_operator_ref) AND o.is_active) THEN
    RAISE EXCEPTION USING ERRCODE = 'PT403', MESSAGE = 'OPERATOR_NOT_REGISTERED';
  END IF;

  IF p_user_id IS NULL OR p_role IS NULL
     OR p_role NOT IN ('student', 'organizer')
     OR p_reason IS NULL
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
     SET role = p_role, updated_at = now()
   WHERE user_id = p_user_id;

  INSERT INTO private.admin_audit
         (operator_ref, action, target_type, target_id, decision)
  VALUES (btrim(p_operator_ref), 'authorize', 'account', p_user_id,
          p_role || ': ' || btrim(p_reason));

  RETURN jsonb_build_object('user_id', p_user_id, 'role', p_role);
END;
$$;

REVOKE ALL ON FUNCTION private.admin_authorize(uuid, text, text, text)
  FROM PUBLIC, anon, authenticated;

COMMIT;
