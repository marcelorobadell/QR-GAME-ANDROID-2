# 08 — Contratos Externos, QR Friends (`qr-game-api`) e Legado Backend

> **Diretriz Local-First (homologação 13/12/2026):** O aplicativo Android continua operando integralmente sem o antigo backend Laravel (`backend/` permanece desacoplado em disco). As únicas comunicações externas ativas/previstas são governadas por contratos explícitos em `app/`.

## 1. Exceções Externas Permitidas e Contratos Implementados em `app/`
1. **Sistema QR Friends — Cloudflare Worker `qr-game-api` v1.2.0 (`domain/referrals/ReferralContracts.kt` + `data/remote/QrFriendsApiGateway.kt`):**
   - **URL base oficial:** `https://qr-game-api.dietasmilenares.workers.dev`
   - **Registro público externo (somente leitura pela infraestrutura):** `https://github.com/dietasmilenares/json` (diretório `qr-game/`)
   - **Autenticação Criptográfica (`data/security/QrFriendsCrypto.kt`):**
     - Par único `ECDSA P-256` (`secp256r1`, `SHA256withECDSA`) por conta. A chave portátil é cifrada em repouso por AES do Android Keystore e pode integrar somente o backup explícito cifrado. A chave privada não é enviada ao Worker. Chaves legadas geradas diretamente no Keystore não são exportáveis. O contrato remoto permanece inalterado.
     - Chave pública exportada em formato SEC1 não comprimido (`0x04 || X(32) || Y(32)`, 65 bytes) em Base64URL sem padding (**87 caracteres**).
     - Assinatura ASN.1 DER convertida estritamente para **64 bytes IEEE P1363** (`r[32] || s[32]`) em Base64URL sem padding.
     - String canônica `QRGAME-V1` (6 linhas UTF-8 unidas por `\n`, sem `\n` final): `QRGAME-V1\n<METHOD>\n<PATH>\n<X-QR-Timestamp>\n<X-QR-Nonce>\n<sha256_hex(raw_body)>`.
     - Retry automático para `TIMESTAMP_OUT_OF_WINDOW` ajustando `serverClockOffsetSeconds` e regenerando nonce/timestamp/assinatura.
     - `Idempotency-Key` persistida no Room (`reg-<accountId>` para cadastro e UUID estável por operação para rotação de chave) nos reenvios mantendo o exato mesmo corpo UTF-8 e renovando `X-QR-Nonce`, `X-QR-Timestamp` e `X-QR-Signature`.
   - **Cabeçalhos autenticados:** `Content-Type: application/json`, `X-QR-Id`, `X-QR-Timestamp`, `X-QR-Nonce`, `X-QR-Signature` e `Idempotency-Key` (em registro/rotação).
   - **Endpoints e Salvaguardas da API `qr-game-api` v1.2.0:**
     - `GET /` (descoberta/resumo da API) e `GET /v1/health`: parseado diretamente da **raiz do JSON** e validando estritamente `status` (`"ok"`), `api_version`, `schema_version`, `github.reachable`, `storage.durable_object`, `registry.path` e sincronização de `server_time`.
     - `POST /v1/users/check` (consulta disponibilidade sem reservar ID)
     - `POST /v1/referrals/validate` (pré-validação não mutante do indicador)
     - `POST /v1/users/register` (`Idempotency-Key` + `X-QR-*`; cria conta no registro global e vínculo opcional `referred_by`)
     - `POST /v1/referrals/sync` (`X-QR-*`; paginação `limit = 100`, `since` ISO-8601): valida `id`, `count == events.size`, campos obrigatórios dos eventos (`event_id`, `type`, `role` explícito, `referrer_id`, `referee_id`, `created_at`) e `cursor` obrigatório quando `has_more = true`; nunca marca `SYNCED` com páginas pendentes (`PENDING_RETRY` ao atingir limite de páginas ou erro transitório posterior) e falha explicitamente (`ERROR`) se o cursor estagnar (`cursor == since`).
     - `POST /v1/auth/verify` (`X-QR-*`; reconciliação e verificação da posse da ID, inclusive da chave pendente após resposta inconclusiva de rotação)
     - `POST /v1/auth/rotate-key` (`Idempotency-Key` + `X-QR-*`; persiste chave nova pendente + chave de idempotência antes da chamada HTTP, preserva ambas as chaves diante de timeout/5xx/falha de rede, verifica via `/v1/auth/verify` e só exclui a chave antiga após confirmação remota e commit local no Room).
   - **Minimização de Dados (LGPD):** Nenhuma senha local, hash PBKDF2, username/handle, nota fiscal, saldo ou chave privada é transmitida.
2. **Consultas Fiscais Externas (`domain/fiscal/ExternalFiscalContract.kt`):**
   - Mantém `LocalOnlyFiscalLookupGateway`, retornando `ExternalFiscalLookupStatus.NotConfiguredLocalOnly`.
3. **Google AdMob (`domain/ads/AdMobCoordinator.kt`):**
   - Opera em `TEST_DEVELOPMENT` com IDs oficiais de teste do Google AdMob via `StagingAdMobSdkBridge` até integração dos SDKs Maven.

## 2. Legado Backend Desacoplado (`backend/`)
Os arquivos em `backend/` (controllers Laravel, rotas `/api/v1`, middlewares e templates Nginx) continuam preservados em disco por regra de preservação de artefatos, porém estão **desacoplados e inativos** frente ao aplicativo Android Local-First.

## Cliente Android QA
QrFriendsApiGateway.kt: redirects desativados (56); verifyAuth exige authenticated booleano true e ID exato (623); rotateKey exige rotated booleano true e ID exato (674). Não existe contrato homologado de exclusão remota. Worker v1.3.0 é candidato recebido em texto e posteriormente em ZIP original, não substituir contrato v1.2.0. Ver [auditoria](publicacao/AUDITORIA-WORKER-1.3.0.md) e [Estado atual e rastreabilidade](20%20-%20ESTADO%20ATUAL%20E%20RASTREABILIDADE.md).

## Evidência complementar do Worker — 14/12/2026
ZIP original QR-Game-Cloudflare-Worker-v1.3.0.zip recebido e conferido: worker.js, API.md, ANDROID_INTEGRATION.md, TEST_PLAN.md, REPORT.md. O relatório identifica v1.2.0 como implantada na data da consulta e descreve configuração; fonte v1.3.0 candidata confirma novo endpoint e impedimentos já auditados. Testes T01–T20: NÃO EXECUTADOS (0/20 executados, sem aprovações nem reprovações). Não inclui fonte v1.2.0, arquivo Wrangler ou comprovação atual independente de deploy/REGISTRY_PATH efetivo. Consulta pública GET / indisponível. Não solicitar novamente estes cinco arquivos nem testes repetidos. Falta confirmar somente a versão efetivamente implantada e sua fonte/configuração não secreta para confronto do Worker. Ver inventário, hashes e análise no documento de auditoria do Worker. Nenhum código ou infraestrutura alterado.
