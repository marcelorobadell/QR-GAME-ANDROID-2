# QR Game API — Documentação técnica

**Versão:** 1.3.0 · **Schema do registro:** 2 · **Autenticação:** ECDSA P-256 / SHA-256

Serviço de identificação de jogadores e sistema de indicações do QR Friends.
Fora de escopo: saldos, cashback, recompensas, níveis, conquistas, compras.

---

## Endpoints

| Método | Caminho | Autenticado | Descrição |
|---|---|---|---|
| GET | `/` | não | Metadados do serviço e lista de endpoints |
| GET | `/v1/health` | não | Saúde do serviço, GitHub e Durable Object |
| POST | `/v1/users/check` | não | Disponibilidade de um ID |
| POST | `/v1/users/register` | assinatura da nova chave | Cadastro de jogador |
| **POST** | **`/v1/users/delete`** | **sim** | **Exclusão definitiva da conta (v1.3.0)** |
| POST | `/v1/referrals/validate` | não | Validação de indicação |
| POST | `/v1/referrals/sync` | sim | Eventos de indicação do titular |
| POST | `/v1/auth/verify` | sim | Verificação de identidade |
| POST | `/v1/auth/rotate-key` | sim | Rotação de chave pública |

---

## Autenticação

Cabeçalhos: `X-QR-Id`, `X-QR-Timestamp` (unix segundos, ±300 s), `X-QR-Nonce` (base64url 16–64, uso único, TTL 900 s), `X-QR-Signature` (base64url, P1363 64 bytes ou DER).

String canônica (6 linhas, `\n`, sem linha final):

```
QRGAME-V1
<METHOD>
<PATH>
<TIMESTAMP>
<NONCE>
<sha256_hex(corpo bruto UTF-8)>
```

---

## `POST /v1/users/delete` (novo em v1.3.0)

Exclusão definitiva da conta do próprio titular, para conformidade com a política de exclusão de conta e dados do Google Play.

### Requisição

```json
{ "id": "1001", "public_key": "BAAB...65_bytes...AQ" }
```

`id` deve ser idêntico a `X-QR-Id`. `public_key` é opcional no primeiro pedido e obrigatório na repetição idempotente.

