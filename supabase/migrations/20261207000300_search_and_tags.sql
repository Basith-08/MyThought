-- Adds optional tags without changing existing notes or ownership policies.
begin;

alter table public.thoughts
    add column tags text[] not null default '{}'::text[];

create function public.valid_thought_tags(value text[])
returns boolean
language sql immutable security invoker set search_path = ''
as $$
    select value is not null
        and coalesce(array_ndims(value), 1) = 1
        and cardinality(value) <= 5
        and cardinality(value) = (select count(distinct tag) from unnest(value) as tag)
        and not exists (
            select 1 from unnest(value) as tag
            where tag is null
                or char_length(tag) not between 1 and 24
                or tag <> lower(btrim(tag))
                or tag like '%  %'
                or tag !~ '^[[:alnum:]][[:alnum:] _-]*$'
        );
$$;

revoke all on function public.valid_thought_tags(text[]) from public, anon;
grant execute on function public.valid_thought_tags(text[]) to authenticated;
alter table public.thoughts
    add constraint thoughts_tags_valid check (public.valid_thought_tags(tags));

grant insert (tags), update (tags) on public.thoughts to authenticated;
create index thoughts_tags_idx on public.thoughts using gin(tags);

create function public.search_thoughts(
    p_query text default '',
    p_tag text default null,
    p_offset integer default 0,
    p_limit integer default 50
)
returns setof public.thoughts
language sql stable security invoker set search_path = ''
as $$
    select thought.*
    from public.thoughts as thought
    where thought.user_id = (select auth.uid())
        -- Literal substring search: %, _, commas, and quotes are ordinary text.
        and strpos(lower(thought.content), lower(left(btrim(coalesce(p_query, '')), 200))) > 0
        and (
            nullif(btrim(p_tag), '') is null
            or thought.tags @> array[lower(btrim(p_tag))]
        )
    order by thought.created_at desc, thought.id desc
    limit greatest(1, least(coalesce(p_limit, 50), 100))
    offset greatest(coalesce(p_offset, 0), 0);
$$;

create function public.get_thought_tags()
returns jsonb
language sql stable security invoker set search_path = ''
as $$
    select coalesce(jsonb_agg(tag order by tag), '[]'::jsonb)
    from (
        select distinct unnest(tags) as tag from public.thoughts
        where user_id = (select auth.uid())
    ) own_tags;
$$;

revoke all on function public.search_thoughts(text, text, integer, integer) from public, anon;
revoke all on function public.get_thought_tags() from public, anon;
grant execute on function public.search_thoughts(text, text, integer, integer) to authenticated;
grant execute on function public.get_thought_tags() to authenticated;

create or replace function public.get_dashboard_summary()
returns jsonb
language sql
stable
security invoker
set search_path = ''
as $$
    with mine as materialized (
        select id, content, tags, created_at,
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
                select id, content, tags, created_at from mine
                order by created_at desc, id desc limit 3
            ) recent
        )
    );
$$;

revoke all on function public.get_dashboard_summary() from public, anon;
grant execute on function public.get_dashboard_summary() to authenticated;

notify pgrst, 'reload schema';
commit;
