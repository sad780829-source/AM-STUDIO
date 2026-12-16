-- =============================================================================
-- AM STUDIO - Supabase PostgreSQL Schema, Row Level Security (RLS) & Storage
-- Run this complete script in your Supabase Dashboard -> SQL Editor.
-- =============================================================================

create extension if not exists "pgcrypto";

-- -----------------------------------------------------------------------------
-- 1. PROFILES
-- -----------------------------------------------------------------------------
create table if not exists public.profiles (
    id uuid primary key references auth.users(id) on delete cascade,
    handle text unique not null check (char_length(handle) between 2 and 40),
    display_name text not null check (char_length(display_name) between 1 and 80),
    bio text not null default '' check (char_length(bio) <= 300),
    avatar_url text,
    is_verified boolean not null default false,
    is_private boolean not null default false,
    is_suspended boolean not null default false,
    role text not null default 'CREATOR' check (role in ('CREATOR', 'MODERATOR', 'ADMIN')),
    last_seen_at timestamptz not null default now(),
    created_at timestamptz not null default now(),
    updated_at timestamptz not null default now()
);

alter table public.profiles add column if not exists last_seen_at timestamptz not null default now();

-- Auto-create a default profile row whenever a new auth.users row is inserted
create or replace function public.handle_new_auth_user()
returns trigger
language plpgsql
security definer
set search_path = public
as $$
declare
    raw_handle text;
    raw_name text;
begin
    raw_name := coalesce(nullif(trim(new.raw_user_meta_data ->> 'display_name'), ''), split_part(coalesce(new.email, 'creator'), '@', 1));
    raw_handle := coalesce(
        nullif(trim(new.raw_user_meta_data ->> 'handle'), ''),
        '@' || lower(regexp_replace(raw_name, '[^a-zA-Z0-9._]', '', 'g')) || '_' || substr(new.id::text, 1, 4)
    );
    if left(raw_handle, 1) <> '@' then
        raw_handle := '@' || raw_handle;
    end if;

    insert into public.profiles (id, handle, display_name, bio, avatar_url)
    values (
        new.id,
        raw_handle,
        raw_name,
        coalesce(new.raw_user_meta_data ->> 'bio', 'AM Studio Creator'),
        new.raw_user_meta_data ->> 'avatar_url'
    )
    on conflict (id) do nothing;

    return new;
end;
$$;

drop trigger if exists on_auth_user_created on auth.users;
create trigger on_auth_user_created
    after insert on auth.users
    for each row execute function public.handle_new_auth_user();

-- Prevent authenticated users from escalating privileges; only ADMIN can change role/verified, and only MODERATOR/ADMIN can suspend non-admins
create or replace function public.prevent_profile_privilege_escalation()
returns trigger
language plpgsql
security definer
set search_path = public
as $$
begin
    if auth.uid() is not null then
        if not public.is_admin_only() then
            new.role := old.role;
            new.is_verified := old.is_verified;
        end if;
        if not public.is_moderator_or_admin() or (old.role = 'ADMIN' and not public.is_admin_only()) then
            new.is_suspended := old.is_suspended;
        end if;
    end if;
    new.updated_at := now();
    return new;
end;
$$;

drop trigger if exists trg_profiles_protect_privileges on public.profiles;
create trigger trg_profiles_protect_privileges
    before update on public.profiles
    for each row execute function public.prevent_profile_privilege_escalation();

-- -----------------------------------------------------------------------------
-- 2. FOLLOWS & BLOCKS
-- -----------------------------------------------------------------------------
create table if not exists public.follows (
    follower_id uuid not null references public.profiles(id) on delete cascade,
    following_id uuid not null references public.profiles(id) on delete cascade,
    created_at timestamptz not null default now(),
    primary key (follower_id, following_id),
    check (follower_id <> following_id)
);

create table if not exists public.blocked_users (
    blocker_id uuid not null references public.profiles(id) on delete cascade,
    blocked_id uuid not null references public.profiles(id) on delete cascade,
    created_at timestamptz not null default now(),
    primary key (blocker_id, blocked_id),
    check (blocker_id <> blocked_id)
);

-- -----------------------------------------------------------------------------
-- 3. POSTS, LIKES & COMMENTS
-- -----------------------------------------------------------------------------
create table if not exists public.posts (
    id uuid primary key default gen_random_uuid(),
    author_id uuid not null references public.profiles(id) on delete cascade,
    caption text not null default '' check (char_length(caption) <= 1000),
    tags text[] not null default '{}',
    media_url text,
    is_video boolean not null default true,
    duration_sec integer not null default 15,
    music_track_id text not null default 'trk_1',
    music_title text not null default 'Midnight Asphalt (35mm Mix) • Elena Vance',
    template_name text,
    filter_style text not null default '35mm Noir',
    status text not null default 'PUBLISHED' check (status in ('PUBLISHED', 'FLAGGED', 'REMOVED')),
    shares_count integer not null default 0,
    created_at timestamptz not null default now()
);

create table if not exists public.post_likes (
    post_id uuid not null references public.posts(id) on delete cascade,
    user_id uuid not null references public.profiles(id) on delete cascade,
    created_at timestamptz not null default now(),
    primary key (post_id, user_id)
);

create table if not exists public.post_comments (
    id uuid primary key default gen_random_uuid(),
    post_id uuid not null references public.posts(id) on delete cascade,
    user_id uuid not null references public.profiles(id) on delete cascade,
    body text not null check (char_length(body) between 1 and 500),
    created_at timestamptz not null default now()
);

-- -----------------------------------------------------------------------------
-- 4. STORIES (24-HOUR EXPIRY)
-- -----------------------------------------------------------------------------
create table if not exists public.stories (
    id uuid primary key default gen_random_uuid(),
    user_id uuid not null references public.profiles(id) on delete cascade,
    media_url text,
    is_video boolean not null default false,
    caption text not null default '' check (char_length(caption) <= 280),
    created_at timestamptz not null default now(),
    expires_at timestamptz not null default (now() + interval '24 hours')
);

create table if not exists public.story_views (
    story_id uuid not null references public.stories(id) on delete cascade,
    viewer_id uuid not null references public.profiles(id) on delete cascade,
    viewed_at timestamptz not null default now(),
    primary key (story_id, viewer_id)
);

create table if not exists public.story_reactions (
    id uuid primary key default gen_random_uuid(),
    story_id uuid not null references public.stories(id) on delete cascade,
    user_id uuid not null references public.profiles(id) on delete cascade,
    emoji text not null check (char_length(emoji) between 1 and 16),
    created_at timestamptz not null default now(),
    unique (story_id, user_id, emoji)
);

-- -----------------------------------------------------------------------------
-- 5. REALTIME PRIVATE & GROUP MESSAGING
-- -----------------------------------------------------------------------------
create table if not exists public.conversations (
    id uuid primary key default gen_random_uuid(),
    title text not null check (char_length(title) between 1 and 120),
    is_group boolean not null default false,
    created_by uuid not null references public.profiles(id) on delete cascade,
    created_at timestamptz not null default now()
);

