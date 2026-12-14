# 07 — Modelagem do Banco de Dados (Room Local-First v4)

## 1. Banco Local Android — `QrCashDatabase.kt` (`qr_cash_game_cache.db`, Versão `4`)
Gerenciado via Room/KSP com **migrações explícitas não destrutivas (`MIGRATION_1_2`, `MIGRATION_2_3` e `MIGRATION_3_4`)** e **sem `fallbackToDestructiveMigration()`**, preservando todos os registros anteriores e estruturando `12` tabelas locais relacionadas por `accountId`:

1. `local_accounts`: `accountId` (PK), `username` (UNIQUE), `displayName`, `handle`, `referralId` (UNIQUE, `^\d{4,8}$` preservando zeros à esquerda), `referredByReferralId`, `referralQualified`, `passwordSaltBase64`, `passwordHashBase64`, `passwordIterations`, `memberSinceLabel`, `dailyStreakDays`, `lastCheckInDayKey`, `receiptsValidatedCount`, `activeThemeId`, `activeFrameName`, `activeEmblemName`, `activeEffectName`, `advancedAnalyticsUnlocked`, `createdAtEpochMs`, campos QR Friends v3 (`remoteRegistrationStatus` default `'NOT_REGISTERED'`, `remoteKeyAlias`, `remotePublicKeyBase64`, `pendingRegIdempotencyKey`, `lastReferralSyncCursor`, `lastReferralSyncEpochMs` default `0`, `lastReferralSyncError`) e campos de rotação resiliente v4 (`pendingRotationKeyAlias`, `pendingRotationPublicKeyBase64`, `pendingRotationIdempotencyKey`).
2. `local_wallets`: `accountId` (PK), `qrCoinBalance`, `usdUnitMicros`, `qrXpBalance`, `pendingQrCoin`, `ruleVersion`, `integrityDigest` (HMAC-SHA256), `updatedAtEpochMs`.
3. `local_receipts`: `id` (PK), `accountId`, `accessKey`, `accessKeyHash` (SHA-256; índice `UNIQUE(accountId, accessKeyHash)`), `merchantName`, `merchantCategory`, `uf`, `purchaseAmountCents`, `issuedAtLabel`, `qrCoinAwarded`, `statusName`, `rejectionReason`, `createdAtEpochMs`.
4. `local_ledger`: `id` (PK), `accountId`, `idempotencyKey` (índice `UNIQUE(idempotencyKey)`), `title`, `subtitle`, `unitName`, `directionName`, `amountRaw`, `balanceAfterRaw`, `timestampLabel`, `ruleVersion`, `createdAtEpochMs`.
5. `local_conversions`: `id` (PK), `accountId`, `idempotencyKey` (`UNIQUE(idempotencyKey)`), `qrCoinSpent`, `usdMicrosReceived`, `rateLabel`, `timestampLabel`, `createdAtEpochMs`.
6. `local_missions`: `rowId` (PK `accountId:missionId`), `accountId`, `missionId`, `progressCurrent`, `isClaimed`.
7. `local_achievements`: `rowId` (PK `accountId:achievementId`), `accountId`, `achievementId`, `stateName`, `progressPercent`.
8. `local_store_inventory`: `rowId` (PK `accountId:productId`), `accountId`, `productId`, `isUnlocked`, `isEquipped`, `paidUsdMicros`, `acquiredAtEpochMs`.
9. `local_ad_rewards`: `id` (PK), `accountId`, `adNetworkTxId` (índice `UNIQUE(adNetworkTxId)`), `formatName`, `rewardXp`, `dayKey`, `createdAtEpochMs`.
10. `local_referrals`: `id` (PK), `ownerAccountId`, `guestAccountId`, `guestReferralId`, `guestDisplayName`, `statusName`, `syncStatusName`, `rewardMicros`, `joinedLabel`, `eventIdempotencyKey` (`UNIQUE(eventIdempotencyKey)`), `createdAtEpochMs`.
11. `local_referral_events` **(v3+):** `rowId` (PK `accountId:eventId`), `accountId`, `eventId`, `eventType`, `role` (`referrer` | `referee`), `referrerId`, `refereeId`, `remoteCreatedAt`, `rewardMicros`, `processedAtEpochMs`, com índice único `UNIQUE(accountId, eventId)` garantindo idempotência persistente na sincronização paginada QR Friends (e permitindo complemento de eventos `referee` legados de `0` para `5_000_000L` micros via `@Update`).
12. `local_notifications`: `id` (PK), `accountId`, `title`, `message`, `categoryLabel`, `timeAgoLabel`, `isUnread`, `createdAtEpochMs`.

## 2. Proteção das Migrações (`MIGRATION_1_2`, `MIGRATION_2_3` e `MIGRATION_3_4`)
- `MIGRATION_1_2`: Cria as `11` tabelas `local_*` e seus índices sem apagar tabelas legadas da v1.
- `MIGRATION_2_3`: Executa `ALTER TABLE local_accounts ADD COLUMN ...` com valores padrão compatíveis com `@ColumnInfo(defaultValue)` e cria `local_referral_events`, preservando contas, saldos, notas fiscais, inventário, missões e conquistas existentes na v2.
- `MIGRATION_3_4`: Executa `ALTER TABLE local_accounts ADD COLUMN ...` adicionando `pendingRotationKeyAlias`, `pendingRotationPublicKeyBase64` e `pendingRotationIdempotencyKey` (`TEXT`, nulos por padrão), preservando integralmente contas e histórico da v3 para garantir recuperação de rotação de chave ECDSA após falha/reinício.

## 3. Schema Legado (`backend/database/migrations/` — Desacoplado)
Os scripts SQL MySQL (`000001`–`000005`) existentes em `backend/` permanecem preservados em disco apenas como artefatos históricos da arquitetura cliente-servidor anterior, **sem qualquer vínculo ou obrigatoriedade no aplicativo Local-First**.

## Backup portátil (esquema 2, sem migração adicional do Room)

O envelope mantém `formatVersion = 1`; o snapshot usa `schemaVersion = 2`, inclui `portableEcdsaKey` no DTO da conta e `referralEvents` com IDs, papéis e créditos processados. Restauração reconstitui eventos e ledger para manter idempotência. O material ECDSA é armazenado separadamente no cofre cifrado, não em coluna Room em texto claro. O cursor remoto não é exportado; a sincronização pode reprocessar eventos já conhecidos sem duplicar o crédito no cenário homologado.

## Candidato QA
accessKey permanece no esquema, mas LocalEcosystemRepository.protectFiscalKey/revealFiscalKey/protectLegacyFiscalKeys cifra chaves fiscais válidas em repouso e valida hash na leitura; não presume migração de instalações não observadas. QrCashDaos usa ABORT em coleções restauradas; importação valida consistência e colisões. deleteActiveAccountLocally serializa via syncMutex; teste de isolamento presente. Exclusão remota não implementada. [Estado atual e rastreabilidade](20%20-%20ESTADO%20ATUAL%20E%20RASTREABILIDADE.md).
