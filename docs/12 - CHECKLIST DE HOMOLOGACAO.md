# 12 — Checklist de Homologação (Local-First `0.9.0-local-first`)

## 1. Arquitetura Local-First & Economia
- [x] **Concluído:** Regras econômicas e operacionais centralizadas e versionadas em `EconomyRulesConfig.kt` (`v1.0`), preservando integralmente `100.000 : 1`, `500 U$-D`, `5 U$-D` de indicação, preços `QR Store` em `U$-D` (`1,50`–`5,00 U$-D`), Onboarding Anotação 007 e `2%` provisório.
- [x] **Concluído:** Remoção definitiva de `Retrofit`, `OkHttp`, `QrCashApiService`, `NetworkClientFactory`, `OutboxSyncCoordinator`, `SessionTokenStore` e `DemoEcosystemRepository` do app; `backend/` preservado em disco apenas como legado desacoplado.
- [x] **Concluído:** Persistência Room v2 (`11` tabelas `local_*` + índices únicos) com `MIGRATION_1_2` não destrutiva (zero `fallbackToDestructiveMigration`) e transações atômicas `@Transaction` sem saldo negativo.
- [x] **Concluído:** Separação estrita entre `QR-COIN`, `U$-D` (exclusivo na `QR Store` com compra + equipar tema/moldura) e `QR-XP` (progressão e AdMob, bloqueado na loja).

## 2. Segurança Local, Auth Gate, Backup & Indicações
- [x] **Concluído:** Portão obrigatório `AppRouteGatePolicy` + `AuthGateScreen` protegendo todas as rotas autenticadas (inclusive deep links/recomposição).
- [x] **Concluído:** Senha com `PBKDF2WithHmacSHA256` (`120.000` iterações + salt aleatório + `MessageDigest.isEqual`), `AndroidKeyStoreSecretKeyProvider` (`AES-256-GCM` + assinatura `HMAC-SHA256` da carteira verificada em `WalletScreen`/`ProfileScreen`/`SecurityScreen`).
- [x] **Concluído:** Bloqueio contra força bruta (`5` tentativas / `60s`), bloqueio automático por inatividade (`0/1/5/15` min via ciclo de vida `ON_RESUME`/`ON_STOP`), biometria opcional (`BiometricPrompt` com fallback para senha) e exclusão definitiva LGPD em `SecurityScreen`.
- [x] **Concluído:** Exportação e restauração de Backup Criptografado `AES-256-GCM` + `PBKDF2` + SHA-256 via SAF com aviso explícito de risco de perda de dados ao desinstalar sem backup.
- [x] **Concluído:** ID de indicação exclusivo `^\d{4,8}$` preservando zeros à esquerda (`"00042"`), prevenção de autoindicação/duplicidade local e contrato `PendingApprovalReferralGateway` aguardando aprovação externa.

## 3. Validação, Testes e Pendências
- [x] **Concluído:** Compilação Android completa (`compile_applet` sem erros).
- [x] **Concluído (30/30 Testes JVM Pura):** `EconomyMathTest`, `NfeQrParserAndFiscalScanTest`, `EconomyGamificationAndFriendsTest`, `AdMobAndRewardsStoreTest`, `QrXpAndTechFoundationTest` e `LocalFirstArchitectureTest` executados e aprovados após a última alteração.
- [ ] **Bloqueado no container offline (Robolectric):** `ExampleRobolectricTest` (`@Config(sdk = [36])`) requer download do jar `android-all` SDK 36 em ambiente com rede.
- [ ] **Pendente de aprovação / decisões (`docs/14`):** Aprovação da infraestrutura externa de indicações (GitHub JSON somente leitura + intermediário mínimo de escrita), SDKs Maven (`play-services-ads`/UMP, ML Kit Barcode), definição final de cashback %, regra Rewarded AdMob, módulo aos `500 U$-D`, documentos jurídicos e validação visual interativa em dispositivo/emulador.
