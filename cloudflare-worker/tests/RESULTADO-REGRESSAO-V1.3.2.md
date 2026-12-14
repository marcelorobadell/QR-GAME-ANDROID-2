# Complemento da etapa 04 — correção X20 e política definitiva T15

14/12/2026. Autorização do proprietário registrada na conversa. Worker candidato v1.3.2, commit `ab7fb50574457dc2936b645250895f8bea2882f8`, blob Git `7d0bab49294b8b0af9272e2d5c1e92ebe293552a`, SHA-256 `4cd64a5407d32b813b16d9dfb69feb34c354d41a1a3b6f093b5ae99016274548`. [Run 49359114795](https://github.com/dietasmilenares/QR-GAME-ANDROID-2/actions/runs/49359114795), job 151900967505: success; Node v22.23.5; TAP 625,837687 ms. Execução simulada com WebCrypto real, DO e Contents API simulados, sem credenciais ou dados de produção.

## Resultado
37 testes selecionados por impacto, 37 aprovados, zero reprovados, zero ignorados na execução. Inclui X20, T15, X04 e oito adversariais X22–X29. Critério T15 definitivamente alterado para 409 ID_TOMBSTONED, conforme decisão de não reutilizar IDs excluídos, inclusive com nova chave. A prova de linhagem autenticada por HMAC permite reconciliar backup anterior a rotação comprovada e preserva a recusa de chave desconhecida, adulteração ou criação divergente. Rotações antigas sem prova, perda simultânea de revogação e backup ou troca de segredo exigem reconciliação administrativa, não inferência.

| ID | Cenário | Resultado v1.3.2 |
|---|---|---|
| T01 | exclusão autenticada | APROVADO SIMULADO |
| T02 | assinatura inválida | APROVADO SIMULADO |
| T03 | terceiros | APROVADO SIMULADO |
| T04 | três indicações preservadas com lado nulo | APROVADO SIMULADO |
| T05 | preservar terceiros e limpar somente referred_by órfão | APROVADO SIMULADO |
| T06 | repetição autenticada sem novo commit | APROVADO SIMULADO |
| T07 | falha escrita e retentativa pendente | APROVADO SIMULADO |
| T08 | exclusões concorrentes | APROVADO SIMULADO |
| T09 | autenticação após exclusão | APROVADO SIMULADO |
| T10 | backup anterior com DO preservado | APROVADO SIMULADO |
| T11 | integridade e tombstone pseudonimizado | APROVADO SIMULADO |
| T12 | replay nonce inclusive exclusão | APROVADO SIMULADO |
| T14 | recadastro chave antiga | APROVADO SIMULADO |
| T15 | recadastro nova chave definitivamente proibido | APROVADO SIMULADO |
| T16 | idempotência com corpo distinto | APROVADO SIMULADO |
| T20 | registro sem campos monetários | APROVADO SIMULADO |
| X01 | cache não autentica pedido sem prova | APROVADO SIMULADO |
| X02 | registro repetido e escopo separado por operação | APROVADO SIMULADO |
| X03 | falha após persistir registro, antes da resposta | APROVADO SIMULADO |
| X04 | conflito CAS revalida chave de titular | APROVADO SIMULADO |
| X05 | ID indisponível após perda DO com tombstone persistido | APROVADO SIMULADO |
| X08 | perda DO com tombstone no registro | APROVADO SIMULADO |
| X09 | rotação e repetição por chave antiga | APROVADO SIMULADO |
| X10 | rotação concorrente com exclusão | APROVADO SIMULADO |
| X14 | health raiz e envelope compatíveis | APROVADO SIMULADO |
| X15 | sync de terceiro mantém evento anonimizado | APROVADO SIMULADO |
| X19 | USER_NOT_FOUND nunca confirma exclusão | APROVADO SIMULADO |
| X20 | restaurar backup com chave anterior à rotação e revogação | APROVADO SIMULADO |
| X21 | ausência de confirmação após leitura inconsistente | APROVADO SIMULADO |
| X22 | múltiplas rotações e reconciliação do backup mais antigo | APROVADO SIMULADO |
| X23 | chave desconhecida restaurada após exclusão não é removida | APROVADO SIMULADO |
| X24 | reconciliação com prova no registro após perda DO | APROVADO SIMULADO |
| X25 | histórico ativo adulterado falha fechado | APROVADO SIMULADO |
| X26 | tombstone adulterado não autoriza reconciliação sem DO | APROVADO SIMULADO |
| X27 | chave predecessora não autentica nova exclusão | APROVADO SIMULADO |
| X28 | mesma chave ancestral com criação divergente não é removida | APROVADO SIMULADO |
| X29 | rotação não persistida não cria prova de sucessão | APROVADO SIMULADO |

## Preservação de evidências
Os 12 casos T13, T17, T18, T19, X06, X07, X11, X12, X13, X16, X17, X18 mantêm aprovação simulada no candidato v1.3.1, [run 49357989566](https://github.com/dietasmilenares/QR-GAME-ANDROID-2/actions/runs/49357989566), por não serem selecionados para regressão específica: janela temporal, método/content-type/limite de taxa, registro ausente/corrompido, paginação, tamanho de corpo, configuração e TTL/indisponibilidade DO. Não afirmar execução de 49/49 no novo candidato: 37 aprovados nesta versão e 12 históricos preservados por escopo. O relatório original RESULTADO-ETAPA-04.md mantém a reprovação histórica X20 e T15 não executado na primeira rodada.

## Portão e limites
Portão simulado da etapa 04 atendido no escopo selecionado e evidências preservadas. Próxima etapa 05: preparar ambiente isolado somente mediante autorização expressa, sem implantação ou produção. A execução simulada não comprova semântica real do DO, isolamento, durabilidade, alarmes, concorrência em Cloudflare, nem compatibilidade Android/recompensas. CW-005/006/007/008/011 permanecem com dependências de integração, configuração, privacidade, retenção e atendimento; CW-003 tem correção simulada, ainda requer staging e reconciliação operacional. A exclusão integral 02.02 permanece reprovada no histórico físico até homologação integrada. O CI Android adicional [49359135822](https://github.com/dietasmilenares/QR-GAME-ANDROID-2/actions/runs/49359135822) foi acionado automaticamente por pull_request e concluiu success; não foi solicitado manualmente nem usado como substituto da homologação física. Nenhum código Android, Cloudflare, registro real, main ou produção alterado. Commit documental [skip ci].
