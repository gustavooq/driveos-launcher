-- DriveOS Launcher — Licença com prazo (teste de 30 dias)
-- Execute no SQL Editor do Supabase DEPOIS de 001_licenses.sql.
-- Seguro rodar mais de uma vez.

-- duration_days: null = permanente (Pro pago). 30 = teste de 30 dias.
-- expires_at: preenchido pela Edge Function na PRIMEIRA ativação
--             (ativação + duration_days). Antes de ativar, fica null
--             e o prazo ainda não está correndo.
alter table public.licenses
    add column if not exists duration_days integer
        check (duration_days is null or duration_days > 0);

alter table public.licenses
    add column if not exists expires_at timestamptz;

create index if not exists idx_licenses_expires_at
    on public.licenses (expires_at)
    where expires_at is not null;

-- ============================================================
-- GERAR CÓDIGO DE TESTE (30 dias a partir da ativação)
-- Troque a chave, o nome e o WhatsApp. max_devices = 1 para teste.
-- ============================================================
-- insert into public.licenses
--     (license_key, customer_name, customer_whatsapp, tier, max_devices, duration_days, notes)
-- values
--     ('DRV-TESTE-AB12CD', 'Nome da pessoa', '88999990000', 'PRO', 1, 30, 'Teste 30 dias');

-- GERAR CÓDIGO PERMANENTE (Pro pago): duration_days null.
-- insert into public.licenses
--     (license_key, customer_name, customer_whatsapp, tier, max_devices, duration_days, notes)
-- values
--     ('DRV-2027-AB12CD', 'Nome do cliente', '88999990000', 'PRO', 2, null, 'Pro pago');

-- REVOGAR um código:
-- update public.licenses set active = false where license_key = 'DRV-TESTE-AB12CD';

-- PRORROGAR um teste já ativado em mais 30 dias:
-- update public.licenses
--    set expires_at = greatest(coalesce(expires_at, now()), now()) + interval '30 days'
--  where license_key = 'DRV-TESTE-AB12CD';
-- Atenção: se o aparelho já guardou a data antiga e está offline, ele só
-- aprende a nova data quando a pessoa digitar o código de novo com internet.

-- CONSULTAR testes e vencimentos:
-- select license_key, customer_name, customer_whatsapp, duration_days,
--        expires_at, active, created_at
--   from public.licenses
--  order by created_at desc;
