
-- ============================================================
-- THOUGHTS SYNC MIGRATION
-- SUPABASE SAFE RE-RUN VERSION
-- Existing journal rows and sync receipts are preserved.
-- ============================================================

BEGIN;

-- ============================================================
-- 1. THOUGHTS COLUMNS
-- ============================================================

ALTER TABLE public.thoughts
ADD COLUMN IF NOT EXISTS server_version bigint NOT NULL DEFAULT 1;

ALTER TABLE public.thoughts
ADD COLUMN IF NOT EXISTS deleted_at timestamptz;


-- ============================================================
-- 2. SYNC RECEIPTS TABLE
-- ============================================================

CREATE TABLE IF NOT EXISTS public.thought_sync_receipts (
    user_id uuid NOT NULL REFERENCES auth.users(id) ON DELETE CASCADE,
    operation_id uuid NOT NULL,
    result jsonb NOT NULL,
    PRIMARY KEY (user_id, operation_id)
);

ALTER TABLE public.thought_sync_receipts
ENABLE ROW LEVEL SECURITY;

REVOKE ALL ON TABLE public.thought_sync_receipts
FROM PUBLIC, anon, authenticated;


-- ============================================================
-- 3. THOUGHT REVISION FUNCTION
-- ============================================================

CREATE OR REPLACE FUNCTION public.thought_revision()
RETURNS trigger
LANGUAGE plpgsql
SET search_path = ''
AS $$
BEGIN
    NEW.server_version := COALESCE(OLD.server_version, 0) + 1;
    RETURN NEW;
END;
$$;


-- ============================================================
-- 4. THOUGHT REVISION TRIGGER
-- ============================================================

DROP TRIGGER IF EXISTS thought_revision
ON public.thoughts;

CREATE TRIGGER thought_revision
BEFORE UPDATE ON public.thoughts
FOR EACH ROW
EXECUTE FUNCTION public.thought_revision();


-- ============================================================
-- 5. SOFT DELETE FUNCTION
-- ============================================================

CREATE OR REPLACE FUNCTION public.thought_soft_delete()
RETURNS trigger
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = ''
AS $$
BEGIN

    -- Allow account deletion cascades.
    IF NOT EXISTS (
        SELECT 1
        FROM auth.users
        WHERE id = OLD.user_id
    ) THEN
        RETURN OLD;
    END IF;

    -- Preserve journal entry as tombstone.
    UPDATE public.thoughts
    SET deleted_at = COALESCE(deleted_at, now())
    WHERE id = OLD.id;

    RETURN NULL;

END;
$$;


-- ============================================================
-- 6. SOFT DELETE TRIGGER
-- ============================================================

DROP TRIGGER IF EXISTS thought_soft_delete
ON public.thoughts;

CREATE TRIGGER thought_soft_delete
BEFORE DELETE ON public.thoughts
FOR EACH ROW
EXECUTE FUNCTION public.thought_soft_delete();


-- ============================================================
-- 7. SELECT POLICY
-- ============================================================

DROP POLICY IF EXISTS thoughts_select_own
ON public.thoughts;

CREATE POLICY thoughts_select_own
ON public.thoughts
FOR SELECT
TO authenticated
USING (
    user_id = (SELECT auth.uid())
    AND deleted_at IS NULL
);


-- ============================================================
-- 8. SYNC THOUGHT FUNCTION
-- ============================================================

CREATE OR REPLACE FUNCTION public.sync_thought(
    p_owner uuid,
    p_operation uuid,
    p_id uuid,
    p_base bigint,
    p_deleted boolean,
    p_content text,
    p_tags text[],
    p_mood text,
    p_created timestamptz
)
RETURNS jsonb
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = ''
AS $$
DECLARE
    r public.thoughts;
    answer jsonb;
