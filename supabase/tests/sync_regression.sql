begin;
insert into auth.users(id) values
('11111111-1111-1111-1111-111111111111'),('22222222-2222-2222-2222-222222222222');
set local role authenticated;
select set_config('request.jwt.claim.sub','11111111-1111-1111-1111-111111111111',true);
do $$
declare a uuid := '11111111-1111-1111-1111-111111111111';
    b uuid := '22222222-2222-2222-2222-222222222222';
    v_note_id uuid := '33333333-3333-3333-3333-333333333333';
    op uuid := '44444444-4444-4444-4444-444444444444';
    r jsonb; repeated jsonb;
begin
    r := public.sync_thought(a,op,v_note_id,0,false,'original',array['ide'],'good',now());
    if (r->>'conflict')::boolean or (r->'remote'->>'server_version')::int <> 1 then
        raise exception 'First push must create version one';
    end if;
    repeated := public.sync_thought(a,op,v_note_id,0,false,'retry must not overwrite',array['ide'],'low',now());
    if repeated <> r then raise exception 'Retry must return its receipt'; end if;
    if (select count(*) from public.thoughts) <> 1 then raise exception 'Duplicate insert'; end if;
    update public.thoughts set content='another device' where thoughts.id=v_note_id;
    r := public.sync_thought(a,gen_random_uuid(),v_note_id,1,false,'offline writing','{}',null,now());
    if not (r->>'conflict')::boolean or r->'remote'->>'content' <> 'another device' then
        raise exception 'Concurrent edits must produce conflict without overwrite';
    end if;
    r := public.sync_thought(a,gen_random_uuid(),v_note_id,2,true,'another device','{}',null,now());
    if r->'remote'->>'deleted_at' is null then raise exception 'Delete must create tombstone'; end if;
    if exists(select 1 from public.thoughts) then raise exception 'Deleted note exposed to old clients'; end if;
    if not exists(select 1 from public.pull_thoughts(a) where deleted_at is not null) then
        raise exception 'Sync must receive tombstone';
    end if;
    begin
        perform public.sync_thought(null,gen_random_uuid(),v_note_id,3,false,'null owner','{}',null,now());
        raise exception 'Null owner accepted';
    exception when insufficient_privilege then null; end;
    begin
        perform public.pull_thoughts(null);
        raise exception 'Null reader accepted';
    exception when insufficient_privilege then null; end;
    begin
        perform public.pull_thoughts(b);
        raise exception 'Wrong account accepted';
    exception when insufficient_privilege then null; end;
    begin
        perform public.sync_thought(b,gen_random_uuid(),v_note_id,3,false,'wrong account','{}',null,now());
        raise exception 'Wrong writer accepted';
    exception when insufficient_privilege then null; end;
end;
$$;
reset role;
do $$
begin
    if (select count(*) from public.thought_sync_receipts) <> 3 then
        raise exception 'Receipts must include creation, conflict, and delete only';
    end if;
    if has_function_privilege('anon','public.pull_thoughts(uuid,uuid)','execute') then
        raise exception 'Anonymous sync exposed';
    end if;
    delete from auth.users where id='11111111-1111-1111-1111-111111111111';
    if exists(select 1 from public.thoughts where user_id='11111111-1111-1111-1111-111111111111')
        or exists(select 1 from public.thought_sync_receipts where user_id='11111111-1111-1111-1111-111111111111') then
        raise exception 'Account removal must cascade through notes and receipts';
    end if;
end;
$$;
rollback;
