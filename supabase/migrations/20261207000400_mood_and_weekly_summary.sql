-- Mood is optional. Existing notes retain NULL; ownership/RLS policies are unchanged.
begin;

alter table public.thoughts
    add column mood text
    constraint thoughts_mood_valid check (mood in ('very_low', 'low', 'neutral', 'good', 'great'));
grant insert (mood), update (mood) on public.thoughts to authenticated;

create function public.get_weekly_mood_summary()
returns jsonb
language sql stable security invoker set search_path = ''
as $$
    with bounds as (
        select (now() at time zone 'Asia/Jakarta')::date as today
    ),
    own as materialized (
        select mood, (created_at at time zone 'Asia/Jakarta')::date as day
        from public.thoughts
        where user_id = (select auth.uid())
          and created_at >= (((select today from bounds) - 6)::timestamp at time zone 'Asia/Jakarta')
          and created_at < (((select today from bounds) + 1)::timestamp at time zone 'Asia/Jakarta')
    ),
    moods(code, position) as (
        values ('very_low', 1), ('low', 2), ('neutral', 3), ('good', 4), ('great', 5)
    ),
    week as (
        select today - n as day from bounds cross join generate_series(0, 6) as n
    )
    select jsonb_build_object(
        'total', (select count(*) from own where mood is not null),
        'unrated', (select count(*) from own where mood is null),
        'counts', (
            select jsonb_agg(jsonb_build_object(
                'mood', moods.code,
                'total', (select count(*) from own where mood = moods.code)
            ) order by moods.position)
            from moods
        ),
        'days', (
            select jsonb_agg(jsonb_build_object(
                'date', week.day::text,
                'total', (select count(*) from own where day = week.day and mood is not null),
                'counts', (
                    select jsonb_agg(jsonb_build_object(
                        'mood', moods.code,
                        'total', (select count(*) from own where day = week.day and mood = moods.code)
                    ) order by moods.position)
                    from moods
                )
            ) order by week.day)
            from week
        )
    );
$$;

revoke all on function public.get_weekly_mood_summary() from public, anon;
grant execute on function public.get_weekly_mood_summary() to authenticated;

create or replace function public.get_dashboard_summary()
returns jsonb
language sql
stable
security invoker
set search_path = ''
as $$
    with mine as materialized (
        select id, content, tags, mood, created_at,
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
        'moodSummary', public.get_weekly_mood_summary(),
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
                select id, content, tags, mood, created_at from mine
                order by created_at desc, id desc limit 3
            ) recent
        )
    );
$$;

revoke all on function public.get_dashboard_summary() from public, anon;
grant execute on function public.get_dashboard_summary() to authenticated;

notify pgrst, 'reload schema';
commit;
