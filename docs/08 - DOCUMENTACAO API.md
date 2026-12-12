# 08 — Documentação da API REST (Contrato `/api/v1`)

> **Estado Real:** Os contratos DTO/Retrofit (`QrCashApiService.kt`, `ApiDtos.kt`, `NetworkClientFactory.kt`, `OutboxSyncCoordinator.kt`), o arquivo de rotas Laravel (`backend/routes/api.php`), os middlewares (`EnsureIdempotency`, `VerifyPlayIntegrity`) e os 12 controllers das Fases 02–11 (`BootstrapController`, `AuthController`, `ProfileController`, `AccountController`, `WalletController`, `ReceiptController`, `ExchangeController`, `GamificationController`, `FriendsController`, `AdMobSsvController`, `RewardsController`, `StoreController`) estão implementados no repositório. **Ainda não há servidor/VPS em execução** — `NetworkClientFactory` aponta para `https://api.qrcashgame.invalid/api/v1/`. Não há qualquer rota de saque financeiro ou PIX.

**Base URL (versionada):** `/api/v1`  
**Autenticação prevista:** Bearer Token (`auth:sanctum`) + middleware `play.integrity` + `throttle` + headers injetados pelo `SecurityAndIdempotencyInterceptor` (`Accept`, `X-App-Version`, `X-Idempotency-Key`, `Authorization`).

## Endpoints Implementados (Controllers Fases 02–11)
- **Públicos / Auth (`throttle:auth`):**
  - `GET /api/v1/bootstrap` (`BootstrapController@show` — espelhado em `QrCashApiService.getBootstrap()`, retornando `internal_goal_usd_micros`)
  - `POST /api/v1/auth/register` (`AuthController@register` — espelhado em `QrCashApiService.register()`)
  - `POST /api/v1/auth/login` (`AuthController@login` — espelhado em `QrCashApiService.login()`)
- **Protegidos já com Controller (`auth:sanctum`, `play.integrity`, `throttle:api`):**
  - `GET /api/v1/profile` & `PATCH /api/v1/profile` (`ProfileController@show` / `ProfileController@update`)
  - `DELETE /api/v1/account` (`AccountController@destroy` — LGPD + revogação de tokens)
  - `GET /api/v1/wallet` & `GET /api/v1/wallet/ledger` (`WalletController@show` / `WalletController@ledger` retornando `internal_goal_reached`)
  - `GET /api/v1/receipts` & `POST /api/v1/receipts/scan` (`ReceiptController@index` / `ReceiptController@scan` com `idempotency`, `FiscalAccessKeyValidator` e `SefazAdapterResolver`; liquidação atômica em `ReceiptSettlementService`)
  - `POST /api/v1/exchange/simulate` & `POST /api/v1/exchange/convert` (`ExchangeController@simulate` / `ExchangeController@convert` com `lockForUpdate()`, `idempotency` e `EconomyPrecisionService`)
  - `GET /api/v1/missions`, `POST /api/v1/missions/{id}/claim` (`idempotency`), `GET /api/v1/levels`, `GET /api/v1/achievements` (`GamificationController`)
  - `GET /api/v1/friends`, `POST /api/v1/friends/link` (`idempotency` — `FriendsController` com bloqueio de autoindicação e `device_fingerprint_hash`)
  - `GET /api/v1/rewards` (`RewardsController@index` — listagem de ofertas e elegibilidade por nível)
  - `GET /api/v1/store` & `POST /api/v1/store/{code}/unlock` (`idempotency` — `StoreController@index` / `unlock` com débito atômico exclusivamente em **`U$-D`** via `wallets.usd_unit_micros`, `is_demo_pricing: false` após confirmação v1.0 dos preços e preservação total de `qr_xp_balance`)
  - `GET /api/v1/ads/config` & `POST /api/v1/ads/ssv/rewarded` (`idempotency` — `AdMobSsvController@config` / `verifyRewarded` com cooldown, cota diária e trava estrita `QR_XP`)
