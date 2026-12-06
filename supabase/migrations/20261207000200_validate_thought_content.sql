-- Enforce validation on all new inserts/updates, including requests outside the app.
-- Existing invalid notes are preserved for manual correction, never deleted or truncated.
begin;

alter table public.thoughts
    add constraint thoughts_content_valid
    check (
        char_length(content) between 1 and 5000
        and content ~ '[^[:space:]]'
    ) not valid;

do $$
begin
    if not exists (
        select 1 from public.thoughts
        where char_length(content) not between 1 and 5000
           or content !~ '[^[:space:]]'
    ) then
        alter table public.thoughts validate constraint thoughts_content_valid;
    end if;
end;
$$;

commit;
