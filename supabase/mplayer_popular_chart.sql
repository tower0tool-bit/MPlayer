-- MPlayer shared popular chart (Supabase SQL Editor)
-- Run this script once in your Supabase project.

create table if not exists public.mplayer_track_plays (
    id bigint generated always as identity primary key,
    track_key text not null,
    title text not null,
    artist text not null default '',
    device_id uuid not null,
    played_on date not null default (timezone('utc', now()))::date,
    created_at timestamptz not null default now(),
    constraint mplayer_one_vote_per_device_track_day unique (device_id, track_key, played_on)
);

create index if not exists mplayer_track_plays_day_idx
    on public.mplayer_track_plays (played_on desc);

alter table public.mplayer_track_plays enable row level security;

-- No direct table access from anon/authenticated clients.
revoke all on table public.mplayer_track_plays from anon, authenticated;

create or replace function public.mplayer_record_play(
    p_title text,
    p_artist text,
    p_device_id uuid
)
returns boolean
language plpgsql
security definer
set search_path = public
as $$
declare
    clean_title text := left(trim(coalesce(p_title, '')), 160);
    clean_artist text := left(trim(coalesce(p_artist, '')), 160);
    normalized_key text;
begin
    if clean_title = '' or p_device_id is null then
        return false;
    end if;

    normalized_key := md5(lower(clean_title) || '|' || lower(clean_artist));

    insert into public.mplayer_track_plays
        (track_key, title, artist, device_id, played_on)
    values
        (normalized_key, clean_title, clean_artist, p_device_id, (timezone('utc', now()))::date)
    on conflict (device_id, track_key, played_on) do nothing;

    return found;
end;
$$;

create or replace function public.mplayer_popular_chart(
    p_period text default 'all',
    p_limit integer default 50
)
returns table (
    track_key text,
    title text,
    artist text,
    plays bigint
)
language sql
stable
security definer
set search_path = public
as $$
    select
        p.track_key,
        (array_agg(p.title order by p.created_at desc))[1] as title,
        (array_agg(p.artist order by p.created_at desc))[1] as artist,
        count(*)::bigint as plays
    from public.mplayer_track_plays p
    where
        p_period = 'all'
        or (p_period = 'week' and p.played_on >= (timezone('utc', now()))::date - 7)
        or (p_period = 'month' and p.played_on >= (timezone('utc', now()))::date - 30)
    group by p.track_key
    order by plays desc, title asc
    limit least(greatest(coalesce(p_limit, 50), 1), 100);
$$;

revoke all on function public.mplayer_record_play(text, text, uuid) from public;
revoke all on function public.mplayer_popular_chart(text, integer) from public;
grant execute on function public.mplayer_record_play(text, text, uuid) to anon, authenticated;
grant execute on function public.mplayer_popular_chart(text, integer) to anon, authenticated;
