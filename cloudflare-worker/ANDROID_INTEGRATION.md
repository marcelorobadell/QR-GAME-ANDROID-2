# QR Game API v1.3.0 — Integração Android: exclusão de conta

Documento destinado à IA responsável pelo aplicativo Android. Todos os exemplos usam dados fictícios.

---

## 1. Endpoint

| Item | Valor |
|---|---|
| Método | `POST` |
| Caminho | `/v1/users/delete` |
| URL base (produção) | `https://qr-game-api.dietasmilenares.workers.dev` |
| URL completa | `https://qr-game-api.dietasmilenares.workers.dev/v1/users/delete` |
| Content-Type | `application/json` (obrigatório — ausência retorna `415`) |
| Corpo máximo | 8192 bytes |

> **Atenção:** o endpoint existe no código v1.3.0, mas **ainda não foi publicado em produção**. A URL acima só responderá após a autorização de deploy.

---

## 2. Cabeçalhos obrigatórios

| Cabeçalho | Obrigatório | Formato | Descrição |
|---|---|---|---|
| `Content-Type` | sim | `application/json` | Sempre |
| `X-QR-Id` | sim | 4–8 dígitos | ID do titular. Define a conta alvo. |
| `X-QR-Timestamp` | sim | inteiro, unix **segundos** | Janela de ±300 s |
| `X-QR-Nonce` | sim | base64url, 16–64 chars | Uso único por 900 s |
| `X-QR-Signature` | sim | base64url | P1363 (r‖s, 64 bytes) ou DER, sobre a string canônica |
| `Idempotency-Key` | recomendado | 8–128 chars `[A-Za-z0-9._:-]` | Retentativa segura |

---

## 3. Requisição — JSON completo

```json
{
  "id": "1001",
  "public_key": "BAAB...65_bytes_base64url...AQ"
}
```

| Campo | Tipo | Obrigatório | Regra |
|---|---|---|---|
| `id` | string | sim* | 4–8 dígitos. **Deve ser idêntico ao `X-QR-Id`.** |
| `public_key` | string | não** | Ponto P-256 não comprimido, 65 bytes, prefixo `0x04`, base64url |

\* Se omitido, assume o valor de `X-QR-Id`.
\** Obrigatório **somente** na repetição idempotente após a conta já estar excluída (o servidor não guarda mais a chave pública). Enviá-lo sempre é seguro e recomendado.

---

## 4. Resposta de sucesso — `200 OK`

```json
{
  "ok": true,
  "data": {
    "deleted": true,
    "already_deleted": false,
    "id": "1001",
    "deleted_at": "2026-12-14T16:20:31.442Z",
    "referrals_anonymized": 2,
    "registry_updated": true,
    "commit": "9f2c1ab7e4d05c3b8a6f1e2d4c7b0a9e5f3d2c1b",
    "server_time": 1765728031
  },
  "request_id": "3f1c9a2e-7b64-4d18-9e05-2c8a1b7d4f60"
}
```

Repetição idempotente (conta já excluída):

```json
{
  "ok": true,
  "data": {
    "deleted": true,
    "already_deleted": true,
    "id": "1001",
    "deleted_at": "2026-12-14T16:20:31.442Z",
    "referrals_anonymized": 0,
    "registry_updated": false,
    "commit": null,
    "server_time": 1765728102
  },
  "request_id": "b7d2e4f1-0a93-4c56-8e71-5d9f3a2c6b18"
}
```

`deleted: true` é a **única** condição de sucesso. O app deve remover a identidade local somente quando receber `200` com `deleted: true`.

---

## 5. Respostas de erro

```json
{
  "ok": false,
  "error": {
    "code": "IDENTITY_MISMATCH",
    "message": "O id do corpo deve ser idêntico ao X-QR-Id. Exclusão de conta de terceiros é proibida."
  },
  "request_id": "c1a8f3d2-6e47-4b09-9a15-7f2d8c4e0b63"
}
```