### Resposta `200`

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
    "commit": "9f2c1ab...",
    "server_time": 1765728031
  },
  "request_id": "3f1c9a2e-..."
}
```

### Semântica

| Aspecto | Comportamento |
|---|---|
| Titularidade | `body.id` == `X-QR-Id` **e** assinatura válida com a chave registrada |
| Contas de terceiros | Impossível excluir — `403 IDENTITY_MISMATCH` |
| Registro do usuário | Removido de `users[]` (inclui `public_key`) |
| Indicações | Eventos **preservados e anonimizados**: o lado do titular vira `null`, com `anonymized: true` e `anonymized_at`. Contagens de terceiros permanecem íntegras |
| Tombstone | Gravado no Durable Object **antes** da escrita no GitHub |
| Credenciais | Revogadas de imediato; `authenticate()` rejeita com `401 ACCOUNT_DELETED` |
| Backups antigos | Restaurar o registro não reativa a conta — o tombstone prevalece |
| Recadastro | Permitido apenas com **nova** chave pública; a chave antiga retorna `409 ID_TOMBSTONED` |
| Idempotência | `Idempotency-Key` (24 h) + caminho idempotente por tombstone |
| Replay | Nonce de uso único |
| Concorrência | Lock `delete:<id>` + lock de registro + retry otimista no GitHub |
| Falha no meio | Tombstone ativo (fail-safe); retentativa conclui a operação |
| Economia virtual | Nenhum campo monetário é lido ou alterado |

### Ordem de execução

1. Validar identidade e assinatura.
2. Gravar tombstone (`status: pending`).
3. Remover usuário e anonimizar indicações no registro GitHub.
4. Confirmar tombstone (`status: complete`) e purgar nonces da chave.
5. Retornar `200`.

O passo 2 antes do 3 garante que uma falha no GitHub nunca deixe a conta acessível.

### Erros

Ver `ANDROID_INTEGRATION.md` §5 para a tabela completa de códigos.

---

## Modelo de dados — `qr-game/registry.json`

```json
{
  "version": 2,
  "updated_at": "2026-12-14T16:20:31.442Z",
  "users": [
    {
      "id": "1002",
      "public_key": "BAAB...",
      "created_at": "2026-01-02T00:00:00.000Z",
      "referred_by": "1001"
    }
  ],
  "referrals": [
    {
      "event_id": "ev-1",
      "referrer_id": null,
      "referee_id": "1002",
      "created_at": "2026-01-02T00:00:00.000Z",
      "anonymized": true,
      "anonymized_at": "2026-12-14T16:20:31.442Z"
    }
  ],
  "deleted_users": [
    {
      "id_hash": "9f2c1ab7...64 hex",
      "key_hash": "3d8e0f21...64 hex",
      "deleted_at": "2026-12-14T16:20:31.442Z"
    }
  ]
}
```

`deleted_users` é novo em v1.3.0. Registros anteriores (sem o campo) são normalizados em leitura — **nenhuma migração é necessária**.

- `id_hash` = HMAC-SHA256(chave do servidor, `"tombstone|v1|" + id`)
- `key_hash` = SHA-256(public_key em base64url)

Nenhum ID em texto claro e nenhuma chave pública são retidos no tombstone do registro público.

---

## Armazenamento

| Camada | Conteúdo | Retenção |
|---|---|---|
| Durable Object `RG_STATE` | tombstones (`d:`), nonces (`n:`), idempotência (`i:`), locks (`l:`), rate limit (`rl:`) | Tombstones: permanente. Nonces: 900 s. Idempotência: 24 h |
| GitHub `qr-game/registry.json` | usuários, indicações, tombstones pseudonimizados | Permanente (histórico Git) |
| GitHub `qr-game/registry.test.json` | idem, ambiente de testes | Permanente |

---

## Ambiente de testes

O caminho do registro é definido por `env.REGISTRY_PATH`. Para homologação, um Worker isolado deve ser configurado com `REGISTRY_PATH=qr-game/registry.test.json`. O Worker de produção usa o padrão `qr-game/registry.json` e **não deve** ser usado para testes.

---

## Procedimento operacional — solicitação externa de exclusão

Para pedidos recebidos por e-mail, suporte ou formulário (usuário sem acesso ao app):

1. Confirmar que o solicitante controla a conta — pedir que assine a string canônica de `/v1/users/delete` com a chave privada do dispositivo, ou que execute a exclusão pelo app.
2. **Não** executar exclusão com base apenas em conhecimento do ID: o ID tem 4–8 dígitos e não é segredo.
3. Se o usuário perdeu a chave privada, a conta é inacessível por definição (não há recuperação de chave). Nesse caso:
   - registrar o pedido com data e ID;
   - remover manualmente o registro do ID em `registry.json` via commit assinado;
   - gravar o tombstone correspondente no Durable Object com `key_hash` da chave registrada;
   - responder ao solicitante em até 30 dias.
4. Registrar toda operação em log interno (data, ID, solicitante, evidência de titularidade, commit).
5. Nunca excluir contas de terceiros sem evidência de titularidade.

---

## Histórico de versões

| Versão | Mudanças |
|---|---|
| 1.2.0 | `check`, `register`, `referrals/validate`, `referrals/sync`, `auth/verify`, `auth/rotate-key` |
| **1.3.0** | Adiciona `POST /v1/users/delete`; campo `deleted_users` no registro; tombstones no Durable Object; verificação de tombstone em `authenticate()` e `register`; `deleted_users` em `/v1/health`. Nenhum endpoint ou campo existente foi removido ou alterado. |
