-- Run after all migrations in a disposable database. All fixture changes roll back.
begin;
insert into auth.users(id) values
    ('11111111-1111-1111-1111-111111111111'),
    ('22222222-2222-2222-2222-222222222222');
insert into public.thoughts(user_id, content)
select '11111111-1111-1111-1111-111111111111'::uuid, 'dua kata'
from generate_series(1, 1201);
insert into public.thoughts(id, user_id, content) values
    ('aaaaaaaa-aaaa-aaaa-aaaa-aaaaaaaaaaaa', '22222222-2222-2222-2222-222222222222', 'rahasia bob');

set local role authenticated;
select set_config('request.jwt.claim.sub', '11111111-1111-1111-1111-111111111111', true);

do $$
declare s jsonb; affected integer;
begin
    if (select count(*) from public.thoughts) <> 1201 then
        raise exception 'RLS must expose only Alice rows';
    end if;
    s := public.get_dashboard_summary();
    if (s->>'totalThoughts')::int <> 1201 or (s->>'totalWords')::int <> 2402 then
        raise exception 'Summary must aggregate beyond REST row limits: %', s;
    end if;
    if jsonb_array_length(s->'recentThoughts') <> 3 or jsonb_array_length(s->'weeklyActivity') <> 7 then
        raise exception 'Unexpected summary shape: %', s;
    end if;
    update public.thoughts set content = 'stolen'
        where id = 'aaaaaaaa-aaaa-aaaa-aaaa-aaaaaaaaaaaa';
    get diagnostics affected = row_count;
    if affected <> 0 then raise exception 'Foreign update must affect zero rows'; end if;
    delete from public.thoughts where id = 'aaaaaaaa-aaaa-aaaa-aaaa-aaaaaaaaaaaa';
    get diagnostics affected = row_count;
    if affected <> 0 then raise exception 'Foreign delete must affect zero rows'; end if;

    begin
        insert into public.thoughts(content, user_id)
            values ('forged', '22222222-2222-2222-2222-222222222222');
        raise exception 'Foreign owner insert unexpectedly succeeded';
    exception when insufficient_privilege then null;
    end;

    begin
        insert into public.thoughts(content) values (E' \n\t');
        raise exception 'Whitespace content unexpectedly succeeded';
    exception when check_violation then null;
    end;
    begin
        insert into public.thoughts(content) values (repeat('x', 5001));
        raise exception 'Oversized content unexpectedly succeeded';
    exception when check_violation then null;
    end;
    begin
        update public.thoughts set user_id = '22222222-2222-2222-2222-222222222222';
        raise exception 'Owner reassignment unexpectedly succeeded';
    exception when insufficient_privilege then null;
    end;

    insert into public.thoughts(content) values ('catatan baru');
    update public.thoughts set content = 'diubah' where content = 'catatan baru';
    get diagnostics affected = row_count;
    if affected <> 1 then raise exception 'Own update should succeed'; end if;
    delete from public.thoughts where content = 'diubah';
    get diagnostics affected = row_count;
    -- Soft deletion deliberately returns zero physically deleted rows.
    if exists(select 1 from public.thoughts where content = 'diubah') then
        raise exception 'Own deletion must hide the note';
    end if;
end;
$$;

select set_config('request.jwt.claim.sub', '22222222-2222-2222-2222-222222222222', true);
do $$
begin
    if (select count(*) from public.thoughts) <> 1
        or (public.get_dashboard_summary()->>'totalThoughts')::int <> 1 then
        raise exception 'Bob must not see Alice notes or statistics';
    end if;
end;
$$;

select set_config('request.jwt.claim.sub', '', true);
do $$
begin
    if (select count(*) from public.thoughts) <> 0
        or (public.get_dashboard_summary()->>'totalThoughts')::int <> 0 then
        raise exception 'Missing authentication must return no private data';
    end if;
end;
$$;

reset role;
do $$
begin
    if has_table_privilege('anon', 'public.thoughts', 'select')
        or has_function_privilege('anon', 'public.get_dashboard_summary()', 'execute') then
        raise exception 'Anonymous access must not be granted';
    end if;
end;
$$;
rollback;