create table if not exists public.conversation_participants (
    conversation_id uuid not null references public.conversations(id) on delete cascade,
    user_id uuid not null references public.profiles(id) on delete cascade,
    joined_at timestamptz not null default now(),
    last_read_at timestamptz not null default now(),
    primary key (conversation_id, user_id)
);

alter table public.conversation_participants add column if not exists last_read_at timestamptz not null default now();

create table if not exists public.messages (
    id uuid primary key default gen_random_uuid(),
    conversation_id uuid not null references public.conversations(id) on delete cascade,
    sender_id uuid not null references public.profiles(id) on delete cascade,
    body text not null check (char_length(body) between 1 and 2000),
    is_voice boolean not null default false,
    voice_duration_sec integer not null default 0,
    media_url text,
    media_type text not null default 'text' check (media_type in ('text', 'voice', 'image', 'video')),
    created_at timestamptz not null default now()
);

alter table public.messages add column if not exists media_url text;
alter table public.messages add column if not exists media_type text not null default 'text';
alter table public.messages drop constraint if exists messages_media_type_check;
alter table public.messages add constraint messages_media_type_check check (media_type in ('text', 'voice', 'image', 'video'));
create index if not exists messages_conv_created_idx on public.messages (conversation_id, created_at desc);

-- -----------------------------------------------------------------------------
-- 5B. PRIVATE 1-TO-1 VOICE & VIDEO CALL SIGNALING (WEBRTC)
-- -----------------------------------------------------------------------------
create table if not exists public.call_sessions (
    id uuid primary key default gen_random_uuid(),
    caller_id uuid not null references public.profiles(id) on delete cascade,
    callee_id uuid not null references public.profiles(id) on delete cascade,
    is_video boolean not null default false,
    status text not null default 'RINGING' check (status in ('RINGING', 'ACCEPTED', 'REJECTED', 'MISSED', 'ENDED')),
    offer_sdp text,
    answer_sdp text,
    started_at timestamptz,
    ended_at timestamptz,
    duration_sec integer not null default 0,
    created_at timestamptz not null default now(),
    check (caller_id <> callee_id)
);

create table if not exists public.call_signals (
    id uuid primary key default gen_random_uuid(),
    call_id uuid not null references public.call_sessions(id) on delete cascade,
    sender_id uuid not null references public.profiles(id) on delete cascade,
    recipient_id uuid not null references public.profiles(id) on delete cascade,
    signal_type text not null check (signal_type in ('ICE_CANDIDATE', 'RENEGOTIATE', 'HANGUP')),
    payload jsonb not null default '{}'::jsonb,
    created_at timestamptz not null default now()
);

-- -----------------------------------------------------------------------------
-- 5C. MUSIC PLATFORM (CREATOR TRACKS, FAVORITES, RECENTLY PLAYED, PLAYLISTS)
-- -----------------------------------------------------------------------------
create table if not exists public.music_tracks (
    id uuid primary key default gen_random_uuid(),
    uploader_id uuid not null references public.profiles(id) on delete cascade,
    title text not null check (char_length(trim(title)) between 2 and 100),
    artist_name text not null check (char_length(trim(artist_name)) between 1 and 80),
    album_name text not null default 'Singles' check (char_length(trim(album_name)) between 1 and 80),
    category text not null default 'Electronic' check (char_length(trim(category)) between 2 and 40),
    description text not null default '' check (char_length(description) <= 500),
    bpm integer not null default 110 check (bpm between 40 and 240),
    duration_sec integer not null default 30 check (duration_sec between 1 and 3600),
    audio_url text not null check (char_length(trim(audio_url)) > 0),
    artwork_url text,
    audio_storage_path text,
    artwork_storage_path text,
    license_type text not null default 'ORIGINAL' check (license_type in ('ORIGINAL', 'PUBLIC_DOMAIN', 'CC_LICENSED')),
    is_rights_confirmed boolean not null default false check (is_rights_confirmed = true),
    plays_count integer not null default 0 check (plays_count >= 0),
    release_year integer not null default 2026 check (release_year between 1900 and 2100),
    lyrics text not null default '' check (char_length(lyrics) <= 4000),
    created_at timestamptz not null default now(),
    updated_at timestamptz not null default now()
);

alter table public.music_tracks add column if not exists lyrics text not null default '';

create table if not exists public.music_favorites (
    user_id uuid not null references public.profiles(id) on delete cascade,
    track_id text not null check (char_length(trim(track_id)) between 1 and 80),
    created_at timestamptz not null default now(),
    primary key (user_id, track_id)
);

create table if not exists public.music_recently_played (
    id uuid primary key default gen_random_uuid(),
    user_id uuid not null references public.profiles(id) on delete cascade,
    track_id text not null check (char_length(trim(track_id)) between 1 and 80),
    played_at timestamptz not null default now()
);

create table if not exists public.music_playlists (
    id uuid primary key default gen_random_uuid(),
    owner_id uuid not null references public.profiles(id) on delete cascade,
    title text not null check (char_length(trim(title)) between 1 and 80),
    description text not null default '' check (char_length(description) <= 300),
    artwork_url text,
    is_public boolean not null default false,
    created_at timestamptz not null default now()
);

create table if not exists public.music_playlist_tracks (
    playlist_id uuid not null references public.music_playlists(id) on delete cascade,
    track_id text not null check (char_length(trim(track_id)) between 1 and 80),
    position integer not null default 0,
    added_at timestamptz not null default now(),
    primary key (playlist_id, track_id)
);

-- -----------------------------------------------------------------------------
-- 5D. USER SETTINGS & PREFERENCES
-- -----------------------------------------------------------------------------
create table if not exists public.user_settings (
    user_id uuid primary key references public.profiles(id) on delete cascade,
    dark_theme boolean not null default true,
    default_playback_speed double precision not null default 1.0 check (default_playback_speed between 0.75 and 1.5),
    autoplay_next boolean not null default true,
    high_quality_audio boolean not null default true,
    save_listening_history boolean not null default true,
    show_online_status boolean not null default true,
    notify_likes_comments boolean not null default true,
    notify_followers boolean not null default true,
    notify_messages_calls boolean not null default true,
    updated_at timestamptz not null default now()
);

-- -----------------------------------------------------------------------------
-- 6. MODERATION REPORTS
-- -----------------------------------------------------------------------------
create table if not exists public.reports (
    id uuid primary key default gen_random_uuid(),
    reporter_id uuid not null references public.profiles(id) on delete cascade,
    target_type text not null check (target_type in ('POST', 'USER', 'MESSAGE', 'LIVE_STREAM', 'MUSIC')),
    target_id text not null,
    target_label text not null,
    reason text not null check (char_length(reason) between 1 and 500),
    status text not null default 'PENDING' check (status in ('PENDING', 'RESOLVED', 'DISMISSED')),
    created_at timestamptz not null default now()
);

alter table public.reports drop constraint if exists reports_target_type_check;
alter table public.reports add constraint reports_target_type_check check (target_type in ('POST', 'USER', 'MESSAGE', 'LIVE_STREAM', 'MUSIC'));

-- -----------------------------------------------------------------------------
-- 7. SECURITY HELPER FUNCTIONS
-- -----------------------------------------------------------------------------
create or replace function public.is_conversation_member(conv_id uuid)
returns boolean
language sql
security definer
set search_path = public
stable
as $$
    select exists (
        select 1
        from public.conversation_participants
        where conversation_id = conv_id
          and user_id = auth.uid()
    );
