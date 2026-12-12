# 12 — Checklist de Homologação (`0.9.3-qr-friends`)

## 1. Arquitetura Local-First & Economia
- [x] **Concluído:** Regras econômicas e operacionais centralizadas e versionadas em `EconomyRulesConfig.kt` (`v1.0`), preservando integralmente `100.000 : 1`, `500 U$-D`, `5 U$-D` de indicação para indicador e indicado (`REFERRAL_REFERRER_REWARD_USD_MICROS` / `REFERRAL_REFEREE_REWARD_USD_MICROS = 5_000_000L`), preços `QR Store` em `U$-D` (`1,50`–`5,00 U$-D`), Onboarding Anotação 007 e `2%` provisório.
- [x] **Concluído:** Remoção definitiva de `Retrofit`, `OkHttp`, `QrCashApiService`, `NetworkClientFactory`, `OutboxSyncCoordinator`, `SessionTokenStore` e `DemoEcosystemRepository` do app; `backend/` preservado em disco apenas como legado desacoplado.
- [x] **Concluído:** Persistência Room v4 (`12` tabelas `local_*` incluindo `local_referral_events` + colunas `pendingRotation*`) com `MIGRATION_1_2`, `MIGRATION_2_3` e `MIGRATION_3_4` não destrutivas (zero `fallbackToDestructiveMigration`) e transações atômicas `@Transaction` sem saldo negativo.
- [x] **Concluído:** Separação estrita entre `QR-COIN`, `U$-D` (exclusivo na `QR Store` com compra + equipar tema/moldura) e `QR-XP` (progressão e AdMob, bloqueado na loja).

## 2. Segurança Local, Auth Gate, Backup & QR Friends (`qr-game-api` v1.2.0)
- [x] **Concluído:** Portão obrigatório `AppRouteGatePolicy` + `AuthGateScreen` protegendo todas as rotas autenticadas (inclusive deep links/recomposição).
- [x] **Concluído:** Senha com `PBKDF2WithHmacSHA256` (`120.000` iterações + salt aleatório + `MessageDigest.isEqual`), `AndroidKeyStoreSecretKeyProvider` (`AES-256-GCM` + assinatura `HMAC-SHA256` da carteira verificada em `WalletScreen`/`ProfileScreen`/`SecurityScreen`).
- [x] **Concluído:** Bloqueio contra força bruta (`5` tentativas / `60s`), bloqueio automático por inatividade (`0/1/5/15` min via ciclo de vida `ON_RESUME`/`ON_STOP`), biometria opcional (`BiometricPrompt` com fallback para senha) e exclusão definitiva LGPD em `SecurityScreen`.
- [x] **Concluído:** Exportação e restauração de Backup Criptografado `AES-256-GCM` + `PBKDF2` + SHA-256 via SAF com aviso explícito de perda de dados ao desinstalar sem backup, preservação de `remoteKeyAlias` no mesmo aparelho e detecção automática `KEY_LOST` quando a chave privada ECDSA não existe no dispositivo restaurado.
- [x] **Concluído:** Integração definitiva **QR Friends** via `QrFriendsApiGateway` (`HttpsUrlConnectionTransport`) + `QrFriendsCrypto` (ECDSA P-256 `AndroidKeyStore`, SEC1 65B -> 87c Base64URL, P1363 64B -> 86c Base64URL, `QRGAME-V1`, `Idempotency-Key` e retry para `TIMESTAMP_OUT_OF_WINDOW`):
  - ID numérica `^\d{4,8}$` preservando zeros à esquerda (`"00042"`).
  - Healthcheck (`GET /v1/health`) parseado na raiz do JSON e validado estritamente (`status`, `api_version`, `schema_version`, `github.reachable`, `storage.durable_object`, `registry.path`).
  - Consulta de disponibilidade/indicador (`POST /v1/users/check`, `POST /v1/referrals/validate` + fallback `GET` registro público GitHub `schema_version = 2`).
  - Cadastro remoto no onboarding (`POST /v1/users/register` com `referred_by` opcional) e fallback local honesto (`NOT_REGISTERED` / `PENDING_REGISTRATION`) offline sem perder conta local.
  - Sincronização paginada de eventos (`POST /v1/referrals/sync`, proteção contra páginas incompletas, cursor ausente, cursor estagnado e limite de páginas sem marcar `SYNCED` indevidamente), verificação (`POST /v1/auth/verify`) e rotação resiliente de chave (`POST /v1/auth/rotate-key` com persistência prévia no Room v4 e preservação das duas chaves durante confirmação incerta).
  - Crédito único e idempotente de **`+5 U$-D` para indicador (`referrer`) e indicado (`referee`)** exclusivamente em `referral.created` confirmado com validação estrita de integridade/titularidade, proteção contra dupla recompensa de legados e complemento idempotente de `referee` (`0 -> 5 U$-D`).

