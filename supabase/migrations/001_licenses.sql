-- DriveOS Launcher: License & Anonymous Device Telemetry Schema (Supabase / PostgreSQL)
-- Run in Supabase SQL Editor (cleans previous tables if re-running from scratch).

drop table if exists public.license_activations cascade;
drop table if exists public.licenses cascade;
drop table if exists public.device_telemetry cascade;

create table public.licenses (
    id uuid primary key default gen_random_uuid(),
    code text not null unique,
    plan text not null default 'PRO',
    is_active boolean not null default true,
    max_devices integer not null default 2,
    expires_at timestamptz,
    notes text,
    created_at timestamptz not null default now()
);

create table public.license_activations (
    id uuid primary key default gen_random_uuid(),
    license_id uuid not null references public.licenses(id) on delete cascade,
    device_id text not null,
    device_model text,
    activated_at timestamptz not null default now(),
    last_seen_at timestamptz not null default now(),
    unique (license_id, device_id)
);

-- Anonymous hardware telemetry (opt-in only; zero personal data, zero location)
create table public.device_telemetry (
    device_hash text primary key,
    manufacturer text,
    model text,
    android_version text,
    sdk_int integer,
    total_ram_mb integer,
    cpu_cores integer,
    cpu_abi text,
    screen_width_px integer,
    screen_height_px integer,
    screen_density_dpi integer,
    app_version text,
    updated_at timestamptz not null default now()
);

alter table public.licenses enable row level security;
alter table public.license_activations enable row level security;
alter table public.device_telemetry enable row level security;

-- Lock down direct client access; Edge Functions use service_role key
revoke all on table public.licenses from anon, authenticated;
revoke all on table public.license_activations from anon, authenticated;
revoke all on table public.device_telemetry from anon, authenticated;

-- Seed: Master key (unlimited lifetime) + 30-day promotional campaign key (fixed expiration date)
insert into public.licenses (code, plan, is_active, max_devices, expires_at, notes)
values
    ('>Gustavo22', 'PRO', true, 999, null, 'Chave master vitalícia'),
    ('DRIVEOS30', 'PRO', true, 500, '2027-01-31T23:59:59Z', 'Campanha promocional 30 dias (data fixa)')
on conflict (code) do nothing;