$$;

create or replace function public.is_moderator_or_admin()
returns boolean
language sql
security definer
set search_path = public
stable
as $$
    select exists (
        select 1
        from public.profiles
        where id = auth.uid()
          and role in ('MODERATOR', 'ADMIN')
    );
$$;

create or replace function public.is_admin_only()
returns boolean
language sql
security definer
set search_path = public
stable
as $$
    select exists (
        select 1
        from public.profiles
        where id = auth.uid()
          and role = 'ADMIN'
    );
$$;

create or replace function public.is_call_participant(target_call_id uuid)
returns boolean
language sql
security definer
set search_path = public
stable
as $$
    select exists (
        select 1
        from public.call_sessions
        where id = target_call_id
          and (caller_id = auth.uid() or callee_id = auth.uid())
    );
$$;

create or replace function public.create_direct_conversation(peer_id uuid, conv_title text)
returns uuid
language plpgsql
security definer
set search_path = public
as $$
declare
    me uuid := auth.uid();
    existing_id uuid;
    new_id uuid;
begin
    if me is null then
        raise exception 'Authentication required';
    end if;
    if peer_id = me then
        raise exception 'Cannot open direct chat with yourself';
    end if;

    select cp1.conversation_id into existing_id
    from public.conversation_participants cp1
    join public.conversation_participants cp2 on cp1.conversation_id = cp2.conversation_id
    join public.conversations c on c.id = cp1.conversation_id
    where c.is_group = false
      and cp1.user_id = me
      and cp2.user_id = peer_id
    limit 1;

    if existing_id is not null then
        return existing_id;
    end if;

    insert into public.conversations (title, is_group, created_by)
    values (coalesce(nullif(trim(conv_title), ''), 'Direct Message'), false, me)
    returning id into new_id;

    insert into public.conversation_participants (conversation_id, user_id)
    values (new_id, me), (new_id, peer_id);

    return new_id;
end;
$$;

create or replace function public.increment_post_share(target_post_id uuid)
returns integer
language plpgsql
security definer
set search_path = public
as $$
declare
    updated_count integer;
begin
    if auth.uid() is null then
        raise exception 'Authentication required';
    end if;

    update public.posts
    set shares_count = shares_count + 1
    where id = target_post_id
      and status <> 'REMOVED'
    returning shares_count into updated_count;

    return coalesce(updated_count, 0);
end;
$$;

revoke all on function public.increment_post_share(uuid) from public;
grant execute on function public.increment_post_share(uuid) to authenticated;

create or replace function public.increment_music_play(target_track_id uuid)
returns integer
language plpgsql
security definer
set search_path = public
as $$
declare
    updated_count integer;
begin
    if auth.uid() is null then
        raise exception 'Authentication required';
    end if;

    update public.music_tracks
    set plays_count = plays_count + 1
    where id = target_track_id
    returning plays_count into updated_count;

    return coalesce(updated_count, 0);
end;
$$;

revoke all on function public.increment_music_play(uuid) from public;
grant execute on function public.increment_music_play(uuid) to authenticated;

-- -----------------------------------------------------------------------------
-- 8. ROW LEVEL SECURITY (RLS) POLICIES
-- -----------------------------------------------------------------------------
alter table public.profiles enable row level security;
alter table public.follows enable row level security;
alter table public.blocked_users enable row level security;
alter table public.posts enable row level security;
alter table public.post_likes enable row level security;
alter table public.post_comments enable row level security;
alter table public.stories enable row level security;
alter table public.story_views enable row level security;
alter table public.story_reactions enable row level security;
alter table public.conversations enable row level security;
alter table public.conversation_participants enable row level security;
alter table public.messages enable row level security;
alter table public.call_sessions enable row level security;
alter table public.call_signals enable row level security;
alter table public.music_tracks enable row level security;
alter table public.music_favorites enable row level security;
alter table public.music_recently_played enable row level security;
alter table public.music_playlists enable row level security;
alter table public.music_playlist_tracks enable row level security;
alter table public.user_settings enable row level security;
alter table public.reports enable row level security;

-- Profiles
drop policy if exists "profiles_select_authenticated" on public.profiles;
create policy "profiles_select_authenticated" on public.profiles
    for select to authenticated
    using (
        id = auth.uid()
        or public.is_moderator_or_admin()
        or (
            not is_suspended
            and not exists (
                select 1 from public.blocked_users b
                where (b.blocker_id = auth.uid() and b.blocked_id = profiles.id)
                   or (b.blocker_id = profiles.id and b.blocked_id = auth.uid())
            )
        )
    );

drop policy if exists "profiles_insert_own" on public.profiles;
create policy "profiles_insert_own" on public.profiles
    for insert to authenticated
    with check (auth.uid() = id and role = 'CREATOR' and is_verified = false);

drop policy if exists "profiles_update_own" on public.profiles;
create policy "profiles_update_own" on public.profiles
    for update to authenticated
    using (auth.uid() = id)
    with check (auth.uid() = id);

drop policy if exists "profiles_update_mod_or_admin" on public.profiles;
create policy "profiles_update_mod_or_admin" on public.profiles
    for update to authenticated
    using (public.is_moderator_or_admin())
    with check (public.is_moderator_or_admin());

-- Follows
drop policy if exists "follows_select_all" on public.follows;
create policy "follows_select_all" on public.follows
    for select to authenticated using (true);

drop policy if exists "follows_insert_own" on public.follows;
create policy "follows_insert_own" on public.follows
    for insert to authenticated with check (auth.uid() = follower_id);

drop policy if exists "follows_delete_own" on public.follows;
create policy "follows_delete_own" on public.follows
    for delete to authenticated using (auth.uid() = follower_id);

-- Blocked Users
drop policy if exists "blocked_select_own" on public.blocked_users;
create policy "blocked_select_own" on public.blocked_users
    for select to authenticated using (auth.uid() = blocker_id);

drop policy if exists "blocked_insert_own" on public.blocked_users;
create policy "blocked_insert_own" on public.blocked_users
    for insert to authenticated with check (auth.uid() = blocker_id);

drop policy if exists "blocked_delete_own" on public.blocked_users;
create policy "blocked_delete_own" on public.blocked_users
    for delete to authenticated using (auth.uid() = blocker_id);

-- Posts
drop policy if exists "posts_select_visible" on public.posts;
create policy "posts_select_visible" on public.posts
    for select to authenticated
    using (
        status <> 'REMOVED'
        and not exists (
            select 1 from public.blocked_users b
            where (b.blocker_id = auth.uid() and b.blocked_id = posts.author_id)
               or (b.blocker_id = posts.author_id and b.blocked_id = auth.uid())
        )
        and (
            author_id = auth.uid()
            or not exists (select 1 from public.profiles p where p.id = posts.author_id and p.is_private = true)
            or exists (select 1 from public.follows f where f.follower_id = auth.uid() and f.following_id = posts.author_id)
        )
    );

drop policy if exists "posts_insert_own" on public.posts;
create policy "posts_insert_own" on public.posts
    for insert to authenticated
    with check (auth.uid() = author_id);