| Código | HTTP | Significado | Ação do app |
|---|---|---|---|
| `AUTH_HEADERS_MISSING` | 401 | Faltam timestamp/nonce/assinatura | Bug de implementação |
| `AUTH_ID_MISSING` | 401 | Falta `X-QR-Id` | Bug de implementação |
| `INVALID_SIGNATURE` | 401 | Assinatura não confere | Não retentar; revisar assinatura |
| `TIMESTAMP_OUT_OF_WINDOW` | 401 | Relógio fora de ±300 s | Sincronizar relógio e retentar |
| `REPLAY_DETECTED` | 401 | Nonce reutilizado | Gerar novo nonce e retentar |
| `USER_NOT_FOUND` | 401 | ID não registrado | Tratar como já excluído localmente |
| `ACCOUNT_DELETED` | 401 | Conta já excluída (sem `public_key` no corpo) | Reenviar com `public_key` |
| `IDENTITY_MISMATCH` | 403 | `id` ≠ `X-QR-Id`, ou chave não é do titular | **Nunca** retentar |
| `INVALID_ID_FORMAT` / `INVALID_ID_TYPE` | 400 | `id` inválido | Bug de implementação |
| `INVALID_PUBLIC_KEY` | 400 | Chave malformada | Bug de implementação |
| `INVALID_NONCE` | 400 | Nonce fora do formato | Bug de implementação |
| `INVALID_TIMESTAMP` | 400 | Timestamp não inteiro | Bug de implementação |
| `INVALID_JSON` / `INVALID_BODY` | 400 | Corpo inválido | Bug de implementação |
| `INVALID_IDEMPOTENCY_KEY` | 400 | Chave fora do formato | Bug de implementação |
| `PAYLOAD_TOO_LARGE` | 413 | Corpo > 8192 bytes | Reduzir corpo |
| `UNSUPPORTED_MEDIA_TYPE` | 415 | Content-Type incorreto | Corrigir header |
| `METHOD_NOT_ALLOWED` | 405 | Não é POST | Corrigir método |
| `IDEMPOTENCY_KEY_REUSED` | 409 | Mesma chave, corpo diferente | Usar nova chave |
| `DELETE_IN_PROGRESS` | 409 | Exclusão concorrente em andamento | Novo nonce + retentar após ~1 s |
| `RATE_LIMITED` | 429 | 5 req/min por IP | Respeitar `retry_after` |
| `STATE_UNAVAILABLE` | 503 | Durable Object indisponível | Retentar com backoff |
| `GITHUB_READ_FAILED` / `GITHUB_WRITE_FAILED` | 502 | Falha no registro | Retentar com backoff |
| `REGISTRY_CONFLICT` | 409 | Conflito de escrita | Retentar com backoff |
| `TOKEN_NOT_CONFIGURED` | 503 | Integração não configurada | Contatar operação |
| `INTERNAL_ERROR` | 500 | Erro interno | Retentar com backoff |

---

## 6. Códigos HTTP utilizados

`200` sucesso · `400` requisição inválida · `401` autenticação · `403` titularidade · `404` rota inexistente · `405` método · `409` conflito · `413` corpo grande · `415` mídia · `429` limite · `500` interno · `502` falha GitHub · `503` estado/integração.

---

## 7. Regras de autenticação e assinatura

- Algoritmo: **ECDSA P-256 / SHA-256**.
- A chave privada **nunca** sai do dispositivo.
- O servidor verifica a assinatura contra a `public_key` **armazenada no registro** para aquele `id` — não contra uma chave enviada no corpo (exceto no caminho idempotente pós-exclusão, onde a chave enviada é validada contra o `key_hash` do tombstone).
- Três vínculos simultâneos impedem exclusão de terceiros:
  1. `body.id` deve ser igual a `X-QR-Id`;
  2. a assinatura deve validar com a chave pública registrada para esse `id`;
  3. o nonce deve ser inédito para aquela chave.
- Janela de timestamp: ±300 segundos. TTL de nonce: 900 segundos.

---

## 8. String canônica exata

Seis linhas separadas por `\n` (LF, **sem** CR), sem linha final:

```
QRGAME-V1
POST
/v1/users/delete
<X-QR-Timestamp>
<X-QR-Nonce>
<sha256_hex_do_corpo_bruto>
```

- Linha 1: literal `QRGAME-V1`.
- Linha 2: método HTTP em maiúsculas.
- Linha 3: caminho exato, sem query string e sem barra final.
- Linha 4: valor de `X-QR-Timestamp` como string.
- Linha 5: valor de `X-QR-Nonce`.
- Linha 6: SHA-256 do **corpo bruto em bytes UTF-8**, em hexadecimal minúsculo (64 chars).

O hash deve ser calculado sobre os bytes exatos enviados. Serializar o JSON duas vezes pode alterar espaços e invalidar a assinatura — assine e envie o **mesmo buffer**.

### Kotlin (referência)

