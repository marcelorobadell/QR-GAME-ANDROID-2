# 02 — Arquitetura Técnica (Local-First)

## 1. Arquitetura Atual do Aplicativo Android (`app/src/main/java/com/example/`)
- `di/AppContainer.kt`: Injeção manual de dependências (`UserPreferencesStore`, `LocalAuthStore`, `LocalCryptoVault`, `QrFriendsCrypto`, `ConnectivityObserver`, `QrFriendsApiGateway`, `QrCashDatabase`, `LocalEcosystemRepository`, `AdMobCoordinator`).
- `domain/config/EconomyRulesConfig.kt`: Fonte centralizada e versionada (`RULE_VERSION = "v1.0"`) de taxas, parâmetros provisórios/confirmados, recompensas em `QR-XP`, catálogo `QR Store` (`U$-D`), missões, níveis (`01 Bronze` a `10 Supreme`), conquistas e configurações padrão do AdMob.
- `domain/model/EconomyModels.kt`: Entidades imutáveis e `ExactEconomyMath` com inteiros (`Long` em centavos/micros) e `BigDecimal` com `RoundingMode.DOWN` (zero `Float`/`Double` no domínio monetário virtual).
- `domain/referrals/ReferralContracts.kt`: Validação estrita `^\d{4,8}$` (`ReferralIdValidator` preservando zeros à esquerda), estados remotos (`RemoteRegistrationStatus`, `RemoteSyncPhase`), modelos da API (`PublicReferralRegistryDocument` v2, `PublicReferralEventEntry`) e contrato `ReferralRegistryGateway`.
- `data/remote/`:
  - `QrFriendsApiGateway.kt`: Cliente `HttpsUrlConnectionTransport` integrado ao Cloudflare Worker `qr-game-api` v1.2.0 (`GET /v1/health`, `POST /v1/users/check`, `POST /v1/referrals/validate`, `POST /v1/users/register`, `POST /v1/referrals/sync`, `POST /v1/auth/verify`, `POST /v1/auth/rotate-key`) com `Idempotency-Key`, cabeçalhos `X-QR-*` e retry automático para `TIMESTAMP_OUT_OF_WINDOW`.
  - `ConnectivityObserver.kt`: Observador `ConnectivityManager.NetworkCallback` (API 24+) para retomar cadastros/sincronizações pendentes ao restabelecer a rede.
- `domain/fiscal/ExternalFiscalContract.kt`: Contrato desacoplado `ExternalFiscalLookupGateway` (`LocalOnlyFiscalLookupGateway`) diferenciando claramente validação estrutural local de confirmação oficial na SEFAZ.
- `domain/fiscal/NfeQrParser.kt`: Parser determinístico brasileiro (44 dígitos, Módulo-11, CNPJ, tabela UF IBGE, modelos `65`/`59`, URL QR SEFAZ e payload CF-e SAT) + hash SHA-256.
- `domain/ads/AdMobCoordinator.kt`: Módulo AdMob com 6 formatos, IDs oficiais de teste, consentimento UMP, cooldown, teto diário hidratado do Room, prevenção de sobreposição, deduplicação de `ad_network_tx_id` e bloqueio absoluto de recompensas diferentes de `QR-XP`.
- `data/security/`:
  - `LocalCryptoVault.kt`: `PBKDF2WithHmacSHA256` (600.000 iterações para novos hashes/backups, legado 120.000–600.000 + salt aleatório de 16 bytes + comparação constant-time `MessageDigest.isEqual`), `AndroidKeyStoreSecretKeyProvider` (`AES/GCM/NoPadding` 256 bits e `HmacSHA256` para integridade de saldos; `InMemoryTestSecretKeyProvider` restrito a testes JVM), além de envelopamento `AES-256-GCM` + SHA-256 para backups portáteis.
  - `PortableEcdsaKeyProvider.kt`: gera ECDSA por JCA, guarda material privado em `noBackupFilesDir` com AES-GCM e chave de envelopamento no Android Keystore; valida o par antes da importação; usa aliases legados até rotação.
  - `QrFriendsCrypto.kt`: Par assimétrico ECDSA P-256 (`secp256r1` / `SHA256withECDSA`) por conta, com provedor portátil cifrado localmente e suporte ao `AndroidKeyStore` legado, codificação SEC1 65B -> 87c Base64URL, conversão DER -> IEEE P1363 64B e canonicalização `QRGAME-V1`.
  - `BiometricUnlockHelper.kt`: Integração opcional com `android.hardware.biometrics.BiometricPrompt` (Android 9+) e fallback gracioso para senha local.