drop policy if exists "posts_update_own_or_mod" on public.posts;
create policy "posts_update_own_or_mod" on public.posts
    for update to authenticated
    using (auth.uid() = author_id or public.is_moderator_or_admin())
    with check (auth.uid() = author_id or public.is_moderator_or_admin());

drop policy if exists "posts_delete_own" on public.posts;
create policy "posts_delete_own" on public.posts
    for delete to authenticated
    using (auth.uid() = author_id);

-- Post Likes
drop policy if exists "likes_select_all" on public.post_likes;
create policy "likes_select_all" on public.post_likes
    for select to authenticated using (true);

drop policy if exists "likes_insert_own" on public.post_likes;
create policy "likes_insert_own" on public.post_likes
    for insert to authenticated with check (auth.uid() = user_id);

drop policy if exists "likes_delete_own" on public.post_likes;
create policy "likes_delete_own" on public.post_likes
    for delete to authenticated using (auth.uid() = user_id);

-- Post Comments
drop policy if exists "comments_select_all" on public.post_comments;
create policy "comments_select_all" on public.post_comments
    for select to authenticated using (true);

drop policy if exists "comments_insert_own" on public.post_comments;
create policy "comments_insert_own" on public.post_comments
    for insert to authenticated with check (auth.uid() = user_id);

drop policy if exists "comments_delete_own" on public.post_comments;
create policy "comments_delete_own" on public.post_comments
    for delete to authenticated using (auth.uid() = user_id);

-- Stories (24h active filter enforced at DB policy level!)
drop policy if exists "stories_select_active" on public.stories;
create policy "stories_select_active" on public.stories
    for select to authenticated
    using (
        expires_at > now()
        and not exists (
            select 1 from public.blocked_users b
            where (b.blocker_id = auth.uid() and b.blocked_id = stories.user_id)
               or (b.blocker_id = stories.user_id and b.blocked_id = auth.uid())
        )
    );

drop policy if exists "stories_insert_own" on public.stories;
create policy "stories_insert_own" on public.stories
    for insert to authenticated with check (auth.uid() = user_id);

drop policy if exists "stories_delete_own" on public.stories;
create policy "stories_delete_own" on public.stories
    for delete to authenticated using (auth.uid() = user_id);

-- Story Views (viewer can read own view; story author can read full viewer list)
drop policy if exists "story_views_select_owner_or_self" on public.story_views;
create policy "story_views_select_owner_or_self" on public.story_views
    for select to authenticated
    using (
        viewer_id = auth.uid()
        or exists (
            select 1 from public.stories s
            where s.id = story_views.story_id and s.user_id = auth.uid()
        )
    );

drop policy if exists "story_views_insert_self" on public.story_views;
create policy "story_views_insert_self" on public.story_views
    for insert to authenticated
    with check (
        auth.uid() = viewer_id
        and exists (
            select 1 from public.stories s
            where s.id = story_views.story_id and s.expires_at > now()
        )
    );

-- Story Reactions
drop policy if exists "story_reactions_select_visible" on public.story_reactions;
create policy "story_reactions_select_visible" on public.story_reactions
    for select to authenticated
    using (
        exists (
            select 1 from public.stories s
            where s.id = story_reactions.story_id
              and s.expires_at > now()
              and not exists (
                  select 1 from public.blocked_users b
                  where (b.blocker_id = auth.uid() and b.blocked_id = s.user_id)
                     or (b.blocker_id = s.user_id and b.blocked_id = auth.uid())
              )
        )
    );

drop policy if exists "story_reactions_insert_own" on public.story_reactions;
create policy "story_reactions_insert_own" on public.story_reactions
    for insert to authenticated
    with check (
        auth.uid() = user_id
        and exists (
            select 1 from public.stories s
            where s.id = story_reactions.story_id and s.expires_at > now()
        )
    );

drop policy if exists "story_reactions_delete_own" on public.story_reactions;
create policy "story_reactions_delete_own" on public.story_reactions
    for delete to authenticated
    using (auth.uid() = user_id);

-- Conversations & Participants & Messages
drop policy if exists "conversations_select_member" on public.conversations;
create policy "conversations_select_member" on public.conversations
    for select to authenticated
    using (public.is_conversation_member(id) or created_by = auth.uid());

drop policy if exists "conversations_insert_creator" on public.conversations;
create policy "conversations_insert_creator" on public.conversations
    for insert to authenticated
    with check (auth.uid() = created_by);

drop policy if exists "participants_select_member" on public.conversation_participants;
create policy "participants_select_member" on public.conversation_participants
    for select to authenticated
    using (public.is_conversation_member(conversation_id));

drop policy if exists "participants_insert_creator" on public.conversation_participants;
create policy "participants_insert_creator" on public.conversation_participants
    for insert to authenticated
    with check (
        user_id = auth.uid()
        or exists (
            select 1 from public.conversations c
            where c.id = conversation_id and c.created_by = auth.uid()
        )
    );

drop policy if exists "participants_update_own_read" on public.conversation_participants;
create policy "participants_update_own_read" on public.conversation_participants
    for update to authenticated
    using (auth.uid() = user_id)
    with check (auth.uid() = user_id);

drop policy if exists "messages_select_member" on public.messages;
create policy "messages_select_member" on public.messages
    for select to authenticated
    using (public.is_conversation_member(conversation_id));

drop policy if exists "messages_insert_member" on public.messages;
create policy "messages_insert_member" on public.messages
    for insert to authenticated
    with check (
        auth.uid() = sender_id
        and public.is_conversation_member(conversation_id)
    );

drop policy if exists "messages_delete_own" on public.messages;
create policy "messages_delete_own" on public.messages
    for delete to authenticated
    using (
        auth.uid() = sender_id
        and public.is_conversation_member(conversation_id)
    );

-- Private 1-to-1 WebRTC Call Sessions & Signaling
drop policy if exists "call_sessions_select_participant" on public.call_sessions;
create policy "call_sessions_select_participant" on public.call_sessions
    for select to authenticated
    using (auth.uid() = caller_id or auth.uid() = callee_id);

drop policy if exists "call_sessions_insert_caller" on public.call_sessions;
create policy "call_sessions_insert_caller" on public.call_sessions
    for insert to authenticated
    with check (
        auth.uid() = caller_id
        and caller_id <> callee_id
        and not exists (
            select 1 from public.blocked_users b
            where (b.blocker_id = callee_id and b.blocked_id = caller_id)
               or (b.blocker_id = caller_id and b.blocked_id = callee_id)
        )
    );

drop policy if exists "call_sessions_update_participant" on public.call_sessions;
create policy "call_sessions_update_participant" on public.call_sessions
    for update to authenticated
    using (auth.uid() = caller_id or auth.uid() = callee_id)
    with check (auth.uid() = caller_id or auth.uid() = callee_id);

drop policy if exists "call_signals_select_participant" on public.call_signals;
create policy "call_signals_select_participant" on public.call_signals
    for select to authenticated
    using (
        (auth.uid() = sender_id or auth.uid() = recipient_id)
        and public.is_call_participant(call_id)
    );