## 3. Validação, Testes, CI e Homologação Física
- [x] **Concluído:** Eliminação de dependência residual de `APP_KEY` do Laravel antigo (`.env.example` limpo e remoção do `secrets-gradle-plugin` do `app/`) e ausência de segredos (`GITHUB_TOKEN`, `SELFTEST_KEY`, etc.) no APK.
- [x] **Concluído:** Correção de vetores de crash em inicialização e runtime e configuração de CI GitHub Actions (JDK 21, Android SDK 36, `chmod +x gradlew`, cache Robolectric `~/.m2`, timeouts HTTP).
- [x] **Concluído:** Compilação Android (`compile_applet` e `:app:assembleDebug`) e **61/61 Testes** em `10` suítes JVM + Robolectric SDK 24–36 (`QrFriendsIntegrationTest` com os 24 casos de integração/regressão, `StartupMigrationAndCrashAuditTest` validando `v1 -> v2 -> v3 -> v4`, e demais suítes).
- [ ] **Aguardando homologação física multi-dispositivo (limitação de ambiente sem ADB/emulador):**
  1. **Instalação limpa + atualização `v3 -> v4` (Android 13+ / API 33+):** Instalar sobre versão anterior com dados existentes e confirmar preservação de conta, saldos, notas fiscais e ausência de crash (`adb logcat -v time AndroidRuntime:E SQLiteLog:E *:S`).
  2. **Dispositivo A — Cadastro & Verificação:** Testar `Verificar ID` com ID disponível (`4–8` dígitos com zeros à esquerda, ex.: `00421`), criar conta e confirmar registro remoto `REGISTERED` no `FriendsScreen`.
  3. **Dispositivo B — Cadastro com Indicação:** Testar `Validar` no `AuthGateScreen` com a ID do Dispositivo A, cadastrar nova conta e confirmar crédito único de `+5 U$-D` (`5_000_000` micros) para o indicado sem exigir 1ª NFC-e.
  4. **Dispositivo A — Sincronização & Crédito `+5 U$-D`:** Abrir `FriendsScreen` ou clicar `Sincronizar agora`, confirmar recebimento do evento `referral.created` (`role = "referrer"`), crédito único de `+5 U$-D` (`5_000_000` micros), persistência após fechar/reabrir o app e idempotência ao ressincronizar.
  5. **Offline & Recuperação:** Desligar rede no Dispositivo B, cadastrar nova conta (`PENDING_REGISTRATION`), religar rede e confirmar cadastro automático em segundo plano via `ConnectivityObserver`.
  6. **Rotação de Chave & Backup `KEY_LOST`:** Testar `Rotacionar chave` no `FriendsScreen`; exportar backup SAF no Dispositivo A, restaurar em outro aparelho e confirmar exibição segura de `KEY_LOST` (sem enviar requisições inválidas).
- [ ] **Pendente de decisões/SDKs externos (`docs/14`):** SDKs Maven (`play-services-ads`/UMP, ML Kit Barcode), definição final de cashback %, regra Rewarded AdMob, módulo aos `500 U$-D`, documentos jurídicos.
