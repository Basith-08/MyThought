-- Apply after the initial thoughts migration, before releasing the updated app.
begin;

-- Invoker rights preserve RLS. No caller-supplied user ID can select another account.
create or replace function public.get_dashboard_summary()
returns jsonb
language sql
stable
security invoker
set search_path = ''
as $$
    with mine as materialized (
        select id, content, created_at,
               (created_at at time zone 'Asia/Jakarta')::date as day
        from public.thoughts
        where user_id = (select auth.uid())
    ),
    today as (
        select (now() at time zone 'Asia/Jakarta')::date as day
    ),
    week as (
        select today.day - n as day
        from today cross join generate_series(0, 6) as n
    )
    select jsonb_build_object(
        'totalThoughts', (select count(*) from mine),
        'todayThoughts', (select count(*) from mine where day = (select day from today)),
        'activeDays', (select count(distinct day) from mine),
        'totalWords', (
            select coalesce(sum(case
                when content !~ '[^[:space:]]' then 0
                else cardinality(regexp_split_to_array(
                    regexp_replace(content, '^[[:space:]]+|[[:space:]]+$', '', 'g'),
                    '[[:space:]]+'
                ))
            end), 0) from mine
        ),
        'weeklyActivity', (
            select jsonb_agg(jsonb_build_object(
                'day', (array['Sen', 'Sel', 'Rab', 'Kam', 'Jum', 'Sab', 'Min'])[extract(isodow from week.day)::int],
                'total', (select count(*) from mine where mine.day = week.day)
            ) order by week.day) from week
        ),
        'recentThoughts', (
            select coalesce(jsonb_agg(to_jsonb(recent) order by recent.created_at desc, recent.id desc), '[]'::jsonb)
            from (
                select id, content, created_at from mine
                order by created_at desc, id desc limit 3
            ) recent
        )
    );
$$;

revoke all on function public.get_dashboard_summary() from public, anon;
grant execute on function public.get_dashboard_summary() to authenticated;

create index if not exists thoughts_user_created_id_idx
    on public.thoughts (user_id, created_at desc, id desc);

notify pgrst, 'reload schema';
commit;
