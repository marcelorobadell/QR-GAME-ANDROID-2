# Plano de testes — exclusão de conta (v1.3.0)

**Status global: NÃO EXECUTADO.** A execução em sandbox foi cancelada pelo usuário e nenhum teste foi executado contra ambiente isolado. Nenhum resultado abaixo deve ser lido como aprovado.

## Pré-requisitos para execução

1. Worker isolado `qr-game-api-staging` com `REGISTRY_PATH=qr-game/registry.test.json`.
2. Secret `GITHUB_TOKEN` com escopo de escrita no repositório `dietasmilenares/json`.
3. Contas fictícias em `registry.test.json` (IDs 9001–9005) com pares ECDSA P-256 gerados para teste.
4. Confirmação de que `registry.json` (produção) não é tocado.

## Matriz obrigatória

| # | Caso | Método | Resultado esperado | Status |
|---|---|---|---|---|
| T01 | Exclusão de conta autenticada | POST assinado por 9001 | `200`, `deleted:true`, usuário ausente de `users[]` | NÃO EXECUTADO |
| T02 | Rejeição de assinatura inválida | Assinar com chave de 9002, `X-QR-Id: 9001` | `401 INVALID_SIGNATURE` | NÃO EXECUTADO |
| T03 | Rejeição de exclusão de terceiros | `X-QR-Id: 9001`, corpo `{"id":"9002"}` | `403 IDENTITY_MISMATCH` | NÃO EXECUTADO |
| T04 | Conta com indicações recebidas e realizadas | 9001 indicou 9002 e 9003; 9001 foi indicado por 9005 | `referrals_anonymized:3`; eventos preservados com lado do titular `null` | NÃO EXECUTADO |
| T05 | Preservação das demais contas | Após T01/T04 | 9002, 9003, 9005 com `id`, `public_key` e `referred_by` inalterados | NÃO EXECUTADO |
| T06 | Repetição da solicitação | Repetir com novo nonce + `public_key` | `200`, `already_deleted:true`, `deleted_at` idêntico, sem novo commit | NÃO EXECUTADO |
| T07 | Falha de comunicação durante a operação | Interromper escrita no GitHub | `502 GITHUB_WRITE_FAILED`; tombstone ativo; conta inacessível; retentativa conclui | NÃO EXECUTADO |
| T08 | Requisições simultâneas | 2 POST concorrentes para 9001 | Uma conclui; a outra recebe `409 DELETE_IN_PROGRESS` ou `already_deleted:true`; 1 tombstone; 0 registros residuais | NÃO EXECUTADO |
| T09 | Autenticação após exclusão | `POST /v1/auth/verify` com chave antiga | `401 USER_NOT_FOUND` | NÃO EXECUTADO |
| T10 | Recuperação por backup antigo | Restaurar `registry.test.json` anterior à exclusão | `401 ACCOUNT_DELETED` (tombstone prevalece) | NÃO EXECUTADO |
| T11 | Integridade do registro | Validar JSON após exclusão | JSON válido, `version:2`, sem referências órfãs, `deleted_users` pseudonimizado | NÃO EXECUTADO |

## Casos adicionais recomendados

| # | Caso | Resultado esperado | Status |
|---|---|---|---|
| T12 | Replay de nonce | `401 REPLAY_DETECTED` | NÃO EXECUTADO |
| T13 | Timestamp fora da janela | `401 TIMESTAMP_OUT_OF_WINDOW` | NÃO EXECUTADO |
| T14 | Recadastro com chave antiga | `409 ID_TOMBSTONED` | NÃO EXECUTADO |
| T15 | Recadastro com chave nova | `201`; autenticação funciona com a nova chave | NÃO EXECUTADO |
| T16 | `Idempotency-Key` com corpo diferente | `409 IDEMPOTENCY_KEY_REUSED` | NÃO EXECUTADO |
| T17 | `Content-Type` incorreto | `415 UNSUPPORTED_MEDIA_TYPE` | NÃO EXECUTADO |
| T18 | Método `GET` no endpoint | `405 METHOD_NOT_ALLOWED` | NÃO EXECUTADO |
| T19 | Limite de taxa (6 req/min) | `429 RATE_LIMITED` | NÃO EXECUTADO |
| T20 | Nenhum campo monetário no registro | `users[]` sem campos de saldo/cashback | NÃO EXECUTADO |

## Evidências a coletar por caso

- `request_id` da resposta
- Código HTTP e corpo completo
- Commit SHA retornado (quando aplicável)
- Diff de `registry.test.json` antes/depois
- Saída de `GET /v1/health` antes/depois (`users`, `referrals`, `deleted_users`)