drop policy if exists "call_signals_insert_participant" on public.call_signals;
create policy "call_signals_insert_participant" on public.call_signals
    for insert to authenticated
    with check (
        auth.uid() = sender_id
        and sender_id <> recipient_id
        and public.is_call_participant(call_id)
    );

-- Music Platform RLS Policies
drop policy if exists "music_tracks_select_authenticated" on public.music_tracks;
create policy "music_tracks_select_authenticated" on public.music_tracks
    for select to authenticated
    using (
        not exists (
            select 1 from public.blocked_users b
            where (b.blocker_id = auth.uid() and b.blocked_id = music_tracks.uploader_id)
               or (b.blocker_id = music_tracks.uploader_id and b.blocked_id = auth.uid())
        )
    );

drop policy if exists "music_tracks_insert_own" on public.music_tracks;
create policy "music_tracks_insert_own" on public.music_tracks
    for insert to authenticated
    with check (
        auth.uid() = uploader_id
        and is_rights_confirmed = true
    );

drop policy if exists "music_tracks_update_own" on public.music_tracks;
create policy "music_tracks_update_own" on public.music_tracks
    for update to authenticated
    using (auth.uid() = uploader_id)
    with check (auth.uid() = uploader_id and is_rights_confirmed = true);

drop policy if exists "music_tracks_delete_own" on public.music_tracks;
create policy "music_tracks_delete_own" on public.music_tracks
    for delete to authenticated
    using (auth.uid() = uploader_id);

drop policy if exists "music_favorites_own" on public.music_favorites;
create policy "music_favorites_own" on public.music_favorites
    for all to authenticated
    using (auth.uid() = user_id)
    with check (auth.uid() = user_id);

drop policy if exists "music_recently_played_own" on public.music_recently_played;
create policy "music_recently_played_own" on public.music_recently_played
    for all to authenticated
    using (auth.uid() = user_id)
    with check (auth.uid() = user_id);

drop policy if exists "music_playlists_select_visible" on public.music_playlists;
create policy "music_playlists_select_visible" on public.music_playlists
    for select to authenticated
    using (auth.uid() = owner_id or is_public = true);

drop policy if exists "music_playlists_insert_own" on public.music_playlists;
create policy "music_playlists_insert_own" on public.music_playlists
    for insert to authenticated
    with check (auth.uid() = owner_id);

drop policy if exists "music_playlists_update_own" on public.music_playlists;
create policy "music_playlists_update_own" on public.music_playlists
    for update to authenticated
    using (auth.uid() = owner_id)
    with check (auth.uid() = owner_id);

drop policy if exists "music_playlists_delete_own" on public.music_playlists;
create policy "music_playlists_delete_own" on public.music_playlists
    for delete to authenticated
    using (auth.uid() = owner_id);

drop policy if exists "music_playlist_tracks_select_visible" on public.music_playlist_tracks;
create policy "music_playlist_tracks_select_visible" on public.music_playlist_tracks
    for select to authenticated
    using (
        exists (
            select 1 from public.music_playlists pl
            where pl.id = music_playlist_tracks.playlist_id
              and (pl.owner_id = auth.uid() or pl.is_public = true)
        )
    );

drop policy if exists "music_playlist_tracks_manage_own" on public.music_playlist_tracks;
create policy "music_playlist_tracks_manage_own" on public.music_playlist_tracks
    for all to authenticated
    using (
        exists (
            select 1 from public.music_playlists pl
            where pl.id = music_playlist_tracks.playlist_id
              and pl.owner_id = auth.uid()
        )
    )
    with check (
        exists (
            select 1 from public.music_playlists pl
            where pl.id = music_playlist_tracks.playlist_id
              and pl.owner_id = auth.uid()
        )
    );

-- User Settings (Strictly private to authenticated owner)
drop policy if exists "user_settings_own" on public.user_settings;
create policy "user_settings_own" on public.user_settings
    for all to authenticated
    using (auth.uid() = user_id)
    with check (auth.uid() = user_id);

-- Reports
drop policy if exists "reports_select_own_or_mod" on public.reports;
create policy "reports_select_own_or_mod" on public.reports
    for select to authenticated
    using (auth.uid() = reporter_id or public.is_moderator_or_admin());

drop policy if exists "reports_insert_own" on public.reports;
create policy "reports_insert_own" on public.reports
    for insert to authenticated
    with check (auth.uid() = reporter_id);

drop policy if exists "reports_update_mod" on public.reports;
create policy "reports_update_mod" on public.reports
    for update to authenticated
    using (public.is_moderator_or_admin());

-- -----------------------------------------------------------------------------
-- 9. ENABLE SUPABASE REALTIME
-- -----------------------------------------------------------------------------
alter table public.messages replica identity full;

do $$
begin
    alter publication supabase_realtime add table public.messages;
exception when duplicate_object then null;
end $$;

do $$
begin
    alter publication supabase_realtime add table public.conversation_participants;
exception when duplicate_object then null;
end $$;

do $$
begin
    alter publication supabase_realtime add table public.posts;
exception when duplicate_object then null;
end $$;

do $$
begin
    alter publication supabase_realtime add table public.stories;
exception when duplicate_object then null;
end $$;

do $$
begin
    alter publication supabase_realtime add table public.profiles;
exception when duplicate_object then null;
end $$;

do $$
begin
    alter publication supabase_realtime add table public.story_views;
exception when duplicate_object then null;
end $$;

do $$
begin
    alter publication supabase_realtime add table public.story_reactions;
exception when duplicate_object then null;
end $$;

do $$
begin
    alter publication supabase_realtime add table public.call_sessions;
exception when duplicate_object then null;
end $$;

do $$
begin
    alter publication supabase_realtime add table public.call_signals;
exception when duplicate_object then null;
end $$;

do $$
begin
    alter publication supabase_realtime add table public.music_tracks;
exception when duplicate_object then null;
end $$;

-- -----------------------------------------------------------------------------
-- 10. SUPABASE STORAGE BUCKETS & POLICIES
-- -----------------------------------------------------------------------------
insert into storage.buckets (id, name, public)
values
    ('am-media', 'am-media', true),
    ('am-stories', 'am-stories', true),
    ('am-chat-media', 'am-chat-media', false)
on conflict (id) do nothing;

insert into storage.buckets (id, name, public, file_size_limit, allowed_mime_types)
values
    (
        'am-avatars',
        'am-avatars',
        true,
        5242880,
        array['image/jpeg', 'image/png', 'image/webp']
    )
on conflict (id) do update set
    file_size_limit = excluded.file_size_limit,
    allowed_mime_types = excluded.allowed_mime_types;

drop policy if exists "am_storage_public_read" on storage.objects;
create policy "am_storage_public_read" on storage.objects
    for select to public
    using (bucket_id in ('am-media', 'am-stories', 'am-avatars'));

drop policy if exists "am_storage_authenticated_upload" on storage.objects;
create policy "am_storage_authenticated_upload" on storage.objects
    for insert to authenticated
    with check (
        bucket_id in ('am-media', 'am-stories', 'am-avatars')
        and (storage.foldername(name))[1] = auth.uid()::text
    );

