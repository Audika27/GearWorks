-- Private cloud backup. Values are client-authored and MUST NOT feed ranked
-- leaderboards, competitive economy or trusted AFK rewards.
begin;

create table public.player_cloud_saves (
    player_id uuid primary key references auth.users(id) on delete cascade,
    revision bigint not null default 1 check (revision > 0),
    snapshot jsonb not null check (jsonb_typeof(snapshot) = 'object'),
    updated_at timestamptz not null default now()
);

alter table public.player_cloud_saves enable row level security;
revoke all on public.player_cloud_saves from public, anon, authenticated;
grant select on public.player_cloud_saves to authenticated;
create policy "players read only their own cloud save"
    on public.player_cloud_saves for select to authenticated
    using ((select auth.uid()) = player_id);

-- Create with expected revision 0; update only the exact revision last read.
-- Two devices cannot silently overwrite one another. Clients must resolve a
-- revision conflict by explicitly choosing which save to keep.
create function public.write_player_cloud_save(p_snapshot jsonb, p_expected_revision bigint)
returns table (revision bigint, updated_at timestamptz)
language plpgsql
security definer
set search_path = ''
as $$
declare
    current_player uuid := auth.uid();
begin
    if current_player is null then
        raise exception 'Authentication required' using errcode = '42501';
    end if;
    if p_snapshot is null or jsonb_typeof(p_snapshot) <> 'object'
       or pg_column_size(p_snapshot) > 262144 then
        raise exception 'Invalid or oversized save' using errcode = '22023';
    end if;
    if p_expected_revision is null or p_expected_revision < 0 then
        raise exception 'Invalid save revision' using errcode = '22023';
    end if;

    if p_expected_revision = 0 then
        return query
            insert into public.player_cloud_saves as saved (player_id, snapshot)
            values (current_player, p_snapshot)
            on conflict (player_id) do nothing
            returning saved.revision, saved.updated_at;
    else
        return query
            update public.player_cloud_saves as saved
            set snapshot = p_snapshot, revision = saved.revision + 1, updated_at = now()
            where saved.player_id = current_player and saved.revision = p_expected_revision
            returning saved.revision, saved.updated_at;
    end if;
    if not found then
        raise exception 'Save conflict: retrieve the latest revision before resolving'
            using errcode = 'P0001';
    end if;
end;
$$;
revoke all on function public.write_player_cloud_save(jsonb, bigint) from public, anon;
grant execute on function public.write_player_cloud_save(jsonb, bigint) to authenticated;
commit;
