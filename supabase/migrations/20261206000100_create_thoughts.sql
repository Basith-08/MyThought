-- Run this migration in the new Supabase project's SQL Editor.
-- Matches Thought.kt and ThoughtRepository.kt.
begin;

create table public.thoughts (
    id uuid primary key default gen_random_uuid(),
    user_id uuid not null default auth.uid()
        references auth.users(id) on delete cascade,
    content text not null,
    created_at timestamptz not null default now()
);

create index thoughts_user_created_at_idx
    on public.thoughts (user_id, created_at desc);

alter table public.thoughts enable row level security;

-- Only signed-in users may access their own rows.
revoke all on table public.thoughts from public, anon, authenticated;
grant usage on schema public to authenticated;
grant select, delete on table public.thoughts to authenticated;
grant insert (content, user_id) on public.thoughts to authenticated;
grant update (content) on public.thoughts to authenticated;

create policy thoughts_select_own
    on public.thoughts for select to authenticated
    using ((select auth.uid()) = user_id);

create policy thoughts_insert_own
    on public.thoughts for insert to authenticated
    with check ((select auth.uid()) = user_id);

create policy thoughts_update_own
    on public.thoughts for update to authenticated
    using ((select auth.uid()) = user_id)
    with check ((select auth.uid()) = user_id);

create policy thoughts_delete_own
    on public.thoughts for delete to authenticated
    using ((select auth.uid()) = user_id);

notify pgrst, 'reload schema';

commit;