drop policy if exists "am_storage_owner_update" on storage.objects;
create policy "am_storage_owner_update" on storage.objects
    for update to authenticated
    using (
        bucket_id in ('am-media', 'am-stories', 'am-avatars')
        and (storage.foldername(name))[1] = auth.uid()::text
    );

drop policy if exists "am_storage_owner_delete" on storage.objects;
create policy "am_storage_owner_delete" on storage.objects
    for delete to authenticated
    using (
        bucket_id in ('am-media', 'am-stories', 'am-avatars')
        and (storage.foldername(name))[1] = auth.uid()::text
    );

-- Private Chat Media (voice notes & images) restricted strictly to conversation members
drop policy if exists "am_chat_media_member_read" on storage.objects;
create policy "am_chat_media_member_read" on storage.objects
    for select to authenticated
    using (
        bucket_id = 'am-chat-media'
        and (storage.foldername(name))[1] ~ '^[0-9a-fA-F-]{36}$'
        and public.is_conversation_member(((storage.foldername(name))[1])::uuid)
    );

drop policy if exists "am_chat_media_member_insert" on storage.objects;
create policy "am_chat_media_member_insert" on storage.objects
    for insert to authenticated
    with check (
        bucket_id = 'am-chat-media'
        and (storage.foldername(name))[1] ~ '^[0-9a-fA-F-]{36}$'
        and (storage.foldername(name))[2] = auth.uid()::text
        and public.is_conversation_member(((storage.foldername(name))[1])::uuid)
    );

drop policy if exists "am_chat_media_owner_delete" on storage.objects;
create policy "am_chat_media_owner_delete" on storage.objects
    for delete to authenticated
    using (
        bucket_id = 'am-chat-media'
        and (storage.foldername(name))[2] = auth.uid()::text
    );

-- Authorized Music Audio & Album Artwork Storage Buckets (creator-owned folders + MIME/size validation)
insert into storage.buckets (id, name, public, file_size_limit, allowed_mime_types)
values
    (
        'am-music-audio',
        'am-music-audio',
        true,
        31457280,
        array['audio/mpeg', 'audio/mp4', 'audio/x-m4a', 'audio/wav', 'audio/x-wav', 'audio/ogg', 'audio/flac', 'audio/aac']
    ),
    (
        'am-music-art',
        'am-music-art',
        true,
        10485760,
        array['image/jpeg', 'image/png', 'image/webp']
    )
on conflict (id) do update set
    file_size_limit = excluded.file_size_limit,
    allowed_mime_types = excluded.allowed_mime_types;

drop policy if exists "am_music_public_read" on storage.objects;
create policy "am_music_public_read" on storage.objects
    for select to public
    using (bucket_id in ('am-music-audio', 'am-music-art'));

drop policy if exists "am_music_owner_insert" on storage.objects;
create policy "am_music_owner_insert" on storage.objects
    for insert to authenticated
    with check (
        bucket_id in ('am-music-audio', 'am-music-art')
        and (storage.foldername(name))[1] = auth.uid()::text
    );

drop policy if exists "am_music_owner_update" on storage.objects;
create policy "am_music_owner_update" on storage.objects
    for update to authenticated
    using (
        bucket_id in ('am-music-audio', 'am-music-art')
        and (storage.foldername(name))[1] = auth.uid()::text
    );

drop policy if exists "am_music_owner_delete" on storage.objects;
create policy "am_music_owner_delete" on storage.objects
    for delete to authenticated
    using (
        bucket_id in ('am-music-audio', 'am-music-art')
        and (storage.foldername(name))[1] = auth.uid()::text
    );

-- -----------------------------------------------------------------------------
-- 11. SOCIAL THREADED REPLIES, POST VIEWS & WATCH TIME ANALYTICS
-- -----------------------------------------------------------------------------
alter table public.posts add column if not exists views_count integer not null default 0;
alter table public.post_comments add column if not exists parent_comment_id uuid references public.post_comments(id) on delete cascade;

create or replace function public.increment_post_view(target_post_id uuid)
returns integer
language plpgsql
security definer
set search_path = public
as $$
declare
    updated_views integer;
begin
    if auth.uid() is null then
        raise exception 'Authentication required';
    end if;

    update public.posts
    set views_count = views_count + 1
    where id = target_post_id
      and status <> 'REMOVED'
    returning views_count into updated_views;

    return coalesce(updated_views, 0);
end;
$$;

revoke all on function public.increment_post_view(uuid) from public;
grant execute on function public.increment_post_view(uuid) to authenticated;

create table if not exists public.watch_time_events (
    id uuid primary key default gen_random_uuid(),
    post_id uuid not null references public.posts(id) on delete cascade,
    viewer_id uuid not null references public.profiles(id) on delete cascade,
    watched_seconds integer not null check (watched_seconds between 1 and 3600),
    created_at timestamptz not null default now()
);

alter table public.watch_time_events enable row level security;

drop policy if exists "watch_time_select_owner_or_self" on public.watch_time_events;
create policy "watch_time_select_owner_or_self" on public.watch_time_events
    for select to authenticated
    using (
        viewer_id = auth.uid()
        or exists (
            select 1 from public.posts p
            where p.id = watch_time_events.post_id and p.author_id = auth.uid()
        )
        or public.is_moderator_or_admin()
    );

drop policy if exists "watch_time_insert_self" on public.watch_time_events;
create policy "watch_time_insert_self" on public.watch_time_events
    for insert to authenticated
    with check (auth.uid() = viewer_id);

-- -----------------------------------------------------------------------------
-- 12. LIVE STREAMING, REALTIME CHAT, VIEWERS & MODERATION
-- -----------------------------------------------------------------------------
create table if not exists public.live_streams (
    id uuid primary key default gen_random_uuid(),
    host_id uuid not null references public.profiles(id) on delete cascade,
    title text not null check (char_length(trim(title)) between 2 and 120),
    category text not null default 'Music & Studio' check (char_length(trim(category)) between 2 and 50),
    room_name text not null unique,
    status text not null default 'LIVE' check (status in ('SCHEDULED', 'LIVE', 'ENDED', 'TERMINATED')),
    viewer_count integer not null default 1 check (viewer_count >= 0),
    recording_permitted boolean not null default false,
    recording_status text not null default 'NONE' check (recording_status in ('NONE', 'RECORDING', 'SAVED')),
    started_at timestamptz not null default now(),
    ended_at timestamptz
);

create table if not exists public.live_stream_bans (
    stream_id uuid not null references public.live_streams(id) on delete cascade,
    user_id uuid not null references public.profiles(id) on delete cascade,
    is_muted_only boolean not null default false,
    banned_by uuid not null references public.profiles(id) on delete cascade,
    reason text not null default 'Moderation action',
    created_at timestamptz not null default now(),
    primary key (stream_id, user_id)
);

create table if not exists public.live_stream_chat (
    id uuid primary key default gen_random_uuid(),
    stream_id uuid not null references public.live_streams(id) on delete cascade,
    sender_id uuid not null references public.profiles(id) on delete cascade,
    body text not null check (char_length(trim(body)) between 1 and 500),
    message_type text not null default 'CHAT' check (message_type in ('CHAT', 'REACTION', 'GIFT', 'SYSTEM')),
    created_at timestamptz not null default now()
);

