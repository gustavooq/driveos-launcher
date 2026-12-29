# Base Online de Licenças — DriveOS Launcher (Supabase)

## Passo a passo para ativar em produção (plano gratuito)

1. Crie um projeto gratuito em [supabase.com](https://supabase.com).
2. No menu **SQL Editor**, cole e execute o conteúdo de `supabase/migrations/001_licenses.sql`.
3. Instale a CLI do Supabase (ou crie a Edge Function `activate-license` direto pelo painel **Edge Functions**) usando o código de `supabase/functions/activate-license/index.ts`.
   ```bash
   supabase functions deploy activate-license --no-verify-jwt
   ```
4. No arquivo `local.properties` (ou `gradle.properties`) na raiz do projeto Android, adicione a URL da função e a chave `anon` do seu projeto Supabase:
   ```properties
   DRIVEOS_LICENSE_API_URL=https://SEU-PROJETO.supabase.co/functions/v1/activate-license
   DRIVEOS_LICENSE_API_KEY=sua_supabase_anon_key_aqui
   ```
5. Compile o APK release (`.\gradlew.bat assembleRelease`).

## Como gerenciar clientes e chaves
- Abra **Table Editor → `licenses`** no Supabase para cadastrar, visualizar ou revogar chaves (desmarque `active` para revogar; ajuste `max_devices` para limitar quantas multimídias podem ativar a mesma chave).
- Abra **Table Editor → `license_activations`** para ver quais aparelhos já ativaram cada chave.
- Após a 1ª ativação online, o DriveOS grava um selo assinado localmente e funciona **100% offline** no carro.
