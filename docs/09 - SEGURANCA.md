# 09 — Segurança, Antifraude e LGPD

## Controles Já Implementados no Cliente Android (Fases 01–03)
1. **Zero Segredos no Cliente:** Nenhuma chave privada, segredo de assinatura ou credencial administrativa reside no aplicativo Android; variáveis sensíveis de backend permanecem isoladas em `backend/.env.example`.
2. **Prevenção de Replay / Idempotência no Transporte:** `SecurityAndIdempotencyInterceptor` injeta `X-Idempotency-Key` (UUID) em mutações `POST`/`PUT`/`PATCH` e `X-App-Version`.
3. **Armazenamento de Hash Fiscal no Cache Local:** `LocalCacheCoordinator` armazena `accessKeyHash` em SHA-256 na tabela `fiscal_receipts_cache`, evitando exposição da chave bruta no cache local.
4. **Fluxo Local e Remoto de Exclusão LGPD:** O botão `"Solicitar Exclusão de Conta"` em `SecurityScreen` grava `account_deletion_requested = true` em `SessionTokenStore`, enfileira `ACCOUNT_DELETE_REQUEST` em `sync_outbox` no Room e dispara `DELETE /api/v1/account` via `OutboxSyncCoordinator` quando autenticado.

## Controles Já Implementados no Backend e Infraestrutura (`backend/` — Fases 02–03)
1. **Autenticação & Hash Seguro:** `AuthController` utiliza `Hash::make` (bcrypt) e `Hash::check`, emissão de tokens `personal_access_tokens` em SHA-256 e bloqueio de login para contas inativas ou com exclusão pendente, com registro em `audit_logs`.
2. **Idempotência & Integridade na API:** Middlewares `EnsureIdempotency` (validação de `X-Idempotency-Key` + trava distribuída contra replay) e `VerifyPlayIntegrity` (controle por variável `PLAY_INTEGRITY_ENFORCED`).
3. **Queries Parametrizadas & Aritmética Exata:** Controllers utilizam query builder parametrizado (`DB::table(...)->where(...)`), clamping de limites (`1..100`) e `EconomyPrecisionService` com BCMath.
4. **Hardening de Rede & Backups:** `qr-cash-api.conf` impõe TLS 1.3, rate limiting específico em `/api/v1/auth/` e headers de segurança (`X-Frame-Options`, `X-Content-Type-Options`); `backup_mysql.sh` usa variáveis de ambiente sem expor senha em código.

## Controles Pendentes de Provisionamento / Fases Futuras (Fases 04–13)
- **Ativação em VPS Real:** Subir o projeto Laravel completo com `composer install`, chaves em produção e verificação real do token Google Play Integrity (`PLAY_INTEGRITY_ENFORCED=true`).
- **Antifraude Fiscal Server-Side (Fase 04):** Unicidade real de `access_key_hash`, validação temporal de emissão, consulta de CNPJ ativo e limites de frequência por UF/SEFAZ.
- **Antifraude em Indicações (Fase 08):** Proibição de autoindicação, análise de dispositivo/IP e exigência de conta verificada + 1ª NFC-e válida para qualificação.