create table if not exists public.live_stream_viewers (
    stream_id uuid not null references public.live_streams(id) on delete cascade,
    viewer_id uuid not null references public.profiles(id) on delete cascade,
    last_heartbeat_at timestamptz not null default now(),
    primary key (stream_id, viewer_id)
);

alter table public.live_streams enable row level security;
alter table public.live_stream_bans enable row level security;
alter table public.live_stream_chat enable row level security;
alter table public.live_stream_viewers enable row level security;

drop policy if exists "live_streams_select_auth" on public.live_streams;
create policy "live_streams_select_auth" on public.live_streams
    for select to authenticated
    using (
        not exists (
            select 1 from public.live_stream_bans b
            where b.stream_id = live_streams.id
              and b.user_id = auth.uid()
              and b.is_muted_only = false
        )
    );

drop policy if exists "live_streams_insert_host" on public.live_streams;
create policy "live_streams_insert_host" on public.live_streams
    for insert to authenticated
    with check (auth.uid() = host_id);

drop policy if exists "live_streams_update_host_or_mod" on public.live_streams;
create policy "live_streams_update_host_or_mod" on public.live_streams
    for update to authenticated
    using (auth.uid() = host_id or public.is_moderator_or_admin())
    with check (auth.uid() = host_id or public.is_moderator_or_admin());

drop policy if exists "live_bans_select_involved" on public.live_stream_bans;
create policy "live_bans_select_involved" on public.live_stream_bans
    for select to authenticated
    using (
        user_id = auth.uid()
        or exists (select 1 from public.live_streams s where s.id = live_stream_bans.stream_id and s.host_id = auth.uid())
        or public.is_moderator_or_admin()
    );

drop policy if exists "live_bans_manage_host_or_mod" on public.live_stream_bans;
create policy "live_bans_manage_host_or_mod" on public.live_stream_bans
    for all to authenticated
    using (
        exists (select 1 from public.live_streams s where s.id = live_stream_bans.stream_id and s.host_id = auth.uid())
        or public.is_moderator_or_admin()
    )
    with check (
        exists (select 1 from public.live_streams s where s.id = live_stream_bans.stream_id and s.host_id = auth.uid())
        or public.is_moderator_or_admin()
    );

drop policy if exists "live_chat_select_allowed" on public.live_stream_chat;
create policy "live_chat_select_allowed" on public.live_stream_chat
    for select to authenticated
    using (
        not exists (
            select 1 from public.live_stream_bans b
            where b.stream_id = live_stream_chat.stream_id
              and b.user_id = auth.uid()
              and b.is_muted_only = false
        )
    );

drop policy if exists "live_chat_insert_unmuted" on public.live_stream_chat;
create policy "live_chat_insert_unmuted" on public.live_stream_chat
    for insert to authenticated
    with check (
        auth.uid() = sender_id
        and not exists (
            select 1 from public.live_stream_bans b
            where b.stream_id = live_stream_chat.stream_id
              and b.user_id = auth.uid()
        )
    );

drop policy if exists "live_viewers_select_auth" on public.live_stream_viewers;
create policy "live_viewers_select_auth" on public.live_stream_viewers
    for select to authenticated using (true);

drop policy if exists "live_viewers_upsert_self" on public.live_stream_viewers;
create policy "live_viewers_upsert_self" on public.live_stream_viewers
    for all to authenticated
    using (auth.uid() = viewer_id)
    with check (auth.uid() = viewer_id);

-- -----------------------------------------------------------------------------
-- 13. PLATFORM SETTINGS & CREATOR MONETIZATION ELIGIBILITY
-- -----------------------------------------------------------------------------
create table if not exists public.platform_settings (
    id integer primary key default 1 check (id = 1),
    min_followers integer not null default 1000 check (min_followers >= 0),
    min_likes integer not null default 10000 check (min_likes >= 0),
    min_watch_minutes integer not null default 3600 check (min_watch_minutes >= 0),
    require_verified boolean not null default true,
    platform_commission_percent numeric(5,2) not null default 30.00 check (platform_commission_percent between 0 and 50),
    min_withdrawal_usd numeric(10,2) not null default 25.00 check (min_withdrawal_usd >= 5.00),
    eligible_countries text[] not null default array['PK', 'US', 'GB', 'CA', 'AE', 'SA', 'AU', 'DE', 'FR', 'JP', 'KR'],
    updated_at timestamptz not null default now()
);

insert into public.platform_settings (id) values (1) on conflict (id) do nothing;

create table if not exists public.monetization_applications (
    id uuid primary key default gen_random_uuid(),
    user_id uuid not null references public.profiles(id) on delete cascade,
    country_code text not null check (char_length(country_code) = 2),
    followers_at_apply integer not null check (followers_at_apply >= 0),
    likes_at_apply integer not null check (likes_at_apply >= 0),
    watch_minutes_at_apply integer not null check (watch_minutes_at_apply >= 0),
    policy_accepted boolean not null default false check (policy_accepted = true),
    age_18_confirmed boolean not null default false check (age_18_confirmed = true),
    status text not null default 'PENDING' check (status in ('PENDING', 'APPROVED', 'REJECTED')),
    reviewer_note text not null default '',
    reviewed_by uuid references public.profiles(id),
    created_at timestamptz not null default now(),
    updated_at timestamptz not null default now()
);

alter table public.platform_settings enable row level security;
alter table public.monetization_applications enable row level security;

drop policy if exists "platform_settings_select_auth" on public.platform_settings;
create policy "platform_settings_select_auth" on public.platform_settings
    for select to authenticated using (true);

drop policy if exists "platform_settings_update_admin" on public.platform_settings;
create policy "platform_settings_update_admin" on public.platform_settings
    for update to authenticated
    using (public.is_admin_only())
    with check (public.is_admin_only());

drop policy if exists "monetization_select_own_or_admin" on public.monetization_applications;
create policy "monetization_select_own_or_admin" on public.monetization_applications
    for select to authenticated
    using (auth.uid() = user_id or public.is_moderator_or_admin());

drop policy if exists "monetization_insert_own" on public.monetization_applications;
create policy "monetization_insert_own" on public.monetization_applications
    for insert to authenticated
    with check (auth.uid() = user_id and status = 'PENDING');

drop policy if exists "monetization_update_admin" on public.monetization_applications;
create policy "monetization_update_admin" on public.monetization_applications
    for update to authenticated
    using (public.is_admin_only())
    with check (public.is_admin_only());

-- -----------------------------------------------------------------------------
-- 14. VIRTUAL GIFTS, CREATOR EARNINGS & GLOBAL PAYOUTS (ZERO PIN/OTP STORAGE)
-- -----------------------------------------------------------------------------
create table if not exists public.gift_transactions (
    id uuid primary key default gen_random_uuid(),
    sender_id uuid not null references public.profiles(id) on delete cascade,
    creator_id uuid not null references public.profiles(id) on delete cascade,
    stream_id uuid references public.live_streams(id) on delete set null,
    post_id uuid references public.posts(id) on delete set null,
    gift_code text not null check (char_length(gift_code) between 2 and 40),
    gift_name text not null,
    gross_amount_usd numeric(10,2) not null check (gross_amount_usd > 0),
    platform_fee_usd numeric(10,2) not null check (platform_fee_usd >= 0),
    creator_net_usd numeric(10,2) not null check (creator_net_usd >= 0),
    payment_provider text not null default 'STRIPE_CONNECT',
    payment_status text not null default 'PENDING' check (payment_status in ('PENDING', 'CONFIRMED', 'FAILED', 'REFUNDED')),
    gateway_reference text,
    fraud_flag boolean not null default false,
    created_at timestamptz not null default now(),
    check (sender_id <> creator_id)
);

