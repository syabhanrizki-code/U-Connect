-- 006b WP-16 (ADM-04): operator meninjau report (SQL Editor saja).
BEGIN;

CREATE FUNCTION private.admin_review_report(
  p_report_id uuid, p_status text, p_decision text, p_operator_ref text)
RETURNS jsonb
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = ''
AS $$
DECLARE
  v_status   text;
  v_decision text := regexp_replace(p_decision, '^\s+|\s+$', '', 'g');
BEGIN
  IF NOT EXISTS (SELECT 1 FROM private.admin_operators o
                 WHERE o.operator_ref = btrim(p_operator_ref) AND o.is_active) THEN
    RAISE EXCEPTION USING ERRCODE = 'PT403', MESSAGE = 'OPERATOR_NOT_REGISTERED';
  END IF;

  IF p_report_id IS NULL OR p_status IS NULL
     OR p_status NOT IN ('reviewed', 'resolved')
     OR v_decision IS NULL
     OR char_length(v_decision) NOT BETWEEN 1 AND 900 THEN
    RAISE EXCEPTION USING ERRCODE = 'PT400', MESSAGE = 'INVALID_INPUT';
  END IF;

  SELECT r.status INTO v_status
  FROM private.reports r
  WHERE r.id = p_report_id
  FOR UPDATE;

  IF NOT FOUND THEN
    RAISE EXCEPTION USING ERRCODE = 'PT404', MESSAGE = 'NOT_AVAILABLE';
  END IF;

  -- pending -> reviewed/resolved, reviewed -> resolved.
  IF v_status = 'resolved' OR v_status = p_status THEN
    RAISE EXCEPTION USING ERRCODE = 'PT409', MESSAGE = 'INVALID_STATUS_TRANSITION';
  END IF;

  UPDATE private.reports
     SET status = p_status, decision = v_decision,
         reviewed_by = btrim(p_operator_ref), reviewed_at = now()
   WHERE id = p_report_id;

  INSERT INTO private.admin_audit
         (operator_ref, action, target_type, target_id, decision)
  VALUES (btrim(p_operator_ref), 'review_report', 'report', p_report_id,
          p_status || ': ' || v_decision);

  RETURN jsonb_build_object('report_id', p_report_id, 'status', p_status);
END;
$$;

REVOKE ALL ON FUNCTION private.admin_review_report(uuid, text, text, text)
  FROM PUBLIC, anon, authenticated;

COMMIT;
