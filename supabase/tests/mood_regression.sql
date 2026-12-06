begin;
set local time zone 'America/New_York';
insert into auth.users(id) values
    ('11111111-1111-1111-1111-111111111111'),
    ('22222222-2222-2222-2222-222222222222');

insert into public.thoughts(user_id, content, mood, created_at) values
    ('11111111-1111-1111-1111-111111111111', 'hari ini satu', 'good', now()),
    ('11111111-1111-1111-1111-111111111111', 'hari ini dua', 'good', now()),
    ('11111111-1111-1111-1111-111111111111', 'hari ini tiga', 'low', now()),
    ('11111111-1111-1111-1111-111111111111', 'batas awal', 'very_low',
        (((now() at time zone 'Asia/Jakarta')::date - 6)::timestamp at time zone 'Asia/Jakarta')),
    ('11111111-1111-1111-1111-111111111111', 'tanpa mood', null, now()),
    ('11111111-1111-1111-1111-111111111111', 'sebelum batas', 'great',
        (((now() at time zone 'Asia/Jakarta')::date - 6)::timestamp at time zone 'Asia/Jakarta') - interval '1 microsecond'),
    ('11111111-1111-1111-1111-111111111111', 'sesudah batas', 'great',
        (((now() at time zone 'Asia/Jakarta')::date + 1)::timestamp at time zone 'Asia/Jakarta')),
    ('22222222-2222-2222-2222-222222222222', 'mood bob', 'great', now());

set local role authenticated;
select set_config('request.jwt.claim.sub', '11111111-1111-1111-1111-111111111111', true);

do $$
declare s jsonb; affected integer;
begin
    s := public.get_weekly_mood_summary();
    if (s->>'total')::int <> 4 or (s->>'unrated')::int <> 1 then
        raise exception 'Weekly totals must include only own in-window entries: %', s;
    end if;
    if (select (value->>'total')::int from jsonb_array_elements(s->'counts') where value->>'mood' = 'good') <> 2
        or (select (value->>'total')::int from jsonb_array_elements(s->'counts') where value->>'mood' = 'great') <> 0 then
        raise exception 'Mood distribution must ignore old/future and foreign notes';
    end if;
    if jsonb_array_length(s->'days') <> 7
        or s->'days'->0->>'date' <> ((now() at time zone 'Asia/Jakarta')::date - 6)::text
        or (s->'days'->0->>'total')::int <> 1
        or (s->'days'->6->>'total')::int <> 3 then
        raise exception 'Daily buckets must use Jakarta boundaries and ascending dates: %', s;
    end if;
    if public.get_dashboard_summary()->'moodSummary' <> s
        or not ((public.get_dashboard_summary()->'recentThoughts'->0) ? 'mood') then
        raise exception 'Dashboard must expose weekly statistics and note moods';
    end if;

    if not exists (select 1 from public.search_thoughts('hari ini satu') where mood = 'good') then
        raise exception 'History search must retain saved mood';
    end if;

    begin
        insert into public.thoughts(content, mood) values ('invalid', 'unknown');
        raise exception 'Unknown mood unexpectedly accepted';
    exception when check_violation then null;
    end;

    insert into public.thoughts(content, mood) values ('mood baru', 'neutral');
    update public.thoughts set mood = 'great' where content = 'mood baru';
    if not exists (select 1 from public.thoughts where content = 'mood baru' and mood = 'great') then
        raise exception 'Own mood update should succeed';
    end if;
    update public.thoughts set mood = null where content = 'mood baru';
    if not exists (select 1 from public.thoughts where content = 'mood baru' and mood is null) then
        raise exception 'Clearing a mood should succeed';
    end if;
    update public.thoughts set mood = 'great' where content = 'hari ini tiga';
    s := public.get_weekly_mood_summary();
    if (select (value->>'total')::int from jsonb_array_elements(s->'counts') where value->>'mood' = 'low') <> 0
        or (select (value->>'total')::int from jsonb_array_elements(s->'counts') where value->>'mood' = 'great') <> 1
        or (s->>'unrated')::int <> 2 then
        raise exception 'Summary must reflect mood edits and clears';
    end if;
    delete from public.thoughts where content = 'hari ini tiga';
    if (public.get_weekly_mood_summary()->>'total')::int <> 3 then
        raise exception 'Summary must exclude deleted notes';
    end if;
    update public.thoughts set mood = 'low' where content = 'mood bob';
    get diagnostics affected = row_count;
    if affected <> 0 then raise exception 'Mood must not bypass ownership policies'; end if;
end;
$$;

select set_config('request.jwt.claim.sub', '22222222-2222-2222-2222-222222222222', true);
do $$
begin
    if (public.get_weekly_mood_summary()->>'total')::int <> 1 then
        raise exception 'Bob must not see Alice mood statistics';
    end if;
end;
$$;
select set_config('request.jwt.claim.sub', '', true);
do $$
begin
    if (public.get_weekly_mood_summary()->>'total')::int <> 0
        or (public.get_weekly_mood_summary()->>'unrated')::int <> 0 then
        raise exception 'Missing authentication must expose no mood entries';
    end if;
end;
$$;

reset role;
do $$
begin
    if has_function_privilege('anon', 'public.get_weekly_mood_summary()', 'execute') then
        raise exception 'Anonymous mood statistics must not be granted';
    end if;
end;
$$;
rollback;
