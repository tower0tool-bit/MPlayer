# MPlayer shared popular chart

The shared chart uses Supabase's free tier and does not upload audio files.

## 1. Create the backend

1. Create a free project at https://supabase.com.
2. Open **SQL Editor** in the Supabase dashboard.
3. Open `supabase/mplayer_popular_chart.sql` from this repository, copy the whole script, paste it into SQL Editor and run it.
4. In **Project Settings → API**, copy the Project URL and the public anon/publishable key.

Never put the `service_role` secret key in the Android app or share it.

## 2. Configure the Android client

Open `app/src/main/java/app/mplayer/PopularChartRepository.kt` and replace the two empty constants:

- `SUPABASE_URL` — the Project URL.
- `SUPABASE_ANON_KEY` — the public anon/publishable key.

The public key is intended for client apps. The SQL script disables direct table access and exposes only two restricted RPC functions.

## 3. What gets shared

- Participation is off by default and is controlled by **Settings → MPlayer shared chart**.
- A play is submitted only after 30 seconds of actual playback in the current app session.
- Only track title, artist and a random installation UUID are sent.
- Audio, album artwork, file paths, local library and account information are never uploaded.
- The database counts one play per installation, track and UTC day to reduce repeat spam.
- Users can turn participation off at any time.

The device identifier is random and is not linked to a real identity. This basic anti-spam rule cannot prevent a determined attacker from generating multiple installation IDs.
