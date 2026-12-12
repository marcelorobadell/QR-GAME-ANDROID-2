# 07 — Modelagem do Banco de Dados (Room Local-First v2)

## 1. Banco Local Android — `QrCashDatabase.kt` (`qr_cash_game_local.db`, Versão `2`)
Gerenciado via Room/KSP com **migração explícita não destrutiva (`MIGRATION_1_2`)** e **sem `fallbackToDestructiveMigration()`**, preservando registros da versão 1 e estruturando 11 tabelas locais relacionadas por `accountId`:

1. `local_accounts`: `accountId` (PK), `username` (UNIQUE), `displayName`, `handle`, `referralId` (UNIQUE, `^\d{4,8}$` preservando zeros à esquerda), `referredByReferralId`, `referralQualified`, `passwordSaltBase64`, `passwordHashBase64`, `passwordIterations`, `memberSinceLabel`, `dailyStreakDays`, `lastCheckInDayKey`, `receiptsValidatedCount`, `activeThemeId`, `activeFrameName`, `activeEmblemName`, `activeEffectName`, `advancedAnalyticsUnlocked`, `createdAtEpochMs`.
2. `local_wallets`: `accountId` (PK), `qrCoinBalance`, `usdUnitMicros`, `qrXpBalance`, `pendingQrCoin`, `ruleVersion`, `integrityDigest` (HMAC-SHA256), `updatedAtEpochMs`.
3. `local_receipts`: `id` (PK), `accountId`, `accessKeyEncrypted` (AES-256-GCM via Keystore), `accessKeyHash` (SHA-256; índice `UNIQUE(accountId, accessKeyHash)`), `merchantName`, `merchantCategory`, `uf`, `purchaseAmountCents`, `issuedAtLabel`, `qrCoinAwarded`, `statusName`, `rejectionReason`, `createdAtEpochMs`.
4. `local_ledger`: `id` (PK), `accountId`, `idempotencyKey` (índice `UNIQUE(accountId, idempotencyKey)`), `title`, `subtitle`, `unitName`, `directionName`, `amountRaw`, `balanceAfterRaw`, `timestampLabel`, `ruleVersion`, `createdAtEpochMs`.
5. `local_conversions`: `id` (PK), `accountId`, `idempotencyKey` (`UNIQUE(accountId, idempotencyKey)`), `qrCoinSpent`, `usdMicrosReceived`, `rateLabel`, `timestampLabel`, `createdAtEpochMs`.
6. `local_missions`: `accountId` + `missionId` (PK composta), `progressCurrent`, `isClaimed`.
7. `local_achievements`: `accountId` + `achievementId` (PK composta), `stateName`, `progressPercent`.
8. `local_store_inventory`: `accountId` + `productId` (PK composta), `isUnlocked`, `isEquipped`, `paidUsdMicros`, `acquiredAtEpochMs`.
9. `local_ad_rewards`: `id` (PK), `accountId`, `adNetworkTxId` (índice `UNIQUE(accountId, adNetworkTxId)`), `formatName`, `rewardXp`, `dayKey`, `createdAtEpochMs`.
10. `local_referrals`: `id` (PK), `ownerAccountId`, `guestAccountId`, `guestReferralId`, `guestDisplayName`, `statusName`, `syncStatusName`, `rewardMicros`, `joinedLabel`, `eventIdempotencyKey` (`UNIQUE(eventIdempotencyKey)`), `createdAtEpochMs`.
11. `local_notifications`: `id` (PK), `accountId`, `title`, `message`, `categoryLabel`, `timeAgo`, `isUnread`, `createdAtEpochMs`.

## 2. Proteção da Migração `MIGRATION_1_2`
- Cria todas as `11` tabelas `local_*` e seus índices de unicidade sem apagar dados existentes.
- Quando existirem linhas legadas nas tabelas v1 (`wallet_cache`, `fiscal_receipts_cache`, `ledger_entries_cache`), garante que os dados legados permaneçam preservados de forma não destrutiva e íntegra (contando também com exportação/restauração de backup criptografado).

## 3. Schema Legado (`backend/database/migrations/` — Desacoplado)
Os scripts SQL MySQL (`000001`–`000005`) existentes em `backend/` permanecem preservados em disco apenas como artefatos históricos da arquitetura cliente-servidor anterior, **sem qualquer vínculo ou obrigatoriedade no aplicativo Local-First**.