```kotlin
val body = """{"id":"1001","public_key":"$publicKeyB64Url"}""".toByteArray(Charsets.UTF_8)
val ts = (System.currentTimeMillis() / 1000).toString()
val nonce = Base64.encodeToString(ByteArray(18).also { SecureRandom().nextBytes(it) },
    Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING)
val bodyHash = MessageDigest.getInstance("SHA-256").digest(body)
    .joinToString("") { "%02x".format(it) }
val canonical = "QRGAME-V1\nPOST\n/v1/users/delete\n$ts\n$nonce\n$bodyHash"
val sig = Signature.getInstance("SHA256withECDSA").run {
    initSign(privateKey); update(canonical.toByteArray(Charsets.UTF_8)); sign()
}
// P1363 (r||s, 64 bytes) — o servidor também aceita DER
val signature = p1363(sig)
```

---

## 9. Idempotência e retentativa

- Envie `Idempotency-Key` (UUID v4 é adequado). A resposta é cacheada por 24 h.
- Mesma chave + mesmo corpo → resposta original, com header `Idempotent-Replay: true`.
- Mesma chave + corpo diferente → `409 IDEMPOTENCY_KEY_REUSED`.
- **Cada retentativa exige novo `X-QR-Nonce` e novo `X-QR-Timestamp`** (o nonce é consumido na primeira tentativa, mesmo quando ela falha depois).
- Política recomendada:

| Situação | Ação |
|---|---|
| `200` | Sucesso. Apagar identidade local. |
| `401 TIMESTAMP_OUT_OF_WINDOW` | Sincronizar relógio, retentar 1× |
| `401 REPLAY_DETECTED` | Novo nonce, retentar |
| `401 ACCOUNT_DELETED` | Reenviar com `public_key` |
| `401 USER_NOT_FOUND` | Considerar excluída; apagar identidade local |
| `403` | Parar. Não retentar. |
| `409 DELETE_IN_PROGRESS` | Aguardar 1 s, novo nonce, retentar |
| `429` | Aguardar `retry_after` |
| `5xx` | Backoff exponencial: 1 s, 2 s, 4 s, 8 s, 16 s (máx. 5 tentativas) |

- Após 5 falhas `5xx`, informar o usuário e oferecer nova tentativa manual. **Não** apagar a identidade local sem `200`.

---

## 10. Exemplos completos (dados fictícios)

### Requisição

```http
POST /v1/users/delete HTTP/1.1
Host: qr-game-api.dietasmilenares.workers.dev
Content-Type: application/json
X-QR-Id: 1001
X-QR-Timestamp: 1765728031
X-QR-Nonce: 7Kq2mZx9Lp4Rt8Vw
X-QR-Signature: MEUCIQDf3k...base64url...AkIH
Idempotency-Key: 8f14e45f-ceea-467f-a1b2-9c3d4e5f6a7b

{"id":"1001","public_key":"BAAB...65_bytes...AQ"}
```

### Resposta

```json
{
  "ok": true,
  "data": {
    "deleted": true,
    "already_deleted": false,
    "id": "1001",
    "deleted_at": "2026-12-14T16:20:31.442Z",
    "referrals_anonymized": 2,
    "registry_updated": true,
    "commit": "9f2c1ab7e4d05c3b8a6f1e2d4c7b0a9e5f3d2c1b",
    "server_time": 1765728031
  },
  "request_id": "3f1c9a2e-7b64-4d18-9e05-2c8a1b7d4f60"
}
```

### Erro (tentativa de excluir terceiro)

```json
{
  "ok": false,
  "error": {
    "code": "IDENTITY_MISMATCH",
    "message": "O id do corpo deve ser idêntico ao X-QR-Id. Exclusão de conta de terceiros é proibida."
  },
  "request_id": "c1a8f3d2-6e47-4b09-9a15-7f2d8c4e0b63"
}
```

---

## 11. Versão da API

`1.3.0` — confirmável em `GET /` (`data.api_version`) e `GET /v1/health`.

---

## 12. Comportamento esperado no app

1. Usuário toca em "Excluir conta".
2. App exibe confirmação explícita e irreversível.
3. App assina e envia `POST /v1/users/delete`.
4. Em `200` com `deleted: true`: apagar chave privada, ID, token e caches locais; voltar à tela inicial.
5. Em erro definitivo (`403`): informar que a operação não é permitida.
6. Em erro transitório: retentar conforme §9, exibindo progresso.
