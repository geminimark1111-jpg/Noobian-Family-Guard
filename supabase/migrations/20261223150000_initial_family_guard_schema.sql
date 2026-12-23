-- Noobian Family Guard initial schema
create table if not exists public.guard_devices (
  id uuid primary key default gen_random_uuid(),
  owner_id uuid not null references auth.users(id) on delete cascade,
  device_name text not null default 'Защищаемый телефон',
  platform text not null default 'android' check (platform = 'android'),
  device_token text,
  last_seen_at timestamptz,
  created_at timestamptz not null default now()
);
create table if not exists public.guard_events (
  id uuid primary key default gen_random_uuid(),
  device_id uuid not null references public.guard_devices(id) on delete cascade,
  owner_id uuid not null references auth.users(id) on delete cascade,
  package_name text not null,
  app_label text not null,
  risk_score integer not null default 0 check (risk_score between 0 and 100),
  reasons jsonb not null default '[]'::jsonb,
  event_type text not null default 'scan' check (event_type in ('scan','install','review')),
  created_at timestamptz not null default now()
);
create index if not exists guard_devices_owner_idx on public.guard_devices(owner_id);
create index if not exists guard_events_owner_created_idx on public.guard_events(owner_id, created_at desc);
create index if not exists guard_events_device_created_idx on public.guard_events(device_id, created_at desc);
alter table public.guard_devices enable row level security;
alter table public.guard_events enable row level security;
create policy "Owners manage their guard devices" on public.guard_devices for all to authenticated
using ((select auth.uid()) = owner_id) with check ((select auth.uid()) = owner_id);
create policy "Owners read their guard events" on public.guard_events for select to authenticated
using ((select auth.uid()) = owner_id);
create policy "Owners add their guard events" on public.guard_events for insert to authenticated
with check ((select auth.uid()) = owner_id);
grant select, insert, update, delete on public.guard_devices to authenticated;
grant select, insert on public.guard_events to authenticated;