create table if not exists public.payout_methods (
    id uuid primary key default gen_random_uuid(),
    user_id uuid not null references public.profiles(id) on delete cascade,
    country_code text not null check (char_length(country_code) = 2),
    currency_code text not null check (char_length(currency_code) = 3),
    rail_type text not null check (rail_type in ('JAZZCASH', 'EASYPAISA', 'PK_BANK_TRANSFER', 'STRIPE_CONNECT', 'PAYPAL', 'INTL_BANK_TRANSFER')),
    account_holder_name text not null check (char_length(trim(account_holder_name)) between 2 and 100),
    masked_destination text not null check (char_length(trim(masked_destination)) between 4 and 120),
    kyc_age_confirmed boolean not null default false check (kyc_age_confirmed = true),
    is_verified boolean not null default false,
    created_at timestamptz not null default now()
);

create table if not exists public.withdrawal_requests (
    id uuid primary key default gen_random_uuid(),
    creator_id uuid not null references public.profiles(id) on delete cascade,
    payout_method_id uuid not null references public.payout_methods(id) on delete restrict,
    amount_usd numeric(10,2) not null check (amount_usd >= 5.00),
    currency_code text not null check (char_length(currency_code) = 3),
    status text not null default 'PENDING_ADMIN' check (status in ('PENDING_ADMIN', 'PROCESSING', 'PAID', 'FAILED', 'REFUNDED')),
    gateway_reference text,
    failure_reason text,
    reviewed_by uuid references public.profiles(id),
    created_at timestamptz not null default now(),
    updated_at timestamptz not null default now()
);

alter table public.gift_transactions enable row level security;
alter table public.payout_methods enable row level security;
alter table public.withdrawal_requests enable row level security;

drop policy if exists "gifts_select_involved_or_admin" on public.gift_transactions;
create policy "gifts_select_involved_or_admin" on public.gift_transactions
    for select to authenticated
    using (auth.uid() = sender_id or auth.uid() = creator_id or public.is_admin_only());

drop policy if exists "gifts_insert_sender_pending" on public.gift_transactions;
create policy "gifts_insert_sender_pending" on public.gift_transactions
    for insert to authenticated
    with check (auth.uid() = sender_id and payment_status = 'PENDING');

drop policy if exists "gifts_update_admin_only" on public.gift_transactions;
create policy "gifts_update_admin_only" on public.gift_transactions
    for update to authenticated
    using (public.is_admin_only())
    with check (public.is_admin_only());

drop policy if exists "payout_methods_own" on public.payout_methods;
create policy "payout_methods_own" on public.payout_methods
    for all to authenticated
    using (auth.uid() = user_id or public.is_admin_only())
    with check (auth.uid() = user_id);

drop policy if exists "withdrawals_select_own_or_admin" on public.withdrawal_requests;
create policy "withdrawals_select_own_or_admin" on public.withdrawal_requests
    for select to authenticated
    using (auth.uid() = creator_id or public.is_admin_only());

drop policy if exists "withdrawals_insert_own_pending" on public.withdrawal_requests;
create policy "withdrawals_insert_own_pending" on public.withdrawal_requests
    for insert to authenticated
    with check (auth.uid() = creator_id and status = 'PENDING_ADMIN');

drop policy if exists "withdrawals_update_admin_only" on public.withdrawal_requests;
create policy "withdrawals_update_admin_only" on public.withdrawal_requests
    for update to authenticated
    using (public.is_admin_only())
    with check (public.is_admin_only());

-- -----------------------------------------------------------------------------
-- 15. ADMIN AUDIT LOGS & MODERATION APPEALS
-- -----------------------------------------------------------------------------
create table if not exists public.admin_audit_logs (
    id uuid primary key default gen_random_uuid(),
    admin_id uuid not null references public.profiles(id) on delete cascade,
    action_type text not null,
    target_type text not null,
    target_id text not null,
    details text not null default '',
    created_at timestamptz not null default now()
);

create table if not exists public.moderation_appeals (
    id uuid primary key default gen_random_uuid(),
    appellant_id uuid not null references public.profiles(id) on delete cascade,
    category text not null check (category in ('COPYRIGHT', 'MODERATION_APPEAL', 'MONETIZATION', 'PAYMENT_DISPUTE')),
    reference_id text not null default '',
    statement text not null check (char_length(trim(statement)) between 10 and 1500),
    status text not null default 'PENDING' check (status in ('PENDING', 'APPROVED', 'REJECTED', 'DENIED')),
    created_at timestamptz not null default now()
);

alter table public.moderation_appeals drop constraint if exists moderation_appeals_status_check;
alter table public.moderation_appeals add constraint moderation_appeals_status_check check (status in ('PENDING', 'APPROVED', 'REJECTED', 'DENIED'));

alter table public.admin_audit_logs enable row level security;
alter table public.moderation_appeals enable row level security;

drop policy if exists "audit_logs_admin_only" on public.admin_audit_logs;
create policy "audit_logs_admin_only" on public.admin_audit_logs
    for all to authenticated
    using (public.is_moderator_or_admin())
    with check (public.is_moderator_or_admin() and auth.uid() = admin_id);

drop policy if exists "appeals_select_own_or_admin" on public.moderation_appeals;
create policy "appeals_select_own_or_admin" on public.moderation_appeals
    for select to authenticated
    using (auth.uid() = appellant_id or public.is_moderator_or_admin());

drop policy if exists "appeals_insert_own" on public.moderation_appeals;
create policy "appeals_insert_own" on public.moderation_appeals
    for insert to authenticated
    with check (auth.uid() = appellant_id and status = 'PENDING');

drop policy if exists "appeals_update_admin" on public.moderation_appeals;
create policy "appeals_update_admin" on public.moderation_appeals
    for update to authenticated
    using (public.is_moderator_or_admin())
    with check (public.is_moderator_or_admin());

-- Enable Realtime on live streaming, gifts, monetization & payouts
do $$ begin alter publication supabase_realtime add table public.live_streams; exception when duplicate_object then null; end $$;
do $$ begin alter publication supabase_realtime add table public.live_stream_chat; exception when duplicate_object then null; end $$;
do $$ begin alter publication supabase_realtime add table public.live_stream_viewers; exception when duplicate_object then null; end $$;
do $$ begin alter publication supabase_realtime add table public.gift_transactions; exception when duplicate_object then null; end $$;
do $$ begin alter publication supabase_realtime add table public.monetization_applications; exception when duplicate_object then null; end $$;
do $$ begin alter publication supabase_realtime add table public.withdrawal_requests; exception when duplicate_object then null; end $$;