- `data/preferences/`:
  - `UserPreferencesStore.kt`: DataStore de tema (`ThemeMode`), acessibilidade (`reducedMotion`, `hapticsEnabled`, `soundEffectsEnabled`), `onboardingCompleted` e `umpConsentObtained`.
  - `LocalAuthStore.kt`: DataStore da sessão local (`activeAccountId`, `isSessionUnlocked`, `lastActiveEpochMs`, tentativas falhas/lockout, `autoLockMinutes` e `biometricEnabled`).
- `data/local/`:
  - `QrCashDatabase.kt`, `QrCashEntities.kt`, `QrCashDaos.kt`: Banco Room **v4** (`qr_cash_game_cache.db`) com `12` tabelas `local_*` e migrações não destrutivas `MIGRATION_1_2`, `MIGRATION_2_3` e `MIGRATION_3_4` (persistência prévia de rotação pendente).
  - `LocalBackupSnapshot.kt`: DTOs Moshi (`generateAdapter = true`) de exportação e restauração integral da conta local (esquema 2: `portableEcdsaKey`, chave pública, alias e `referralEvents`; compatibilidade com esquema 1).
  - `LocalEcosystemRepository.kt`: Repositório único reativo (`LocalEcosystemState`) executando todas as mutações críticas em `database.withTransaction`, recalculando o digest HMAC-SHA256 da carteira, processando eventos `referral.created` (`referrer` e `referee`) com validação estrita, proteção a legados e rotação de chave resiliente.
- `ui/QrCashViewModel.kt`: `AndroidViewModel` coordenando ciclo de vida (`onAppForegrounded`/`onAppBackgrounded`), cadastro/login/desbloqueio, consultas e sincronização QR Friends, backup SAF, fiscal scan, conversão, store (compra + equipar), missões e AdMob.
- `ui/screens/` e `MainActivity.kt`: `23` destinos Compose governados pelo Auth Gate (`AppRouteGatePolicy` + `AuthGateScreen`).

## 2. Exceções Externas Permitidas (Diretriz Seção 02)
1. **Google AdMob:** Único canal financeiro real autorizado para o proprietário do aplicativo; no momento opera com IDs oficiais de teste e bridge modular (`StagingAdMobSdkBridge`) até vinculação do SDK via Maven.
2. **Sistema de Indicações (`QR Friends`):** Integrado de forma definitiva via `QrFriendsApiGateway` com o Worker `qr-game-api` v1.2.0 (`https://qr-game-api.dietasmilenares.workers.dev`) e registro público no GitHub (sem tokens nem credenciais privadas no APK).
3. **Consultas Fiscais Externas:** Contrato `ExternalFiscalLookupGateway` pronto para integração futura autorizada por UF; validação atual explicitamente classificada como estrutural local (não simula resposta oficial SEFAZ).
4. **Conformidade e Segurança:** Integrável via Google Play Integrity / UMP SDK quando habilitado em build com repositórios online.

## 3. Estado do Diretório `backend/`
O diretório `backend/` (Laravel/MySQL/Nginx) foi **integralmente desacoplado do aplicativo Android** e permanece no repositório apenas como **legado desacoplado em disco**, sem necessidade de execução, VPS ou painel web para o funcionamento do QR CASH GAME.

## Candidato QA (14/12/2026)
LocalBackupSnapshot.hasConsistentEconomy reconcilia ledger; LocalEcosystemRepository protege chaves fiscais e isola importação/exclusão local via syncMutex; LocalCryptoVault falha de modo fechado no HMAC e limita envelope/payload (16/11 MiB). Manifesto desativa Auto Backup e cleartext e declara biometria. Gateway exige confirmação booleana e ID exato na autenticação/rotação e desativa redirects. Exclusão integral remota não implementada. [Estado atual e rastreabilidade](20%20-%20ESTADO%20ATUAL%20E%20RASTREABILIDADE.md).
