# 10.01 — Consolidação das pendências e evidências

14/12/2026. Atividade iniciada por autorização expressa do proprietário nesta rodada. Escopo: documentação e confronto focal das evidências e código, sem correções funcionais, novos testes, merge ou alteração de produção. Base QA `6da0df0d369a7d8fac432e211c4680f791e8fda5`; Worker blob 7d0bab49294b8b0af9272e2d5c1e92ebe293552a; Android homologado no commit 15b417cfec6a4ab1eb6c6a47b26463d6d21b517e; alterações documentais posteriores preservadas. Repositório ativo marcelorobadell/QR-GAME-ANDROID-2. Main 61648a8eae8a071d4a263c7186346ae71f283c65, develop 982068b9a685df05fbd6b7ee7eb2ce05a22d558f.

## 1. Evidências preservadas e resultados físicos
37/37 regressões simuladas Worker v1.3.2 (12 aprovações históricas adicionais preservadas, não reexecutadas); 33/33 testes reais API em homologação; 74/74 testes Android, 12 suítes, sem falhas/ignorados, [run 49395767345](https://github.com/marcelorobadell/QR-GAME-ANDROID-2/actions/runs/49395767345). APK QA assinado com chave descartável de CI; não comprova atualização sobre instalação existente. [Evidência real do Worker](../cloudflare-worker/RESULTADO-HOMOLOGACAO-ETAPAS-05-07.md), [integração Android](21%20-%20INTEGRACAO%20ANDROID%20V1.3.2.md).
 
| Teste físico | Estado | Evidência e limitação |
|---|---|---|
| 01 instalação e abertura | Aprovado | Relato proprietário, APK QA |
| 02 cadastro | Aprovado | Registro remoto conferido, chave pública e ID; contas final 32/33 sem indicador |
| 03 autenticação e sessão | Aprovado com ressalva | Login da teste02 bem-sucedido; primeira conta apresentou usuário/senha inválidos, causa não comprovada |
| 04 duplicidade | Aprovado no mesmo aparelho | Bloqueio local; unicidade entre instalações e concorrência pendentes |
| 05 cadastro indicado | Aprovado | Vínculo final 33 → 34 confirmado no JSON |
| 06 recompensas | Aprovado | 5 U$-D virtuais para cada lado, relato proprietário |
| 07 idempotência | Aprovado | Saldo permaneceu igual após sincronização, relato proprietário |
| 08 rotação | Aprovado | Alteração da chave pública no registro, saldo preservado; rejeição da chave anterior comprovada em testes da API, não repetida fisicamente |
| 09 exclusão offline | Dispensado | Decisão expressa; não executado nem contado como aprovado |
| 10 retomada pós-reconexão | Dispensado | Decisão expressa; manter proteções já testadas |
| 11 exclusão integral indicada | Aprovado | Confirmação relatada e remoção remota final 34, revogação e anonimização |
| 12 anonimização | Aprovado no escopo | JSON anonimizado, recompensa mantida; apresentação de identificador local não verificada |
| 13 isolamento | Aprovado | Perfil, histórico, carteira e funções da outra conta preservados por relato |
| 14 ID revogada | Aprovado | Mensagem de não reutilização e ausência da ID revogada no JSON; nome de usuário local reutilizável com nova ID |
| 15 limpeza das contas de teste | Parcial/pendente | Exclusões final 33 após rotação e 99999999 comprovadas; final 32 permanece ativa. Login recusado não prova exclusão local. Última orientação do proprietário exclui este teste da aprovação |
| 16 auditoria final | Aprovado com ressalva | Health 200, isolamento e deploy preservado; conta residual não eliminada |

**13 aprovados no escopo (incluindo ressalvas), 2 dispensados, 1 parcial/pendente.** Não transformar dispensas em aprovações nem declarar 02.02 integralmente encerrada. Auditoria anterior: blob 04c52963ef1a030bc5abc3929049376f4a568a93; 1 usuário residual, 2 eventos anonimizados (ambos os IDs nulos), 5 revogações, schema 2; request_id f4913138-bf39-428f-9849-1e8c195eb581; Preview 1ecccd1c-8ecf-4bda-a1fc-f31793328bd8 e produção f7bbeed6-a86b-490c-98dd-5026fcba2fe6. Não repetir health ou testes anteriores nesta atividade documental; reconferir quando pertinente.

## 2. Matriz de pendências e destino
| Identificador | Classificação e evidência | Destino |
|---|---|---|
| E10-001 | Requisito do proprietário: ID global e persistente. Worker.js 877–908 verifica assinatura, revogação e existência dentro de mutateRegistry; 718 em diante serializa/escreve com controle de conflito. Android LocalEcosystemRepository 459–471 e 548–562 distingue duplicidade local e consulta remota. 548–570 e 630–646 permitem criação local com registro pendente/falha, inclusive pré-validação sem rede. Lacuna concreta de garantia de identidade global antes de liberar uso; concorrência real e duas instalações não comprovadas. | 10.02; correção 10.07 conforme resultado |
| E10-002 | Requisito novo: bloquear uso sem internet. ConnectivityObserver.kt 19–47 acompanha rede; QrCashViewModel.kt 175–188 observa restauração para sincronização; MainActivity não apresentou gate global na triagem focal. Cadastro admite offline (evidência E10-001). Verificar início, perda durante uso, conectividade efetivamente validada, reconexão e proteção de operações em trânsito. | 10.03 |
| E10-003 | Divergência comprovada entre relato de exclusão e registro remoto residual; causa e remoção local não comprovadas. LocalEcosystemRepository 2816–2860 contém fases DELETION_PENDING/CONFIRMED e confirmação antes de limpar; gateway deletePlayer e ViewModel vinculam fluxo. Preservar chave/estado, investigar identidade/login sem apagar manualmente JSON. | 10.04 |
| E10-004 | Privacidade: Worker 1093–1116 anonimiza vínculos e mantém tombstones; gateway 538–550 pula evento anonimizado, sem crédito novo, mas isso isoladamente não comprova remoção de identificador previamente salvo no histórico local. PrivacyNotice.kt 11–15 e MainActivity 479 descrevem registro público e procedimento anterior; conferir visibilidade real de produção, política, canal externo, logs, backups, Git e retenção. | 10.05 |
| E10-005 | Infraestrutura: presença de token/pepper e health staging comprovados anteriormente, credencial efetiva de produção ainda não confirmada; alteração anterior do segredo de produção e exposição de token de teste exigem revisão/rotação autorizada. URL de Preview pública. | 10.06 |
| E10-006 | Validação complementar: auditoria histórica docs/19, docs/20, docs/14 mantém SEC-008/009, 01.08/09, 01.11–01.17, biometria/inatividade, dependências, Lint e compatibilidade como cobertura parcial conforme escopo. Não reabrir SEC-001–007 já corrigidos sem evidência de impacto. | 10.05–10.09 conforme risco/impacto |
| E10-007 | Candidato de distribuição: assinatura CI descartável, migrações/legados e atualização não comprovados no artefato final; política e canal externo de exclusão, controlador e retenção a confirmar. Verificar manifesto mesclado, 16 KB no artefato-alvo, dependências e conformidade sem inferir aprovação Play. | 10.05, 10.08, 10.09 |
| E10-008 | Pendências históricas fora do escopo QR Friends: Ads/UMP real, leitura automática/fiscal, regras econômicas ainda não decididas, câmera/galeria/loja, política pública e AAB/Google Play. Não ampliar automaticamente escopo; classificar impacto/bloqueios aplicáveis à distribuição pretendida e solicitar decisões necessárias. | 10.08–10.10; publicação separada |

**Prioridade proposta:** E10-001 a E10-005 antes de preparar versão definitiva; avaliar E10-006 a E10-008 no escopo e portões correspondentes. Prioridade é decisão de planejamento, não diagnóstico de vulnerabilidade adicional. Não alterar a economia virtual nem reintroduzir dinheiro real/PIX.

## 3. Rastreabilidade e continuidade
- [Observação ID global](https://github.com/marcelorobadell/QR-GAME-ANDROID-2/pull/1#issuecomment-7715126137)
- [Diretriz internet](https://github.com/marcelorobadell/QR-GAME-ANDROID-2/pull/1#issuecomment-7715287569)
- [Auditoria física consolidada](https://github.com/marcelorobadell/QR-GAME-ANDROID-2/pull/1#issuecomment-7715650247)
- Documentos confrontados: docs/01, 11, 14, 19, 20, 21 e 22; trechos focais Worker, LocalEcosystemRepository, QrFriendsApiGateway, ConnectivityObserver, MainActivity, ViewModel e PrivacyNotice no SHA indicado. Não é auditoria exaustiva de todo código, conformidade ou segurança.
- **10.01 concluída:** resultados, requisitos, ressalvas, evidências e pendências classificados e encaminhados. Não significa resolução dos achados.
- Próxima atividade: **10.02 — Unicidade global das IDs numéricas**. Validar autoridade remota, persistência, concorrência e comportamento Android com dados fictícios, sem modificar produção; registrar lacunas e correções necessárias. Aguardar orientação do proprietário conforme execução por etapas.
- Progresso: 1/12 atividades da Etapa 10. Nenhuma alteração funcional, infraestrutura, credencial, dados ou publicação nesta rodada. Histórico preservado; não solicitar novamente ZIP nem repetir testes sem impacto.
