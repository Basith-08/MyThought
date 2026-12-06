begin;
insert into auth.users(id) values
    ('11111111-1111-1111-1111-111111111111'),
    ('22222222-2222-2222-2222-222222222222');
insert into public.thoughts(user_id, content, tags)
select '11111111-1111-1111-1111-111111111111'::uuid, 'Ide pekerjaan ' || n, array['pekerjaan', 'ide baru']
from generate_series(1, 75) as n;
insert into public.thoughts(user_id, content, tags) values
    ('11111111-1111-1111-1111-111111111111', 'Diskon 100%_ untuk keluarga', array['keluarga']),
    ('11111111-1111-1111-1111-111111111111', 'Catatan tanpa tag', '{}'),
    ('22222222-2222-2222-2222-222222222222', 'Ide pekerjaan rahasia', array['rahasia']);

set local role authenticated;
select set_config('request.jwt.claim.sub', '11111111-1111-1111-1111-111111111111', true);
do $$
begin
    if (select count(*) from public.search_thoughts('IDE', 'pekerjaan', 0, 50)) <> 50
        or (select count(*) from public.search_thoughts('ide', 'pekerjaan', 50, 50)) <> 25 then
        raise exception 'Search must paginate across all matching notes';
    end if;
    if exists (
        select id from public.search_thoughts('ide', 'pekerjaan', 0, 50)
        intersect select id from public.search_thoughts('ide', 'pekerjaan', 50, 50)
    ) then raise exception 'Search pages must have stable nonoverlapping ordering'; end if;
    if (select count(*) from public.search_thoughts('100%_', null, 0, 50)) <> 1
        or (select count(*) from public.search_thoughts('%', null, 0, 50)) <> 1 then
        raise exception 'Search wildcard characters must be literal';
    end if;
    if exists (select 1 from public.search_thoughts('rahasia', null, 0, 50))
        or (select count(*) from public.search_thoughts('', 'keluarga', 0, 50)) <> 1 then
        raise exception 'Search/tag filter must respect owner and selected tag';
    end if;
    if public.get_thought_tags() <> '["ide baru", "keluarga", "pekerjaan"]'::jsonb then
        raise exception 'Available tags must contain only own distinct tags';
    end if;
    if not ((public.get_dashboard_summary()->'recentThoughts'->0) ? 'tags') then
        raise exception 'Recent notes must include tags';
    end if;
    begin
        insert into public.thoughts(content, tags) values ('invalid', array['duplicate', 'duplicate']);
        raise exception 'Duplicate tags unexpectedly accepted';
    exception when check_violation then null;
    end;
    begin
        insert into public.thoughts(content, tags) values ('invalid', array['Uppercase']);
        raise exception 'Noncanonical tag unexpectedly accepted';
    exception when check_violation then null;
    end;
    begin
        insert into public.thoughts(content, tags) values ('invalid', array[repeat('x', 25)]);
        raise exception 'Oversized tag unexpectedly accepted';
    exception when check_violation then null;
    end;
    begin
        insert into public.thoughts(content, tags) values ('invalid', array['a','b','c','d','e','f']);
        raise exception 'Too many tags unexpectedly accepted';
    exception when check_violation then null;
    end;
    begin
        insert into public.thoughts(content, user_id, tags)
            values ('forged', '22222222-2222-2222-2222-222222222222', array['rahasia']);
        raise exception 'Tag insertion must not bypass ownership';
    exception when insufficient_privilege then null;
    end;
    insert into public.thoughts(content, tags) values ('valid', array['ide baru', 'kerja-2']);
    update public.thoughts set tags = array['keluarga'] where content = 'valid';
    if not exists (select 1 from public.thoughts where content = 'valid' and tags = array['keluarga']) then
        raise exception 'Own tag updates must succeed';
    end if;
end;
$$;

select set_config('request.jwt.claim.sub', '22222222-2222-2222-2222-222222222222', true);
do $$
begin
    if public.get_thought_tags() <> '["rahasia"]'::jsonb
        or (select count(*) from public.search_thoughts('ide', null, 0, 50)) <> 1 then
        raise exception 'Second account must not see first account results/tags';
    end if;
end;
$$;

select set_config('request.jwt.claim.sub', '', true);
do $$
begin
    if public.get_thought_tags() <> '[]'::jsonb
        or exists (select 1 from public.search_thoughts()) then
        raise exception 'Missing authentication must return no results/tags';
    end if;
end;
$$;
reset role;
do $$
begin
    if has_function_privilege('anon', 'public.search_thoughts(text,text,integer,integer)', 'execute')
        or has_function_privilege('anon', 'public.get_thought_tags()', 'execute') then
        raise exception 'Anonymous search must not be granted';
    end if;
end;
$$;
rollback;
