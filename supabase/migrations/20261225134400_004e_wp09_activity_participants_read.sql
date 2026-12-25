-- 004e (WP-09, ACT-07): least-privilege read access to activity participants.
BEGIN;

REVOKE ALL ON TABLE public.activity_participants FROM PUBLIC, anon, authenticated;
GRANT SELECT ON TABLE public.activity_participants TO authenticated;

CREATE POLICY activity_participants_read ON public.activity_participants
  FOR SELECT TO authenticated
  USING (
    (SELECT private.is_active())
    AND EXISTS (
      SELECT 1
      FROM public.activities AS a
      WHERE a.id = activity_participants.activity_id
        AND NOT a.is_hidden
        AND (
          a.status <> 'cancelled'
          OR activity_participants.user_id = (SELECT auth.uid())
        )
    )
  );

COMMIT;

-- Manual verification with authenticated JWTs after applying:
-- * active viewer + visible non-cancelled activity: participant rows are readable.
-- * visible cancelled activity: only the viewer's own membership row is readable.
-- * hidden activity, cancelled activity without own membership, or inactive viewer: no rows.
-- * anonymous requests and direct participant mutations must remain unavailable.
