# 02 — Arquitetura Técnica (Local-First)

## 1. Arquitetura Atual do Aplicativo Android (`app/src/main/java/com/example/`)
- `di/AppContainer.kt`: Injeção manual de dependências (`UserPreferencesStore`, `LocalAuthStore`, `LocalCryptoVault`, `QrCashDatabase`, `LocalEcosystemRepository`, `AdMobCoordinator`).
- `domain/config/EconomyRulesConfig.kt`: Fonte centralizada e versionada (`RULE_VERSION = "v1.0"`) de taxas, parâmetros provisórios/confirmados, recompensas em `QR-XP`, catálogo `QR Store` (`U$-D`), missões, níveis (`01 Bronze` a `10 Supreme`), conquistas e configurações padrão do AdMob.
- `domain/model/EconomyModels.kt`: Entidades imutáveis e `ExactEconomyMath` com inteiros (`Long` em centavos/micros) e `BigDecimal` com `RoundingMode.DOWN` (zero `Float`/`Double` no domínio monetário virtual).
- `domain/referrals/ReferralContracts.kt`: Validação estrita `^\d{4,8}$` (`ReferralIdValidator` preservando zeros à esquerda), modelos públicos de registro (`PublicReferralRegistryDocument` sem dados sensíveis) e contrato desacoplado `ReferralRegistryGateway` (`PendingApprovalReferralGateway` enquanto a infraestrutura externa aguarda aprovação).
- `domain/fiscal/ExternalFiscalContract.kt`: Contrato desacoplado `ExternalFiscalLookupGateway` (`LocalOnlyFiscalLookupGateway`) diferenciando claramente validação estrutural local de confirmação oficial na SEFAZ.
- `domain/fiscal/NfeQrParser.kt`: Parser determinístico brasileiro (44 dígitos, Módulo-11, CNPJ, tabela UF IBGE, modelos `65`/`59`, URL QR SEFAZ e payload CF-e SAT) + hash SHA-256.
- `domain/ads/AdMobCoordinator.kt`: Módulo AdMob com 6 formatos, IDs oficiais de teste, consentimento UMP, cooldown, teto diário hidratado do Room, prevenção de sobreposição, deduplicação de `ad_network_tx_id` e bloqueio absoluto de recompensas diferentes de `QR-XP`.
- `data/security/`:
  - `LocalCryptoVault.kt`: `PBKDF2WithHmacSHA256` (120.000 iterações + salt aleatório de 16 bytes + comparação constant-time `MessageDigest.isEqual`), `AndroidKeyStoreSecretKeyProvider` (`AES/GCM/NoPadding` 256 bits e `HmacSHA256` para integridade de saldos; `InMemoryTestSecretKeyProvider` restrito a testes JVM), além de envelopamento `AES-256-GCM` + SHA-256 para backups portáteis.
  - `BiometricUnlockHelper.kt`: Integração opcional com `android.hardware.biometrics.BiometricPrompt` (Android 9+) e fallback gracioso para senha local.
- `data/preferences/`:
  - `UserPreferencesStore.kt`: DataStore de tema (`ThemeMode`), acessibilidade (`reducedMotion`, `hapticsEnabled`, `soundEffectsEnabled`), `onboardingCompleted` e `umpConsentObtained`.
  - `LocalAuthStore.kt`: DataStore da sessão local (`activeAccountId`, `isSessionUnlocked`, `lastActiveEpochMs`, tentativas falhas/lockout, `autoLockMinutes` e `biometricEnabled`).
- `data/local/`:
  - `QrCashDatabase.kt`, `QrCashEntities.kt`, `QrCashDaos.kt`: Banco Room v2 (`qr_cash_game_local.db`) com `11` tabelas `local_*` e `MIGRATION_1_2` explícita sem perda destrutiva.
  - `LocalBackupSnapshot.kt`: DTOs Moshi (`generateAdapter = true`) de exportação e restauração integral da conta local.
  - `LocalEcosystemRepository.kt`: Repositório único reativo (`LocalEcosystemState`) executando todas as mutações críticas em `database.withTransaction`, recalculando o digest HMAC-SHA256 da carteira, atualizando missões/conquistas/nível e validando backups importados.
- `ui/QrCashViewModel.kt`: `AndroidViewModel` coordenando ciclo de vida (`onAppForegrounded`/`onAppBackgrounded`), cadastro/login/desbloqueio, backup SAF, fiscal scan, conversão, store (compra + equipar), missões, indicações e AdMob.
- `ui/screens/` e `MainActivity.kt`: `23` destinos Compose governados pelo Auth Gate (`AppRouteGatePolicy` + `AuthGateScreen`).

## 2. Exceções Externas Permitidas (Diretriz Seção 02)
1. **Google AdMob:** Único canal financeiro real autorizado para o proprietário do aplicativo; no momento opera com IDs oficiais de teste e bridge modular (`StagingAdMobSdkBridge`) até vinculação do SDK via Maven.
2. **Sistema de Indicações (`QR Friends`):** Operando localmente nesta etapa, com contrato desacoplado e proposta arquitetural documentada em `docs/08` e `docs/14` aguardando aprovação explícita.
3. **Consultas Fiscais Externas:** Contrato `ExternalFiscalLookupGateway` pronto para integração futura autorizada por UF; validação atual explicitamente classificada como estrutural local (não simula resposta oficial SEFAZ).
4. **Conformidade e Segurança:** Integrável via Google Play Integrity / UMP SDK quando habilitado em build com repositórios online.

## 3. Estado do Diretório `backend/`
O diretório `backend/` (Laravel/MySQL/Nginx) foi **integralmente desacoplado do aplicativo Android** e permanece no repositório apenas como **legado desacoplado em disco**, sem necessidade de execução, VPS ou painel web para o funcionamento do QR CASH GAME.
