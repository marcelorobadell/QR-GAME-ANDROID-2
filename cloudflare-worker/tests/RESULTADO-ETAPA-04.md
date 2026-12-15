# Relatório de execução — etapa 04 (simulação do Worker v1.3.1)

Data: 14/12/2026. Execução autorizada pelo proprietário. Código Worker blob Git `8be34eba575ec5b1e631b270906fcf97f50ca7fd`, SHA-256 `a5a9a8428889f053fc85bba81f29e116171aeb288dd191f8d5da659f14718a23`. Commit da suíte `25b6ad19f341a5c156b2ace9c1d429fa9becfb64`. [Run 49357989566](https://github.com/dietasmilenares/QR-GAME-ANDROID-2/actions/runs/49357989566), job 151896967751, conclusão **failure**, Node v22.23.5, duração TAP 532,137 ms. Comando `node --test --test-concurrency=1 cloudflare-worker/tests/worker.test.mjs`. Evidência: log do job, resultado TAP e diagnósticos sanitizados por caso. Não houve teste contra Cloudflare/GitHub reais, deploy, alteração de registro real ou código Android. Testes executados em runner GitHub com WebCrypto real e mocks de Durable Object/Contents API. Nenhuma credencial de produção utilizada.

## Resultado
41 cenários declarados; 40 executados; 39 aprovados; 1 reprovado (X20); 1 ignorado deliberadamente (T15, política de reutilização de ID ainda pendente). Matriz original: 19/20 aprovados em simulação, 1 pendente; complementares: 20/21 aprovados, 1 reprovado. T01–T20 originais v1.3.0 não foram executados naquele candidato; os resultados abaixo referem-se exclusivamente ao novo v1.3.1 e critérios reconciliados em CONTRATO-CANDIDATO.md.

| ID | Cenário | Resultado |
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
| T13 | timestamp fora da janela | APROVADO SIMULADO |
| T14 | recadastro chave antiga | APROVADO SIMULADO |
| T15 | recadastro nova chave: decisão de produto pendente | PENDENTE / NÃO EXECUTADO |
| T16 | idempotência com corpo distinto | APROVADO SIMULADO |
| T17 | Content-Type incorreto | APROVADO SIMULADO |
| T18 | GET em delete | APROVADO SIMULADO |
| T19 | limite cinco por minuto | APROVADO SIMULADO |
| T20 | registro sem campos monetários | APROVADO SIMULADO |
| X01 | cache não autentica pedido sem prova | APROVADO SIMULADO |
| X02 | registro repetido e escopo separado por operação | APROVADO SIMULADO |
| X03 | falha após persistir registro, antes da resposta | APROVADO SIMULADO |
| X04 | conflito CAS revalida chave de titular | APROVADO SIMULADO |
| X05 | bloqueio conservador provisório para nova chave | APROVADO SIMULADO |
| X06 | registro ausente não é criado | APROVADO SIMULADO |
| X07 | registro corrompido não é sobrescrito | APROVADO SIMULADO |
| X08 | perda DO com tombstone no registro | APROVADO SIMULADO |
| X09 | rotação e repetição por chave antiga | APROVADO SIMULADO |
| X10 | rotação concorrente com exclusão | APROVADO SIMULADO |
| X11 | cursor composto com timestamps iguais | APROVADO SIMULADO |
| X12 | corpo UTF-8 multibyte excede bytes | APROVADO SIMULADO |
| X13 | sem pepper, sem DO, staging caminho real | APROVADO SIMULADO |
| X14 | health raiz e envelope compatíveis | APROVADO SIMULADO |
| X15 | sync de terceiro mantém evento anonimizado | APROVADO SIMULADO |
| X16 | TTL de nonce e idempotência na leitura | APROVADO SIMULADO |
| X17 | limpeza programada simulada | APROVADO SIMULADO |
| X18 | DO inacessível limita antes de rede | APROVADO SIMULADO |
| X19 | USER_NOT_FOUND nunca confirma exclusão | APROVADO SIMULADO |
| X20 | restaurar backup com chave anterior à rotação e revogação | REPROVADO SIMULADO |
| X21 | ausência de confirmação após leitura inconsistente | APROVADO SIMULADO |

## X20 — falha de reconciliação após restauração de backup anterior à rotação
Sequência observada: rotação (200, commit sintético 1); exclusão pela nova chave (200, deleted:true/completed:true, commit sintético 2); restauração de registro antigo no mock; autenticação com chave anterior rejeitada (401 ACCOUNT_DELETED, request_id dc872ca6-929a-4400-8228-45eefda2327b); nova solicitação de exclusão assinada pela chave revogada mais recente retorna 409 IDENTITY_CHANGED (request_id 05b6ecae-2e45-44cc-bca7-b871edea8e82), quando o cenário exige 200 com remoção efetivamente comprovada. Diagnóstico final: cinco usuários, três eventos e zero tombstones no JSON restaurado; tombstone no DO mantém revogação. Não há falso sucesso nem reativação observada, mas a reconciliação permanece bloqueada. A comparação da chave pública restaurada com a chave do tombstone rejeita a geração anterior. Não retirar indiscriminadamente a verificação de identidade: isso comprometeria X04 (conflito CAS com mudança de chave). Proposta: mecanismo de geração/histórico de chaves revogadas e/ou procedimento de reconciliação autenticada que diferencie backup conhecido de identidade distinta, com prova persistente, proteção de terceiros e testes específicos. Não houve correção do Worker nesta etapa; aguardar autorização. Revalidar X20 e casos impactados T07/T10/T14/X04/X08/X09/X10/X19/X21, sem repetir indiscriminadamente os demais.

## T15 — decisão ainda pendente
T15 original espera recadastro com nova chave (201). O contrato candidato bloqueia provisoriamente reutilização de IDs; X05 confirmou esse bloqueio em simulação. T15 não executado, não aprovado, não reprovado. A aprovação da suíte não equivale a escolha definitiva do proprietário sobre reutilização. Se autorizada, alterar contrato, isolamento por geração e testes pertinentes.

## Limites e ocorrências operacionais
- Mocks não reproduzem isolamento, eviction, persistência, gates, concorrência real, alarmes e rede Cloudflare; staging e integração Android continuam pendentes. X15 comprova somente payload remoto de evento anonimizado; não comprova crédito legítimo no aplicativo.
- A suíte foi executada no runner GitHub (e é reproduzível localmente), pois o conector GitHub não fornece passagem direta do arquivo privado ao Node do ambiente local. Não declarar execução local independente.
- O push da suíte acionou também o CI Android por evento pull_request, run [49357999634](https://github.com/dietasmilenares/QR-GAME-ANDROID-2/actions/runs/49357999634), em andamento na consulta. Não houve despacho manual nem alteração do workflow Android. Não utilizar essa execução como justificativa para repetir testes anteriores. Commit documental utiliza [skip ci] para evitar nova execução desnecessária.
- Nenhuma implantação, configuração administrativa, teste com dados reais ou homologação física foi iniciada. Os 70/70 testes Android e 9/9 homologações QR Friends anteriores são preservados por escopo. CW-003 continua aberto; CW-005/006/007/008/011 mantêm dependências; 02.02 segue reprovada no histórico físico. Não avançar ao staging até tratamento de X20 e definição de T15 ou portão expressamente reconciliado.

**Estado da etapa 04:** execução simulada concluída; portão de aprovação não atingido. Próxima ação recomendada: autorização para corrigir X20, definir política de reutilização do ID e executar somente regressões justificadas.
