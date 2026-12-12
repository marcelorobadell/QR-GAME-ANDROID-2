# 08 — Contratos Externos, QR Friends (`qr-game-api`) e Legado Backend

> **Diretriz Local-First (`0.9.2-qr-friends`):** O aplicativo Android continua operando integralmente sem o antigo backend Laravel (`backend/` permanece desacoplado em disco). As únicas comunicações externas ativas/previstas são governadas por contratos explícitos em `app/`.

## 1. Exceções Externas Permitidas e Contratos Implementados em `app/`
1. **Sistema QR Friends — Cloudflare Worker `qr-game-api` v1.2.0 (`domain/referrals/ReferralContracts.kt` + `data/remote/QrFriendsApiGateway.kt`):**
   - **URL base oficial:** `https://qr-game-api.dietasmilenares.workers.dev`
   - **Registro público externo (somente leitura pela infraestrutura):** `https://github.com/dietasmilenares/json` (diretório `qr-game/`)
   - **Autenticação Criptográfica (`data/security/QrFriendsCrypto.kt`):**
     - Par único `ECDSA P-256` (`secp256r1`, `SHA256withECDSA`) por conta no `AndroidKeyStore`. A chave privada **nunca** é exportada ou incluída em backups.
     - Chave pública exportada em formato SEC1 não comprimido (`0x04 || X(32) || Y(32)`, 65 bytes) em Base64URL sem padding (**87 caracteres**).
     - Assinatura ASN.1 DER convertida estritamente para **64 bytes IEEE P1363** (`r[32] || s[32]`) em Base64URL sem padding.
     - String canônica `QRGAME-V1` (6 linhas UTF-8 unidas por `\n`, sem `\n` final): `QRGAME-V1\n<METHOD>\n<PATH>\n<X-QR-Timestamp>\n<X-QR-Nonce>\n<sha256_hex(raw_body)>`.
     - Retry automático para `TIMESTAMP_OUT_OF_WINDOW` ajustando `serverClockOffsetSeconds` e regenerando nonce/timestamp/assinatura.
     - `Idempotency-Key` persistida (`reg-<accountId>`) nos reenvios de cadastro/rotação mantendo o exato mesmo corpo UTF-8 e renovando `X-QR-Nonce`, `X-QR-Timestamp` e `X-QR-Signature`.
   - **Cabeçalhos autenticados:** `Content-Type: application/json`, `X-QR-Id`, `X-QR-Timestamp`, `X-QR-Nonce`, `X-QR-Signature` e `Idempotency-Key` (em registro/rotação).
   - **Endpoints da API `qr-game-api` v1.2.0:**
     - `GET /` (descoberta/resumo da API) e `GET /v1/health` (diagnóstico e sincronização de relógio `server_time`)
     - `POST /v1/users/check` (consulta disponibilidade sem reservar ID)
     - `POST /v1/referrals/validate` (pré-validação não mutante do indicador)
     - `POST /v1/users/register` (`Idempotency-Key` + `X-QR-*`; cria conta no registro global e vínculo opcional `referred_by`)
     - `POST /v1/referrals/sync` (`X-QR-*`; paginação `limit = 100`, `since` ISO-8601, tratamento de empate de timestamp)
     - `POST /v1/auth/verify` (`X-QR-*`; reconciliação e verificação da posse da ID)
     - `POST /v1/auth/rotate-key` (`Idempotency-Key` + `X-QR-*`; rotação segura da chave ECDSA mantendo a chave anterior até confirmação persistida no Room)
   - **Minimização de Dados (LGPD):** Nenhuma senha local, hash PBKDF2, username/handle, nota fiscal, saldo ou chave privada é transmitida.
2. **Consultas Fiscais Externas (`domain/fiscal/ExternalFiscalContract.kt`):**
   - Mantém `LocalOnlyFiscalLookupGateway`, retornando `ExternalFiscalLookupStatus.NotConfiguredLocalOnly`.
3. **Google AdMob (`domain/ads/AdMobCoordinator.kt`):**
   - Opera em `TEST_DEVELOPMENT` com IDs oficiais de teste do Google AdMob via `StagingAdMobSdkBridge` até integração dos SDKs Maven.

## 2. Legado Backend Desacoplado (`backend/`)
Os arquivos em `backend/` (controllers Laravel, rotas `/api/v1`, middlewares e templates Nginx) continuam preservados em disco por regra de preservação de artefatos, porém estão **desacoplados e inativos** frente ao aplicativo Android Local-First.
