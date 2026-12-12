# 02 — Arquitetura Técnica

## 1. Arquitetura Atual do Aplicativo Android (MVVM Modular)
Estrutura real implementada em `app/src/main/java/com/example/`:

- `di/AppContainer.kt`: Injeção manual de dependências (`UserPreferencesStore`, `SessionTokenStore`, `QrCashDatabase`, `LocalCacheCoordinator`, `QrCashApiService`).
- `domain/model/EconomyModels.kt`: Entidades imutáveis e aritmética exata (`EconomicConstants`, `ExactEconomyMath` com `Long` em centavos/micros e `BigDecimal` com `RoundingMode.DOWN`; zero `Float`/`Double` no ledger).
- `data/preferences/`:
  - `UserPreferencesStore.kt`: Persistência via DataStore (`ThemeMode`, redução de movimento, resposta tátil, efeitos sonoros e `onboardingCompleted`).
  - `SessionTokenStore.kt`: Persistência local de sessão (`bearer_token`, `user_uuid`, flag LGPD `account_deletion_requested`).
- `data/local/`: Cache local Room/KSP (`QrCashDatabase.kt`, `QrCashEntities.kt`, `QrCashDaos.kt`, `LocalCacheCoordinator.kt`) com 4 tabelas (`wallet_cache`, `fiscal_receipts_cache`, `ledger_entries_cache`, `sync_outbox`).
- `data/remote/`: Contratos de rede (`QrCashApiService.kt`, `ApiDtos.kt`, `NetworkClientFactory.kt` com `SecurityAndIdempotencyInterceptor` injetando `Accept`, `X-App-Version`, `X-Idempotency-Key` e `Authorization`). Utiliza `DEFAULT_STAGING_PLACEHOLDER_URL = "https://api.qrcashgame.invalid/api/v1/"` enquanto não há VPS ativa.
- `data/sync/`: `OutboxSyncCoordinator.kt` para drenagem idempotente da tabela `sync_outbox` contra `QrCashApiService` com preservação segura de fila em caso de falha ou ausência de servidor.
- `data/demo/DemoEcosystemRepository.kt`: Repositório em memória isolado com dados demonstrativos para a Fase 01/Blocos 01–03, sincronizado localmente com o `LocalCacheCoordinator`.
- `ui/QrCashViewModel.kt`: `AndroidViewModel` com `StateFlow` unificado de preferências, sessão, fila `pendingOutboxCount`, ecossistema, recibo escaneado, snackbar e eventos de microinteração `QR-XP`.
- `ui/theme/`: Design System exclusivo (`Color.kt`, `Type.kt` com `SpaceGrotesk`/`PlusJakartaSans`/`JetBrainsMono`, `Theme.kt` com `QrCashExtendedColors`, `QrCashTheme`, `QrCashShapes`, `QrCashThemeTokens`).
- `ui/components/`:
  - `CurrencyVisuals.kt`: `QrCoin3D`, `UsdUnitEmblem`, `QrXpCrystal`.
  - `PremiumSurfaces.kt`: `AtmosphericVaultBackground`, `GlassVaultSurface`, `AnimatedLongCounter`, `QrLevelEmblem`, `QrCodeMatrixArt`, `QrCashBottomBar`, `QrCashNavRail`.
  - `MicrointeractionFeedback.kt`: `QrXpMicrointeractionEvent`, `QrXpMicrointeractionPulseBanner`, `dispatchQrXpMicrointeractionFeedback` (vibração + chime acústico opcional via `ToneGenerator`).
- `ui/screens/`: `22` destinos em Navigation Compose (`SplashOnboardingScreens.kt`, `HomeScreen.kt`, `ActivitiesHubAndGamificationScreens.kt`, `ScanScreen.kt`, `RewardsAndStoreScreens.kt`, `WalletScreen.kt`, `HistoryScreen.kt`, `ExchangeScreen.kt`, `ProfileSettingsAndInfoScreens.kt`).

## 2. Investigação Técnica: Integração NFC-e / SEFAZ no Brasil
As notas fiscais de consumidor eletrônicas (NFC-e modelo 65) e CF-e SAT (SP) possuem particularidades estaduais:
- **Formato do QR Code:** URL contendo parâmetro `p=<chave44>|<versao>|<tpAmb>|<cscId>|<hash>` (v2) ou query string específica por UF.
- **Variações Estaduais:** Cada SEFAZ estadual (SEFAZ-SP, SEFAZ-RJ, SEFAZ-MG, SVRS para estados conveniados, SEFAZ-BA etc.) expõe portais HTML de consulta pública distintos, proteção anti-bot (reCAPTCHA/Cloudflare em alguns estados) e layouts de DOM diferentes.
- **Abordagem Planejada para Fase 04:**
  1. O app Android apenas extrai a URL/chave de acesso de 44 dígitos via CameraX + ML Kit Barcode Scanning (ainda não integrados) e envia ao backend Laravel.
  2. O backend (via filas assíncronas e adaptadores por UF / provedores autorizados de consulta fiscal) valida autenticidade, CNPJ do estabelecimento, valor total, data de emissão, status (não cancelada) e unicidade (`UNIQUE(access_key_hash)`).
  3. **Regra inegociável:** O app Android nunca simula validação SEFAZ como real nem concede créditos reais/dinheiro ao jogador. Toda a economia do aplicativo é exclusivamente virtual e interna.

## 3. Arquitetura de Backend e Infraestrutura (Artefatos no Repositório vs Deploy)
- **Implementado no repositório (`backend/` e `.github/`):** `composer.json` (Laravel 11 + PHP 8.3 + `bcmath` + Sanctum), `EconomyPrecisionService.php`, `FiscalAccessKeyValidator.php`, `SefazAdapterResolver.php`, `ReceiptSettlementService.php`, middlewares `EnsureIdempotency` e `VerifyPlayIntegrity`, 12 controllers `/api/v1` (`BootstrapController`, `AuthController`, `ProfileController`, `AccountController`, `WalletController`, `ReceiptController`, `ExchangeController`, `GamificationController`, `FriendsController`, `AdMobSsvController`, `RewardsController`, `StoreController`), DDL MySQL (`000001`–`000005`, sem tabela `redemption_requests`), `routes/api.php`, template Nginx TLS 1.3 (`backend/infra/nginx/qr-cash-api.conf`), script de backup MySQL (`backend/infra/scripts/backup_mysql.sh`) e `.github/workflows/android-ci.yml`.
- **Pendente de implantação e próximas fases:** provisionamento em VPS Linux com domínio real, `WorkManager` periódico no Android, ML Kit + AdMob/UMP SDK via Maven e Painel Administrativo Web com RBAC/2FA voltado exclusivamente à economia virtual interna, `QR Store`, campanhas, antifraude e AdMob (sem módulos financeiros de saque/PIX).
