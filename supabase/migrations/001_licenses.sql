-- DriveOS Launcher — Base online de licenças (Supabase / Postgres)
-- Execute este script no SQL Editor do seu projeto Supabase.

create extension if not exists pgcrypto;

create table if not exists public.licenses (
    id uuid primary key default gen_random_uuid(),
    license_key text not null unique,
    customer_name text not null default '',
    customer_whatsapp text not null default '',
    tier text not null default 'PRO' check (tier in ('PRO', 'PRO_MASTER')),
    max_devices integer not null default 2 check (max_devices >= 1),
    active boolean not null default true,
    notes text not null default '',
    created_at timestamptz not null default now()
);

create table if not exists public.license_activations (
    id uuid primary key default gen_random_uuid(),
    license_id uuid not null references public.licenses(id) on delete cascade,
    device_id text not null,
    activated_at timestamptz not null default now(),
    last_seen_at timestamptz not null default now(),
    unique (license_id, device_id)
);

create index if not exists idx_licenses_key_upper on public.licenses (upper(license_key));
create index if not exists idx_activations_license_id on public.license_activations (license_id);

-- Segurança: bloqueia leitura/escrita direta pela chave anon pública.
-- Somente a Edge Function (com SERVICE_ROLE_KEY) acessa essas tabelas.
alter table public.licenses enable row level security;
alter table public.license_activations enable row level security;

-- Exemplo para cadastrar um cliente manualmente via SQL (ou use o Table Editor visual):
-- insert into public.licenses (license_key, customer_name, customer_whatsapp, max_devices)
-- values ('DRV-2026-AB12', 'João Silva', '88999990000', 2);
