-- Apply after the existing mood migration. No journal rows are discarded.
begin;
alter table public.thoughts add column server_version bigint not null default 1;
alter table public.thoughts add column deleted_at timestamptz;
create table public.thought_sync_receipts (
    user_id uuid not null references auth.users(id) on delete cascade,
    operation_id uuid not null,
    result jsonb not null,
    primary key(user_id, operation_id)
);
alter table public.thought_sync_receipts enable row level security;
revoke all on public.thought_sync_receipts from public, anon, authenticated;

create function public.thought_revision() returns trigger
language plpgsql set search_path = '' as $$
begin
    new.server_version := old.server_version + 1;
    return new;
end;
$$;
create trigger thought_revision before update on public.thoughts
for each row execute function public.thought_revision();

-- Older clients can still request DELETE, but cannot remove the tombstone.
create function public.thought_soft_delete() returns trigger
language plpgsql security definer set search_path = '' as $$
begin
    -- Auth account removal must still cascade; regular journal deletes keep tombstones.
    if not exists(select 1 from auth.users where id = old.user_id) then return old; end if;
    update public.thoughts set deleted_at = now() where id = old.id;
    return null;
end;
$$;
create trigger thought_soft_delete before delete on public.thoughts
for each row execute function public.thought_soft_delete();

drop policy thoughts_select_own on public.thoughts;
create policy thoughts_select_own on public.thoughts for select to authenticated
using (user_id = (select auth.uid()) and deleted_at is null);

create function public.sync_thought(
    p_owner uuid, p_operation uuid, p_id uuid, p_base bigint,
    p_deleted boolean, p_content text, p_tags text[], p_mood text, p_created timestamptz
) returns jsonb language plpgsql security definer set search_path = '' as $$
declare r public.thoughts; answer jsonb;
begin
    if auth.uid() is null or auth.uid() is distinct from p_owner then
        raise exception 'Session mismatch' using errcode = '42501';
    end if;
    perform pg_advisory_xact_lock(hashtextextended(p_owner::text, 0));
    select result into answer from public.thought_sync_receipts
        where user_id = p_owner and operation_id = p_operation;
    if found then return answer; end if;
    select * into r from public.thoughts where id = p_id for update;
    if found and r.user_id <> p_owner then
        raise exception 'Not authorized' using errcode = '42501';
    end if;
    if (r.id is null and p_base <> 0) or (r.id is not null and r.server_version <> p_base) then
        -- CAS failure: leave remote writing untouched.
        answer := jsonb_build_object('conflict', true, 'remote', to_jsonb(r));
    else
        if r.id is null then
            insert into public.thoughts(id, user_id, content, tags, mood, created_at, deleted_at)
            values(p_id, p_owner, p_content, p_tags, p_mood, p_created,
                case when p_deleted then now() else null end) returning * into r;
        else
            -- A tombstone cannot be revived by an outdated client.
            update public.thoughts set content = p_content, tags = p_tags, mood = p_mood,
                deleted_at = case when p_deleted or r.deleted_at is not null then coalesce(r.deleted_at, now()) else null end
            where id = p_id returning * into r;
        end if;
        answer := jsonb_build_object('conflict', false, 'remote', to_jsonb(r));
    end if;
    insert into public.thought_sync_receipts values(p_owner, p_operation, answer);
    return answer;
end;
$$;

create function public.pull_thoughts(p_owner uuid, p_after uuid default null)
returns setof public.thoughts language plpgsql stable security definer set search_path = '' as $$
begin
    if auth.uid() is null or auth.uid() is distinct from p_owner then
        raise exception 'Session mismatch' using errcode = '42501';
    end if;
    return query select * from public.thoughts where user_id = p_owner
        and (p_after is null or id > p_after) order by id limit 200;
end;
$$;
revoke all on function public.sync_thought(uuid,uuid,uuid,bigint,boolean,text,text[],text,timestamptz) from public, anon;
revoke all on function public.pull_thoughts(uuid,uuid) from public, anon;
grant execute on function public.sync_thought(uuid,uuid,uuid,bigint,boolean,text,text[],text,timestamptz) to authenticated;
grant execute on function public.pull_thoughts(uuid,uuid) to authenticated;
revoke all on function public.thought_revision() from public, anon;
revoke all on function public.thought_soft_delete() from public, anon;
notify pgrst, 'reload schema';
commit;
