# 12 — Checklist de Homologação (homologação 13/12/2026)

## 1. Arquitetura Local-First & Economia
- [x] **Concluído:** Regras econômicas e operacionais centralizadas e versionadas em `EconomyRulesConfig.kt` (`v1.0`), preservando integralmente `100.000 : 1`, `500 U$-D`, `5 U$-D` de indicação para indicador e indicado (`REFERRAL_REFERRER_REWARD_USD_MICROS` / `REFERRAL_REFEREE_REWARD_USD_MICROS = 5_000_000L`), preços `QR Store` em `U$-D` (`1,50`–`5,00 U$-D`), Onboarding Anotação 007 e `2%` provisório.
- [x] **Concluído:** Remoção definitiva de `Retrofit`, `OkHttp`, `QrCashApiService`, `NetworkClientFactory`, `OutboxSyncCoordinator`, `SessionTokenStore` e `DemoEcosystemRepository` do app; `backend/` preservado em disco apenas como legado desacoplado.
- [x] **Concluído:** Persistência Room v4 (`12` tabelas `local_*` incluindo `local_referral_events` + colunas `pendingRotation*`) com `MIGRATION_1_2`, `MIGRATION_2_3` e `MIGRATION_3_4` não destrutivas (zero `fallbackToDestructiveMigration`) e transações atômicas `@Transaction` sem saldo negativo.
- [x] **Concluído:** Separação estrita entre `QR-COIN`, `U$-D` (exclusivo na `QR Store` com compra + equipar tema/moldura) e `QR-XP` (progressão e AdMob, bloqueado na loja).

## 2. Segurança Local, Auth Gate, Backup & QR Friends (`qr-game-api` v1.2.0)
- [x] **Concluído:** Portão obrigatório `AppRouteGatePolicy` + `AuthGateScreen` protegendo todas as rotas autenticadas (inclusive deep links/recomposição).
- [x] **Concluído:** Senha com `PBKDF2WithHmacSHA256` (`600.000` iterações para novos hashes/backups; legado `120.000`–`600.000` + salt aleatório + `MessageDigest.isEqual`), `AndroidKeyStoreSecretKeyProvider` (`AES-256-GCM` + assinatura `HMAC-SHA256` da carteira verificada em `WalletScreen`/`ProfileScreen`/`SecurityScreen`).
- [x] **Concluído:** Bloqueio contra força bruta (`5` tentativas / `60s`), bloqueio automático por inatividade (`0/1/5/15` min via ciclo de vida `ON_RESUME`/`ON_STOP`), biometria opcional (`BiometricPrompt` com fallback para senha) ; biometria/inatividade exigem comprovação física específica. Exclusão local implementada (não equivale à exclusão integral LGPD).
- [x] **Concluído no cenário homologado:** backup integral esquema 2, AES-256-GCM/PBKDF2, chave recuperável e eventos de indicação; exportação SAF, restauração e sincronização remota confirmadas pelo proprietário. Backup antigo sem chave mantém limitação `KEY_LOST`.
- [x] **Concluído:** Integração definitiva **QR Friends** via `QrFriendsApiGateway` (`HttpsUrlConnectionTransport`) + `QrFriendsCrypto` (ECDSA P-256 com provedor portátil protegido por AES do Keystore, SEC1 65B -> 87c Base64URL, P1363 64B -> 86c Base64URL, `QRGAME-V1`, `Idempotency-Key` e retry para `TIMESTAMP_OUT_OF_WINDOW`):
  - ID numérica `^\d{4,8}$` preservando zeros à esquerda (`"00042"`).
  - Healthcheck (`GET /v1/health`) parseado na raiz do JSON e validado estritamente (`status`, `api_version`, `schema_version`, `github.reachable`, `storage.durable_object`, `registry.path`).
  - Consulta de disponibilidade/indicador (`POST /v1/users/check`, `POST /v1/referrals/validate` + fallback `GET` registro público GitHub `schema_version = 2`).
  - Cadastro remoto no onboarding (`POST /v1/users/register` com `referred_by` opcional) e fallback local honesto (`NOT_REGISTERED` / `PENDING_REGISTRATION`) offline sem perder conta local.
  - Sincronização paginada de eventos (`POST /v1/referrals/sync`, proteção contra páginas incompletas, cursor ausente, cursor estagnado e limite de páginas sem marcar `SYNCED` indevidamente), verificação (`POST /v1/auth/verify`) e rotação resiliente de chave (`POST /v1/auth/rotate-key` com persistência prévia no Room v4 e preservação das duas chaves durante confirmação incerta).
  - Crédito único e idempotente de **`+5 U$-D` para indicador (`referrer`) e indicado (`referee`)** exclusivamente em `referral.created` confirmado com validação estrita de integridade/titularidade, proteção contra dupla recompensa de legados e complemento idempotente de `referee` (`0 -> 5 U$-D`).

