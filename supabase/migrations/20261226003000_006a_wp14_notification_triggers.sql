-- 006a (WP-14, NOT-02..03): notification triggers for comments and activity participation.
-- Runs inside the insert transaction; verifies recipient active state directly from DB.
BEGIN;

CREATE FUNCTION private.notify_comment()
RETURNS trigger
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = ''
AS $$
DECLARE
  v_recipient uuid;
BEGIN
  IF NEW.status IS DISTINCT FROM 'visible' THEN
    RETURN NEW;
  END IF;

  SELECT p.author_id
    INTO v_recipient
  FROM public.discussion_posts p
  WHERE p.id = NEW.post_id
    AND p.status = 'visible';

  IF NOT FOUND OR v_recipient = NEW.author_id THEN
    RETURN NEW;
  END IF;

  INSERT INTO public.notifications (recipient_id, kind, target_id, source_actor_id)
  SELECT v_recipient, 'new_comment', NEW.post_id, NEW.author_id
  FROM private.account_private a
  JOIN auth.users u ON u.id = a.user_id
  WHERE a.user_id = v_recipient
    AND a.status = 'active'
    AND u.email_confirmed_at IS NOT NULL;

  RETURN NEW;
END;
$$;

REVOKE ALL ON FUNCTION private.notify_comment() FROM PUBLIC, anon, authenticated;

CREATE TRIGGER notify_comment_after_insert
  AFTER INSERT ON public.discussion_comments
  FOR EACH ROW
  EXECUTE FUNCTION private.notify_comment();

CREATE FUNCTION private.notify_participant()
RETURNS trigger
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = ''
AS $$
DECLARE
  v_recipient uuid;
BEGIN
  SELECT a.created_by
    INTO v_recipient
  FROM public.activities a
  WHERE a.id = NEW.activity_id
    AND a.status = 'published'
    AND NOT a.is_hidden;

  IF NOT FOUND OR v_recipient = NEW.user_id THEN
    RETURN NEW;
  END IF;

  INSERT INTO public.notifications (recipient_id, kind, target_id, source_actor_id)
  SELECT v_recipient, 'new_participant', NEW.activity_id, NEW.user_id
  FROM private.account_private a
  JOIN auth.users u ON u.id = a.user_id
  WHERE a.user_id = v_recipient
    AND a.status = 'active'
    AND u.email_confirmed_at IS NOT NULL;

  RETURN NEW;
END;
$$;

REVOKE ALL ON FUNCTION private.notify_participant() FROM PUBLIC, anon, authenticated;

CREATE TRIGGER notify_participant_after_insert
  AFTER INSERT ON public.activity_participants
  FOR EACH ROW
  EXECUTE FUNCTION private.notify_participant();

COMMIT;
