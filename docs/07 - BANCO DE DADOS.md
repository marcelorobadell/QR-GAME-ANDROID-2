# 07 — Modelagem do Banco de Dados (Room Local + MySQL Backend)

## 1. Persistência Local Android — Implementada (`QrCashDatabase.kt` via Room/KSP)
Banco SQLite local `qr_cash_game_cache.db` (versão `1`) com 4 tabelas definidas em `QrCashEntities.kt`:
- `wallet_cache`: `walletId` (`"primary"`), `qrCoinBalance`, `usdUnitMicros`, `qrXpBalance`, `pendingQrCoin`, `ruleVersion`, `updatedAtEpochMs`.
- `fiscal_receipts_cache`: `id`, `accessKeyHash` (SHA-256), `merchantName`, `merchantCategory`, `uf`, `purchaseAmountCents`, `issuedAtLabel`, `qrCoinAwarded`, `statusName`, `rejectionReason`.
- `ledger_entries_cache`: `id`, `title`, `subtitle`, `unitName`, `directionName`, `amountRaw`, `timestampLabel`, `ruleVersion`, `createdAtEpochMs`.
- `sync_outbox`: `idempotencyKey` (PK), `actionType`, `payloadJson`, `status` (`"PENDING"`), `retryCount`, `createdAtEpochMs`.

## 2. Schema Backend MySQL 8+ — DDL Implementado (`backend/database/migrations/2026_12_11_000001_create_qr_cash_core_tables.sql`)
DDL SQL criado para implantação na VPS (ainda não provisionado em servidor ativo):
- `users`: `id`, `uuid`, `name`, `email`, `password_hash`, `cpf_hash`, `referral_code`, `level_number`, `xp_total`, `status` (`ACTIVE`/`SUSPENDED`/`DELETION_REQUESTED`/`DELETED`), `created_at`, `updated_at`, `deleted_at`.
- `economic_rule_versions`: `id`, `version_tag` (semeado com `'v1.0'`), `cashback_bps` (`200`), `qr_coin_per_usd_unit` (`100000`), `referral_usd_unit_micros` (`5000000`), `redemption_goal_micros` (`500000000`), `redemptions_enabled` (`0`), `active_from`, `active_until`.
- `wallets`: `id`, `user_id` (UNIQUE), `qr_coin_balance`, `usd_unit_micros`, `qr_xp_balance`, `updated_at`.
- `merchants`: `id`, `cnpj` (UNIQUE), `trade_name`, `category`, `eligible_cashback_bps`, `is_active`, `created_at`.
- `fiscal_receipts`: `id`, `user_id`, `merchant_id`, `access_key_hash` (UNIQUE), `uf`, `purchase_amount_cents`, `issued_at`, `status` (`PENDING`/`VALIDATED`/`REJECTED`), `rejection_reason`, `qr_coin_awarded`, `rule_version_id`, `created_at`.
- `ledger_transactions`: `id`, `idempotency_key` (UNIQUE), `user_id`, `unit_type` (`QR_COIN`/`USD_UNIT`/`QR_XP`), `direction` (`CREDIT`/`DEBIT`), `amount`, `balance_after`, `reference_type`, `reference_id`, `rule_version_id`, `created_at`.
- `conversions`: `id`, `idempotency_key` (UNIQUE), `user_id`, `qr_coin_spent`, `usd_unit_credited_micros`, `rate_snapshot`, `rule_version_id`, `created_at`.
- `referrals`: `id`, `referrer_user_id`, `referred_user_id` (UNIQUE), `device_fingerprint_hash`, `status` (`PENDING`/`QUALIFIED`/`BLOCKED`), `reward_micros`, `qualified_at`, `created_at`.
- `ad_reward_logs`: `id`, `ad_network_tx_id` (UNIQUE), `user_id`, `reward_unit` (`QR_XP`), `reward_amount`, `verified_at`.
- `redemption_requests`: `id`, `idempotency_key` (UNIQUE), `user_id`, `usd_unit_micros`, `payout_channel`, `status` (`PENDING_REVIEW`/`APPROVED`/`REJECTED`/`PAID`), `created_at`.
- `audit_logs`: `id`, `actor_type`, `actor_id`, `action`, `metadata_json`, `ip_address`, `created_at`.
- `personal_access_tokens` (`2026_12_11_000002_create_personal_access_tokens_table.sql`): `id`, `tokenable_type`, `tokenable_id`, `name`, `token` (SHA-256 UNIQUE), `abilities`, `last_used_at`, `expires_at`, `created_at`, `updated_at`.

## 3. Schema de Gamificação, Loja e Antifraude (`backend/database/migrations/2026_12_11_000003_create_gamification_rewards_store_tables.sql`)
- `missions` e `user_missions`: catálogo de missões semeado (`mis-1`..`mis-5`) e progresso/resgate idempotente por usuário.
- `achievements` e `user_achievements`: catálogo de conquistas (`ach-1`..`ach-9`) e progresso por usuário.
- `reward_offers`: campanhas patrocinadas, cupons, benefícios de nível e eventos sazonais com elegibilidade e validade.
- `store_products` e `user_store_unlocks`: vitrine `QR Store` e inventário idempotente de desbloqueios com `QR-XP`.
- `fraud_signals`: registro auditável de tentativas de autoindicação e colisão de `device_fingerprint_hash`.

## 4. Configuração Modular AdMob & Catálogo Inicial (`backend/database/migrations/2026_12_11_000004_seed_rewards_store_and_admob_config.sql`)
- `ad_placement_configs`: parametrização remota por formato (`BANNER`, `NATIVE`, `INTERSTITIAL`, `REWARDED`, `REWARDED_INTERSTITIAL`, `APP_OPEN`) com `is_enabled`, `cooldown_seconds`, `daily_cap`, `reward_unit = 'QR_XP'` e IDs oficiais de teste do Google AdMob.
- Seeds iniciais em `reward_offers` (`rew-1`..`rew-3`) e `store_products` (`str-1`..`str-5`) alinhados ao catálogo do aplicativo Android.