BEGIN

    -- Verify authenticated owner.
    IF auth.uid() IS NULL
       OR auth.uid() IS DISTINCT FROM p_owner THEN
        RAISE EXCEPTION 'Session mismatch'
        USING ERRCODE = '42501';
    END IF;

    -- Serialize operations per user.
    PERFORM pg_advisory_xact_lock(
        hashtextextended(p_owner::text, 0)
    );

    -- Check previous operation receipt.
    SELECT result
    INTO answer
    FROM public.thought_sync_receipts
    WHERE user_id = p_owner
      AND operation_id = p_operation;

    IF FOUND THEN
        RETURN answer;
    END IF;

    -- Lock journal entry.
    SELECT *
    INTO r
    FROM public.thoughts
    WHERE id = p_id
    FOR UPDATE;

    -- Prevent cross-user access.
    IF FOUND AND r.user_id <> p_owner THEN
        RAISE EXCEPTION 'Not authorized'
        USING ERRCODE = '42501';
    END IF;

    -- Compare server version.
    IF (
        r.id IS NULL AND p_base <> 0
    ) OR (
        r.id IS NOT NULL AND r.server_version <> p_base
    ) THEN

        answer := jsonb_build_object(
            'conflict', true,
            'remote', to_jsonb(r)
        );

    ELSE

        IF r.id IS NULL THEN

            -- Insert new thought.
            INSERT INTO public.thoughts (
                id,
                user_id,
                content,
                tags,
                mood,
                created_at,
                deleted_at
            )
            VALUES (
                p_id,
                p_owner,
                p_content,
                p_tags,
                p_mood,
                p_created,
                CASE
                    WHEN p_deleted THEN now()
                    ELSE NULL
                END
            )
            RETURNING * INTO r;

        ELSE

            -- Update existing thought.
            -- Never revive an existing tombstone.
            UPDATE public.thoughts
            SET
                content = p_content,
                tags = p_tags,
                mood = p_mood,
                deleted_at = CASE
                    WHEN p_deleted OR r.deleted_at IS NOT NULL
                    THEN COALESCE(r.deleted_at, now())
                    ELSE NULL
                END
            WHERE id = p_id
            RETURNING * INTO r;

        END IF;

        answer := jsonb_build_object(
            'conflict', false,
            'remote', to_jsonb(r)
        );

    END IF;

    -- Save idempotency receipt.
    INSERT INTO public.thought_sync_receipts (
        user_id,
        operation_id,
        result
    )
    VALUES (
        p_owner,
        p_operation,
        answer
    );

    RETURN answer;

END;
$$;


-- ============================================================
-- 9. PULL THOUGHTS FUNCTION
-- ============================================================

CREATE OR REPLACE FUNCTION public.pull_thoughts(
    p_owner uuid,
    p_after uuid DEFAULT NULL
)
RETURNS SETOF public.thoughts
LANGUAGE plpgsql
STABLE
SECURITY DEFINER
SET search_path = ''
AS $$
BEGIN

    IF auth.uid() IS NULL
       OR auth.uid() IS DISTINCT FROM p_owner THEN
        RAISE EXCEPTION 'Session mismatch'
        USING ERRCODE = '42501';
    END IF;

    RETURN QUERY
    SELECT *
    FROM public.thoughts
    WHERE user_id = p_owner
      AND (
          p_after IS NULL
          OR id > p_after
      )
    ORDER BY id
    LIMIT 200;

END;
$$;


-- ============================================================
-- 10. FUNCTION PERMISSIONS
-- ============================================================

REVOKE ALL ON FUNCTION public.sync_thought(
    uuid, uuid, uuid, bigint, boolean,
    text, text[], text, timestamptz
) FROM PUBLIC, anon;

GRANT EXECUTE ON FUNCTION public.sync_thought(
    uuid, uuid, uuid, bigint, boolean,
    text, text[], text, timestamptz
) TO authenticated;


REVOKE ALL ON FUNCTION public.pull_thoughts(
    uuid, uuid
) FROM PUBLIC, anon;

GRANT EXECUTE ON FUNCTION public.pull_thoughts(
    uuid, uuid
) TO authenticated;


REVOKE ALL ON FUNCTION public.thought_revision()
FROM PUBLIC, anon;

REVOKE ALL ON FUNCTION public.thought_soft_delete()
FROM PUBLIC, anon;


-- ============================================================
-- 11. RELOAD POSTGREST
-- ============================================================

NOTIFY pgrst, 'reload schema';


-- ============================================================
-- 12. COMMIT
-- ============================================================

COMMIT;
