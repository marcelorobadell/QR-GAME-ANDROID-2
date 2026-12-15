# Relatório técnico consolidado — exclusão integral de conta (QR Game API v1.3.0)

Data: 2026-12-14 · Conta Cloudflare: `7707c8fcec90c42e7eadd6f3296cb554`

---

## 1. Auditoria da infraestrutura (executada)

Leitura direta do Worker publicado via API Cloudflare.

| Item | Valor verificado |
|---|---|
| Worker | `qr-game-api` |
| Versão em produção | `78992112-4e1c-47e5-b361-d3661424d0d4` (100%) |
| Deployment | `ad4c5dc7-4d81-48a6-b2bb-51dc6ba3fa18`, criado em 2026-12-12T08:50:51Z |
| API declarada no código | `1.2.0` |
| Schema do registro | `2` |
| Binding | `RG_STATE` → Durable Object `RegistryState` (id `7dd3ec8da6d74a09ab02caea89c3cc6a`) |
| workers.dev | `qr-game-api.dietasmilenares.workers.dev` (ativo) |
| Rotas / domínios customizados | nenhum |
| Cron triggers | nenhum |
| Filas / dead-letter | nenhum |
| KV / D1 / R2 | nenhum |
| Observability | logs ativos, traces desativados |
| Secrets | `GITHUB_TOKEN` (referenciado no código; valor não acessível) |

### Mecanismos existentes identificados

- **Autenticação:** ECDSA P-256 + SHA-256. String canônica `QRGAME-V1\nMETHOD\nPATH\nTS\nNONCE\nsha256(body)`.
- **Anti-replay:** nonce de uso único por chave, TTL 900 s, no Durable Object.
- **Janela de tempo:** ±300 s.
- **Idempotência:** header `Idempotency-Key`, cache de 24 h no Durable Object (apenas `/v1/users/register`).
- **Concorrência:** lock de registro no Durable Object + retry otimista sobre SHA do GitHub (409/422).
- **Armazenamento:** arquivo JSON em `dietasmilenares/json`, branch `main`, caminho configurável por `env.REGISTRY_PATH` (padrão `qr-game/registry.json`).
- **Rate limiting:** por IP e por operação, no Durable Object.

### Operação de exclusão de conta

**Não existia.** Nenhum endpoint, handler, campo ou rotina de exclusão no código v1.2.0. Confirmado por leitura integral do fonte (31.146 bytes).

### Locais com dados associados ao usuário

| Local | Conteúdo | Persistência |
|---|---|---|
| `registry.json` → `users[]` | `id`, `public_key`, `created_at`, `referred_by`, `key_rotated_at` | Permanente |
| `registry.json` → `referrals[]` | `event_id`, `referrer_id`, `referee_id`, `created_at` | Permanente |
| Durable Object → `n:<keyHash>:<nonce>` | nonces consumidos | 900 s |
| Durable Object → `i:<idemKey>` | respostas idempotentes | 24 h |
| Durable Object → `l:`, `rl:` | locks e contadores | 10 s / janelas de 60 s |
| Histórico Git | todas as versões anteriores de `registry.json` | Permanente |
| Logs do Worker | metadados de requisição (sem corpo) | conforme retenção da plataforma |

---

## 2. Implementado

Arquivo: `worker.js` (v1.3.0). Nenhum endpoint, campo ou regra existente foi removido ou alterado.

### Endpoint novo

`POST /v1/users/delete`

- Valida `X-QR-Id` == `body.id` (bloqueia exclusão de terceiros).
- Valida assinatura ECDSA P-256 contra a chave pública **registrada**.
- Valida timestamp (±300 s) e consome nonce (anti-replay).
- Rate limit dedicado: 5 req/min por IP.
- Suporte a `Idempotency-Key` (24 h).

### Ordem fail-safe

1. Validação de identidade e assinatura.
2. **Tombstone** gravado no Durable Object (`status: pending`).
3. Remoção do usuário + anonimização das indicações no GitHub.
4. Tombstone confirmado (`status: complete`) + purga de nonces da chave.
5. `200` retornado somente após conclusão.

Uma falha no passo 3 deixa a conta **inacessível** (credenciais revogadas) e a retentativa conclui a operação. Nunca o contrário.

### Tratamento de indicações

Eventos **não são apagados**. O lado do titular é substituído por `null` e o evento recebe `anonymized: true` e `anonymized_at`. Contagens e integridade das contas de terceiros permanecem intactas.

### Proteção contra reativação por backup

Tombstone no Durable Object é a fonte autoritativa:

- `authenticate()` rejeita com `401 ACCOUNT_DELETED` quando a chave do registro restaurado coincide com o `key_hash` do tombstone.
- `register` rejeita com `409 ID_TOMBSTONED` a reutilização da chave antiga.
- Recadastro com **nova** chave é permitido (conta nova, sem vínculo com a anterior).

### Pseudonimização

- `id_hash` = HMAC-SHA256(chave do servidor, `tombstone|v1|<id>`)
- `key_hash` = SHA-256(public_key)

O registro é público no GitHub; nenhum ID em texto claro nem chave pública são retidos no tombstone.

### Arquivos e configurações modificados

| Item | Tipo | Mudança |
|---|---|---|
| `worker.js` | código | `API_VERSION` → `1.3.0`; `TOMBSTONE_DOMAIN`; `hmacSha256Hex`; `nowIso`; 4 métodos novos em `RegistryState`; helpers `tombstoneIdHash`/`tombstoneGet`/`tombstonePut`/`purgeUserEphemera`; `handleUsersDelete`; rota `/v1/users/delete`; verificação de tombstone em `authenticate()` e `handleUsersRegister`; `deleted_users` em `normalizeRegistry` e `/v1/health`; endpoint listado em `/` |
| `registry.json` | dados | novo array `deleted_users` (criado sob demanda; leitura tolera ausência) |
| Binding `RG_STATE` | infra | nenhuma mudança de configuração; novas chaves `d:` no mesmo namespace |
| Secrets | infra | nenhum novo obrigatório; `TOMBSTONE_PEPPER` é opcional (fallback: `GITHUB_TOKEN`) |
| Rotas / DNS / cron | infra | nenhuma mudança |

---

## 3. Testado e aprovado

**Nada.** Nenhum teste foi executado. A execução em sandbox foi cancelada pelo usuário antes de produzir resultados.

---

## 4. Reprovado

**Nada.** Não houve execução, portanto não há reprovações.

---

## 5. Pendente

| # | Item | Bloqueio |
|---|---|---|
| P1 | Execução dos 11 testes obrigatórios | Requer autorização + ambiente isolado |
| P2 | Criação do Worker de homologação `qr-game-api-staging` | Requer autorização de criação de recurso |
| P3 | Configuração de `REGISTRY_PATH=qr-game/registry.test.json` no staging | Depende de P2 |
| P4 | Secret `GITHUB_TOKEN` no staging | Valor não acessível a este assistente |
| P5 | Deploy em produção | **Requer autorização expressa** — não solicitada |
| P6 | Atualização da documentação no repositório GitHub | Requer commit no repo (fora do escopo de ferramentas) |
| P7 | Validação end-to-end pelo app Android | Depende de P5 |

---

## 6. Limitações identificadas

1. **Não foi possível executar o código.** O Worker depende de `GITHUB_TOKEN` e de rede para `api.github.com`; o ambiente de execução deste assistente só alcança a API Cloudflare. Testes reais exigem deploy em Worker isolado.
2. **Espaço de IDs é pequeno (4–8 dígitos).** Qualquer hash de ID é brute-forçável em princípio; por isso o `id_hash` usa HMAC com segredo do servidor, e não SHA-256 simples.
3. **Rotação de `GITHUB_TOKEN` invalida `id_hash` antigos** se `TOMBSTONE_PEPPER` não for definido. Recomenda-se definir `TOMBSTONE_PEPPER` como secret dedicado e estável.
4. **Histórico Git retém versões anteriores.** Um commit antigo de `registry.json` continua contendo o ID e a chave pública. Mitigação implementada: o tombstone no Durable Object neutraliza a reativação. Eliminação do histórico exigiria reescrita de histórico (`git filter-repo`) e force-push — decisão operacional do proprietário, não executada.
5. **Logs do Worker** podem conter IP e caminho da requisição. Não contêm corpo nem chave. Retenção conforme plano da plataforma.
6. **`DELETE_IN_PROGRESS` consome o nonce.** O cliente precisa gerar novo nonce ao retentar.
7. **Exclusão exige a chave privada do dispositivo.** Não há recuperação de chave; usuários que perderam o dispositivo dependem do procedimento operacional manual (documentado em `API.md`).
8. **`registry.test.json` não foi verificado.** Este assistente não tem acesso ao conteúdo do repositório GitHub.

---

## 7. Entregáveis

| Arquivo | Conteúdo |
|---|---|
| `worker.js` | Código-fonte completo v1.3.0, sem segredos |
| `API.md` | Documentação técnica da API, incluindo o novo endpoint e o procedimento operacional |
| `ANDROID_INTEGRATION.md` | Os 12 itens de integração Android solicitados |
| `TEST_PLAN.md` | Matriz de 20 casos com status e evidências a coletar |
| `REPORT.md` | Este relatório |
