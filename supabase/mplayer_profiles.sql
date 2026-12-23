-- MPlayer public user profiles. Run once in Supabase SQL Editor.
create table if not exists public.mplayer_profiles (
    id uuid primary key references auth.users(id) on delete cascade,
    display_name text not null check (char_length(display_name) between 1 and 40),
    username text not null unique check (username ~ '^[a-z0-9_]{3,24}$'),
    bio text not null default '' check (char_length(bio) <= 160),
    avatar_url text not null default '' check (avatar_url = '' or avatar_url like 'https://%'),
    created_at timestamptz not null default now(),
    updated_at timestamptz not null default now()
);
alter table public.mplayer_profiles enable row level security;
revoke all on public.mplayer_profiles from anon, authenticated;
grant select on public.mplayer_profiles to anon, authenticated;
grant insert, update on public.mplayer_profiles to authenticated;
drop policy if exists "Profiles are publicly readable" on public.mplayer_profiles;
create policy "Profiles are publicly readable" on public.mplayer_profiles
    for select to anon, authenticated using (true);
drop policy if exists "Users create own profile" on public.mplayer_profiles;
create policy "Users create own profile" on public.mplayer_profiles
    for insert to authenticated with check (auth.uid() = id);
drop policy if exists "Users update own profile" on public.mplayer_profiles;
create policy "Users update own profile" on public.mplayer_profiles
    for update to authenticated using (auth.uid() = id) with check (auth.uid() = id);
