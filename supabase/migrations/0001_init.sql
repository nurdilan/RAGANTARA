-- RAGANTARA: migrasi awal (Supabase Postgres). Akses dijaga row level security.
create extension if not exists postgis with schema extensions;

create table profiles (
  id uuid primary key references auth.users(id) on delete cascade,
  name text not null check (char_length(name) between 1 and 80),
  avatar_path text,
  city text,
  unit text not null default 'metric' check (unit in ('metric','imperial')),
  is_private boolean not null default false,
  created_at timestamptz not null default now(),
  updated_at timestamptz not null default now()
);

create table follows (
  follower_id uuid not null references profiles(id) on delete cascade,
  followee_id uuid not null references profiles(id) on delete cascade,
  status text not null check (status in ('pending','accepted')),
  created_at timestamptz not null default now(),
  updated_at timestamptz not null default now(),
  primary key (follower_id, followee_id),
  check (follower_id <> followee_id)
);
create index on follows (followee_id, status);

create table activities (
  id uuid primary key,  -- dibuat di HP, supaya unggah ulang tidak menggandakan
  user_id uuid not null references profiles(id) on delete cascade,
  sport text not null check (sport in ('run','ride','walk','hike','workout')),
  title text not null check (char_length(title) <= 120),
  description text check (char_length(description) <= 2000),
  visibility text not null default 'followers' check (visibility in ('everyone','followers','private')),
  started_at timestamptz not null,
  elapsed_s int not null check (elapsed_s >= 0),
  moving_s int not null check (moving_s between 0 and elapsed_s),
  distance_m numeric(10,1) not null check (distance_m >= 0),
  elevation_m numeric(8,1) not null default 0,
  public_path extensions.geography(linestring,4326),  -- sudah dipotong zona privasi, diisi server
  created_at timestamptz not null default now(),
  updated_at timestamptz not null default now()
);
create index on activities (user_id, started_at desc);
create index on activities (started_at desc);

-- jejak GPS mentah: hanya pemilik
create table activity_tracks (
  activity_id uuid primary key references activities(id) on delete cascade,
  user_id uuid not null references profiles(id) on delete cascade,
  points jsonb not null,  -- [[t,lat,lng,alt,akurasi,hr],...]
  created_at timestamptz not null default now()
);
create index on activity_tracks (user_id);

create table photos (
  id uuid primary key default gen_random_uuid(),
  activity_id uuid not null references activities(id) on delete cascade,
  user_id uuid not null references profiles(id) on delete cascade,
  path text not null,
  created_at timestamptz not null default now()
);
create index on photos (activity_id);
create index on photos (user_id);

create table kudos (
  activity_id uuid not null references activities(id) on delete cascade,
  user_id uuid not null references profiles(id) on delete cascade,
  created_at timestamptz not null default now(),
  primary key (activity_id, user_id)
);
create index on kudos (user_id);

create table comments (
  id uuid primary key default gen_random_uuid(),
  activity_id uuid not null references activities(id) on delete cascade,
  user_id uuid not null references profiles(id) on delete cascade,
  body text not null check (char_length(body) between 1 and 1000),
  created_at timestamptz not null default now(),
  updated_at timestamptz not null default now()
);
create index on comments (activity_id, created_at);
create index on comments (user_id);

create table privacy_zones (
  id uuid primary key default gen_random_uuid(),
  user_id uuid not null references profiles(id) on delete cascade,
  center extensions.geography(point,4326) not null,
  radius_m int not null default 200 check (radius_m between 100 and 1600),
  created_at timestamptz not null default now()
);
create index on privacy_zones (user_id);

create function can_see(a_user uuid, a_vis text) returns boolean
language sql stable security definer set search_path = public as $$
  select a_user = auth.uid()
    or (a_vis = 'everyone' and not (select is_private from profiles where id = a_user))
    or (a_vis <> 'private' and exists (select 1 from follows
        where follower_id = auth.uid() and followee_id = a_user and status = 'accepted'))
$$;

revoke execute on function can_see(uuid,text) from public, anon;
grant execute on function can_see(uuid,text) to authenticated;

alter table profiles enable row level security;
alter table follows enable row level security;
alter table activities enable row level security;
alter table activity_tracks enable row level security;
alter table photos enable row level security;
alter table kudos enable row level security;
alter table comments enable row level security;
alter table privacy_zones enable row level security;

create policy read_profiles on profiles for select to authenticated using (true);
create policy own_profile_ins on profiles for insert to authenticated with check (id = auth.uid());
create policy own_profile_upd on profiles for update to authenticated using (id = auth.uid()) with check (id = auth.uid());

create policy follow_read on follows for select to authenticated
  using (auth.uid() in (follower_id, followee_id));
create policy follow_ins on follows for insert to authenticated with check (
  follower_id = auth.uid() and status =
  case when (select is_private from profiles where id = followee_id) then 'pending' else 'accepted' end);
create policy follow_accept on follows for update to authenticated
  using (followee_id = auth.uid()) with check (followee_id = auth.uid() and status = 'accepted');
create policy follow_del on follows for delete to authenticated
  using (auth.uid() in (follower_id, followee_id));
revoke update on follows from authenticated;
grant update (status) on follows to authenticated;

create policy act_read on activities for select to authenticated using (can_see(user_id, visibility));
create policy act_ins on activities for insert to authenticated with check (user_id = auth.uid());
create policy act_upd on activities for update to authenticated using (user_id = auth.uid()) with check (user_id = auth.uid());
create policy act_del on activities for delete to authenticated using (user_id = auth.uid());
-- public_path hanya boleh ditulis server
revoke insert, update on activities from authenticated;
grant insert (id,user_id,sport,title,description,visibility,started_at,elapsed_s,moving_s,distance_m,elevation_m) on activities to authenticated;
grant update (sport,title,description,visibility) on activities to authenticated;

create policy track_own on activity_tracks for all to authenticated
  using (user_id = auth.uid())
  with check (user_id = auth.uid() and exists (select 1 from activities a where a.id = activity_id and a.user_id = auth.uid()));
create policy zone_own on privacy_zones for all to authenticated using (user_id = auth.uid()) with check (user_id = auth.uid());

create policy photo_read on photos for select to authenticated
  using (exists (select 1 from activities a where a.id = activity_id));
create policy photo_ins on photos for insert to authenticated with check (
  user_id = auth.uid() and exists (select 1 from activities a where a.id = activity_id and a.user_id = auth.uid()));
create policy photo_del on photos for delete to authenticated using (user_id = auth.uid());

create policy kudos_read on kudos for select to authenticated
  using (exists (select 1 from activities a where a.id = activity_id));
create policy kudos_ins on kudos for insert to authenticated
  with check (user_id = auth.uid() and exists (select 1 from activities a where a.id = activity_id));
create policy kudos_del on kudos for delete to authenticated using (user_id = auth.uid());

create policy com_read on comments for select to authenticated
  using (exists (select 1 from activities a where a.id = activity_id));
create policy com_ins on comments for insert to authenticated
  with check (user_id = auth.uid() and exists (select 1 from activities a where a.id = activity_id));
create policy com_del on comments for delete to authenticated using (
  user_id = auth.uid() or exists (select 1 from activities a where a.id = activity_id and a.user_id = auth.uid()));