## 3. Validação, Testes, CI e Homologação Física
- [x] **Concluído:** Eliminação de dependência residual de `APP_KEY` do Laravel antigo (`.env.example` limpo e remoção do `secrets-gradle-plugin` do `app/`) e ausência de segredos (`GITHUB_TOKEN`, `SELFTEST_KEY`, etc.) no APK.
- [x] **Concluído:** Correção de vetores de crash em inicialização e runtime e configuração de CI GitHub Actions (JDK 21, Android SDK 36, `chmod +x gradlew`, cache Robolectric `~/.m2`, timeouts HTTP).
- [x] **Concluído:** Compilação Android (`compile_applet` e `:app:assembleDebug`) e **61/61 Testes (histórico)** em `10` suítes JVM + Robolectric SDK 24–36 (`QrFriendsIntegrationTest` com os 24 casos de integração/regressão, `StartupMigrationAndCrashAuditTest` validando `v1 -> v2 -> v3 -> v4`, e demais suítes).
- [x] **Roteiro físico QR Friends:** nove testes aprovados conforme [registro de homologação](18%20-%20HOMOLOGACAO%20FISICA%202026-12-13.md), incluindo reteste 09 após correção.
- [x] **CI pós-consolidação:** [run 49158676776](https://github.com/dietasmilenares/QR-GAME-ANDROID-2/actions/runs/49158676776) aprovado; APK debug, verificação da assinatura, suíte JVM/Robolectric e artefatos publicados no Actions.
- [x] **Anotação 001:** nova localização da rotação em Configurações → Segurança aprovada pelo proprietário em 14/12/2026; CI da alteração aprovado. [Execução](https://github.com/dietasmilenares/QR-GAME-ANDROID-2/actions/runs/49211875682).
- [ ] **Validação complementar pré-release:** aparelhos físicos distintos e matriz API/versões, atualização com mesma assinatura, cadastro novo offline e reconexão, biometria, câmera, TalkBack, QR Store; confirmação detalhada de histórico restaurado, senha incorreta e integridade em dispositivo, rotação seguida de backup e comportamento com cópias simultâneas. Não inferir esses resultados do roteiro de nove testes.
- [ ] **Pendente de decisões/SDKs externos (`docs/14`):** SDKs Maven (`play-services-ads`/UMP, ML Kit Barcode), definição final de cashback %, regra Rewarded AdMob, módulo aos `500 U$-D`, documentos jurídicos.

## 14/12/2026 — Checklist mínimo acordado, etapa 01
Resultados relatados pelo proprietário durante sessão física no APK corrigido entregue (não logs ADB):
- 01.01 APROVADO — instalação e abertura funcionais; importação de backup.
- 01.02 APROVADO COM RESSALVA — primeira tentativa de senha rejeitada e bloqueio de 60s observado; dados do app limpos pelo proprietário, backup restaurado, bloqueio configurado em 1 minuto e entrada normal. Proprietário aprovou; não houve confirmação explícita de solicitação de senha após inatividade nem de biometria. Não repetir integralmente; reteste pontual se necessário.
- 01.03 PENDENTE — câmera, galeria e duplicidade, pulado pelo proprietário.
- 01.04 PENDENTE — fluxo nota → QR Coin → conversão → QR Store, dependente de 01.03.
- 01.05 APROVADO POR RELATO — navegação e estabilidade já verificadas pelo proprietário.
- 01.06 APROVADO POR RELATO — backup restaurado com sucesso na versão corrigida, acesso à conta recuperado.
4 aprovados (1 ressalva), 2 pendentes. Prosseguir etapa 02 sob solicitação do proprietário, sem homologar etapas incompletas. Consultar docs/11.

## Estado vigente
Consultar [Estado atual e rastreabilidade](20%20-%20ESTADO%20ATUAL%20E%20RASTREABILIDADE.md) antes de solicitar reteste. CI atual https://github.com/dietasmilenares/QR-GAME-ANDROID-2/actions/runs/49334282873; histórico 69/69 no candidato 309ea84. Nove casos físicos QR Friends e anotação 001 preservados como histórico. Quatro resultados mínimos aprovados (uma ressalva), dois pendentes. 02.02 exclusão integral REPROVADA conforme docs/publicacao/EXCLUSAO-DE-CONTA.md; não reexecutar antes de correção Worker e integração Android. Não confundir numeração de segurança (docs/19) com checklist mínimo.
