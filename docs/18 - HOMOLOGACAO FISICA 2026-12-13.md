# 18 — Registro de homologação física QR Friends (13/12/2026)

## Base e evidências

- Repositório: `dietasmilenares/QR-GAME-ANDROID-2`. Commit de código homologado: `982068b9a685df05fbd6b7ee7eb2ce05a22d558f`. Consolidação por fast-forward em main em 13/12/2026, com develop preservada.
- [CI da versão homologada](https://github.com/dietasmilenares/QR-GAME-ANDROID-2/actions/runs/49122347198) e [CI pós-consolidação](https://github.com/dietasmilenares/QR-GAME-ANDROID-2/actions/runs/49158676776): concluídos com sucesso (assembleDebug, apksigner, upload APK, suíte JVM/Robolectric).
- Resultados manuais são declarações e capturas apresentadas pelo proprietário durante a sessão; não são logs ADB independentes. Testes conduzidos em instalações/instâncias Android; quantidade de aparelhos físicos distintos não comprovada. Não armazenar arquivos de backup, credenciais ou identificadores de teste desnecessários nesta documentação.

## Roteiro executado

| Teste | Resultado relatado | Evidência/resumo |
|---|---|---|
| 01 — Inicialização | Aprovado | Aplicativo abriu normalmente. |
| 02 — Conta inicial | Aprovado | Cadastro local e QR Friends ativo. |
| 03 — Cadastro indicado | Aprovado | Segunda conta cadastrada com indicador validado. |
| 04 — Recompensa do indicado | Aprovado | 5 U$-D após confirmação. |
| 05 — Recompensa do indicador | Aprovado | Sincronização e crédito de 5 U$-D. |
| 06 — Idempotência | Aprovado | Sincronizações repetidas sem aumento indevido de saldo. |
| 07 — Persistência e acesso offline | Aprovado | Reabertura e acesso sem conexão confirmados; não comprova novo cadastro offline. |
| 08 — Rotação | Aprovado | Mensagem de rotação segura, nova sincronização e saldo preservado na versão anterior à correção do backup. |
| 09 — Backup e recuperação | Aprovado após correção | Primeira execução: dados locais recuperados, autenticação remota falhou por ausência de chave. Reteste na versão corrigida: contas de teste importadas, indicação vinculada, recompensa confirmada; novo backup da conta indicadora restaurado, conta ativa, sincronização bem-sucedida e saldo de 5 U$-D mantido. |

**Resultado: 9/9 aprovados no roteiro funcional relatado.** A confirmação final específica do histórico de indicação após restauração não foi explicitada separadamente, embora o vínculo e a recompensa tenham sido confirmados antes do backup. A ausência de duplicação refere-se ao cenário executado, não a todos os cenários possíveis.

## Anotações do bloco

- 001 — Transferir Rotacionar Chave de QR Friends para Configurações → Segurança. Pendente em 13/12; concluída e aprovada em 14/12 conforme atualização abaixo.
- 002 — Backup integral com identidade criptográfica. Implementado e aprovado no cenário do teste 09; ver [recuperação](RECUPERACAO-QR-FRIENDS.md).

## Limites e próximos passos

A aprovação não equivale a release de produção. Revisar segurança de chaves copiáveis, backups obsoletos, conflitos, recuperação/revogação, privacidade, Google Play, AdMob/UMP, matriz Android, demais módulos e AAB assinado. Manter U$-D como unidade virtual própria, sem equivalência com dólar ou conversão em dinheiro real. Nenhum Worker ou registro remoto foi modificado pela consolidação documental; nenhuma publicação efetuada.

## Atualização posterior — 14/12/2026

Anotação 001 implementada: Rotacionar Chave agora em Configurações → Segurança. Commit de código `afe637e5a173e282beb4fd5748a2da74f0ed9fdc`; [CI 49211875682](https://github.com/dietasmilenares/QR-GAME-ANDROID-2/actions/runs/49211875682) concluído com sucesso (APK debug, verificação de assinatura e testes unitários/Robolectric); aprovação física da nova localização relatada pelo proprietário em 14/12/2026. A aprovação original dos nove testes em 13/12 permanece histórica; não se presume execução de novos cenários criptográficos além da aprovação da alteração informada.

## Validade na QA
Preservar nove resultados e aprovação da localização de rotação no escopo original. Mudanças posteriores em cofre, ledger, backup, auth e sync afetam potencialmente 02–09; delimitar revalidação a caminhos alterados/dependências aproveitando CI e relatos do mínimo (docs/12). Não repetir inicialização por mudança documental. SHA físico atual não comprovado. [Estado atual e rastreabilidade](20%20-%20ESTADO%20ATUAL%20E%20RASTREABILIDADE.md).
