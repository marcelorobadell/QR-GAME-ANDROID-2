# 20 — Estado atual e matriz de rastreabilidade (14/12/2026)

**PARCIALMENTE CONCLUÍDO**. Referência de código e371f69b32ec6835585cae679867207099df88df, branch qa/security-hardening-20261214, repositório dietasmilenares/QR-GAME-ANDROID-2. Main 61648a8eae8a071d4a263c7186346ae71f283c65; develop 982068b9a685df05fbd6b7ee7eb2ce05a22d558f. QA 14 commits à frente da main. Sem release/merge. Inventário: 25 arquivos documentais/HTML, sendo 24 Markdown e um HTML de publicação.

## Estado técnico e CI
Android Kotlin/Compose Local-First, Room v4 (12 tabelas conforme docs/07), QR Friends via ECDSA P-256/HTTPS; backend/ Laravel legado desacoplado. app/build.gradle.kts: applicationId com.aistudio.qrcashgame.xkqzpm, versionName 1.0, versionCode 1, minSdk 24, targetSdk 36. Economia interna QR-COIN/U$-D/QR-XP sem resgate financeiro. Bridge AdMob staging, scanner Camera2/parser estrutural, exemplos debug, sem leitura automática ou SEFAZ online. Worker v1.2.0 contrato anterior, implantação não verificada nesta rodada; v1.3.0 candidato recebido em texto não homologado. Política HTML preparada, hospedagem não comprovada.

32 execuções históricas Actions. [CI atual 49334282873](https://github.com/dietasmilenares/QR-GAME-ANDROID-2/actions/runs/49334282873), job 151811669035: build, assinatura, suíte e uploads success; logs BUILD SUCCESSFUL. APK 16778928194, relatório 16781081365. Certificado descartável SHA-256 8e086f76fe2ed3a39b27e57273a5e9f5ab53d4204dcfdf697a5d5093607744d2; não garante update. Histórico docs/19: 64/64 run 49303197520; 69/69 run 49311619615 (5 SecurityHardeningTest). Seis métodos @Test hoje em SecurityHardeningTest. Último relatório individual não extraído: não presumir contagem nem homologação física. Não executar testes apenas por documentação.

## Segurança (numeração original docs/19)
| ID | Estado QA | Evidência/ação delimitada |
|---|---|---|
| 01.01 SEC-001 | Corrigido; CI verde | LocalBackupSnapshot.hasConsistentEconomy; teste backupRejectsUnbalancedLedgerAndCrossAccountCollisionWithoutOverwrite; compatibilidade backup real legado se necessário |
| 01.02 SEC-002 | Corrigido; CI verde | QrCashDaos ABORT, importEncryptedBackup, deleteActiveAccountLocally; teste colisão/isolamento; não repetir sem impacto |
| 01.03 SEC-003 | Corrigido; CI verde | LocalCryptoVault.computeWalletIntegrityDigest; hmacFailureNeverFallsBackOrDeletesKey; recuperação legada se necessária |
| 01.04 SEC-004 | Corrigido; CI verde | QrFriendsApiGateway 623/674, remoteAuthenticationRequiresExplicitBooleanAndMatchingId; contrato Worker real |
| 01.05 SEC-005 | Corrigido; CI verde | LocalCryptoVault 348–352/readBoundedBackup; invalidBackupKdfAndOversizedInputRejected; backup grande legítimo conforme impacto |
| 01.06 SEC-006 | Corrigido; CI verde | LocalCryptoVault 349–350, legacyPasswordKdfStillVerifies; desempenho/compatibilidade física |
| 01.07 SEC-007 | Corrigido no manifesto | AndroidManifest.xml 14–15, XML; comprovar transferência/manifesto do artefato alvo |
| 01.08 SEC-008 | Parcialmente mitigado | importEncryptedBackup; docs/18/19; portabilidade/revogação, backup obsoleto/cópias concorrentes |
| 01.09 SEC-009 | Parcialmente mitigado | LocalEcosystemRepository 218–226, PrivacyNotice; retenção/exclusão remota |
| 01.10 | Corrigido; revalidação específica | Manifesto 9–10; mínimo 01.02 com ressalva; biometria/inatividade sem confirmação |
| 01.11 | Bloqueado parcialmente | Auditoria Worker v1.3.0; código/configuração implantada e testes isolados não disponíveis |
| 01.12 | Parcial | HTTPS e redirects false; replay/rate-limit Worker a comprovar |
| 01.13 | Parcial | Gradle/manifesto/CI e inspeção anterior; dependências/advisories/Lint/release |
| 01.14 | Parcial | CI verde, recuperar relatório individual e delimitar lacunas |
| 01.15 | Aprovado histórico; analisar impacto | docs/18/19, mudanças em auth/backup/ledger; não repetir roteiro completo |
| 01.16 | CI confirmado; documentação parcial | runs 49311619615, 49334282873; consolidar evidências |
| 01.17 | Não homologado | Pendências acima, 02.02; encerrar somente após critérios |

## Homologações preservadas
docs/18: 9/9 aprovados por relato 13/12 no código 982068b; anotação 001 localização rotação aprovada 14/12 no afe637e5; anotação 002 backup aprovado no cenário original. Não afirmar nova aprovação no SHA atual. Análise de impacto por caso:
| ID QR Friends | Resultado original | Impacto/ação |
|---|---|---|
| 01 inicialização | Aprovado | mínimo 01.01 também aprovado; não repetir por documento |
| 02 conta inicial | Aprovado | KDF/auth alterados; aproveitar mínimo, validar cadastro específico só se lacuna |
| 03 cadastro indicado | Aprovado | gateway alterado; contrato real sem repetir fluxo integral |
| 04 recompensa indicado | Aprovado | ledger alterado; aproveitar CI, validar crédito específico se lacuna |
| 05 recompensa indicador | Aprovado | mesma análise de ledger/sync |
| 06 idempotência | Aprovado | fronteiras alteradas/concorrência conforme impacto |
| 07 persistência/offline | Aprovado | KDF/backup alterados; mínimo restauração, não prova novo cadastro offline |
| 08 rotação | Aprovado | verify/rotate estritos; UI aprovada; contrato/backup obsoleto se necessário |
| 09 backup | Aprovado após correção | ledger/KDF/isolamento alterados; mínimo restauração aprovada; avaliar legado/conflito/histórico específico |

Checklist mínimo docs/12 (distinto): 01.01 instalação/abertura aprovado; 01.02 aprovado com ressalva, biometria/inatividade não confirmadas; 01.03 câmera/galeria/duplicidade pulado; 01.04 fluxo fiscal/conversão/loja pendente; 01.05 navegação/estabilidade aprovado por relato; 01.06 restauração aprovado por relato. Quatro aprovações, duas pendências; SHA físico não comprovado. Preservar todos os resultados; reteste pontual somente quando justificado.

## Conformidade
| ID | Estado | Evidência/ação |
|---|---|---|
| 02.01 | Parcial | PrivacyNotice.kt, política preparada; hospedagem/canal/controlador a comprovar |
| 02.02 | REPROVADO integral; local observado | docs/publicacao/EXCLUSAO-DE-CONTA.md registro remoto inalterado; SecurityHardeningTest.localAccountDeletionRemovesOwnedRecordsAndKeysWithoutTouchingOtherAccount; Worker v1.3.0 0/20 testes declarados. Não repetir até correção/integração |
| 02.03 | Parcial | manifesto fonte; 16 KB do APK anterior; Lint/advisories/AAB alvo pendentes |
| 02.04 | Parcial | ScanScreen DEBUG, economia interna; SDK real ausente; fiscal/loja não homologado |
| 02.05 | Sem evidência suficiente | Play Console, pacote, versionCode, chave upload; não publicar |

## Inventário e limitações
24 Markdown identificados e 1 HTML. Leitura/triagem documental e confronto focal de segurança/exclusão/API/scanner/ads/manifesto/Gradle/CI; não declarar confronto individual exaustivo. Design, economia, Ads e recuperação receberam conferência estática complementar (ver abaixo); infraestrutura legada, todas as suítes individuais e evidências externas não integralmente confrontados. HTML de publicação lido, preservado sem publicar. Históricos 18/19/16 preservados. Atualizados 18 Markdown existentes; criado este documento.
- README.md — atualização pontual; histórico preservado.
- docs/01 - PROMPT DE CONTINUACAO.md — atualização pontual; histórico preservado.
- docs/02 - ARQUITETURA.md — atualização pontual; histórico preservado.
- docs/03 - ROADMAP.md — atualização pontual; histórico preservado.
- docs/04 - MAPEAMENTO FUNCIONAL.md — atualização pontual; histórico preservado.
- docs/07 - BANCO DE DADOS.md — atualização pontual; histórico preservado.
- docs/08 - DOCUMENTACAO API.md — atualização pontual; histórico preservado.
- docs/09 - SEGURANCA.md — atualização pontual; histórico preservado.
- docs/11 - CONFORMIDADE GOOGLE PLAY.md — atualização pontual; histórico preservado.
- docs/12 - CHECKLIST DE HOMOLOGACAO.md — atualização pontual; histórico preservado.
- docs/13 - REGISTRO DE IMPLEMENTACOES.md — atualização pontual; histórico preservado.
- docs/14 - PENDENCIAS.md — atualização pontual; histórico preservado.
- docs/15 - DECISOES TECNICAS.md — atualização pontual; histórico preservado.
- docs/16 - CONTROLE DE VERSOES.md — atualização pontual; histórico preservado.
- docs/17 - BUILD DEBUG CI.md — atualização pontual; histórico preservado.
- docs/18 - HOMOLOGACAO FISICA 2026-12-13.md — atualização pontual; histórico preservado.
- docs/19 - AUDITORIA DE SEGURANCA.md — atualização pontual; histórico preservado.
- docs/publicacao/EXCLUSAO-DE-CONTA.md — atualização pontual; histórico preservado.
- docs/00, 05, 06, 10 e RECUPERACAO-QR-FRIENDS — atualizados após conferência estática complementar de configuração, temas, textos, economia, staging Ads e recuperação; homologação não inferida.
- docs/publicacao/AUDITORIA-WORKER-1.3.0.md — atualizado com referência de continuidade; fonte implantada indisponível.
- docs/publicacao/qr-game-privacy.html — artefato de publicação preservado.

## Governança
Ler este documento, docs/18, 19, 12, 11 e 17 antes de propor testes. Recuperar evidência antes de reexecutar; justificativa individual por alterações diretas/indiretas, dependências, ambiente, exigência formal. Registrar atividade, motivo, arquivos, commit, testes/resultados/evidências, impacto sobre validações e pendências. Não encerrar atividade com documentação obrigatória desatualizada. Prioridade técnica autorizável: exclusão integral 02.02, Worker isolado e integração; depois segurança residual, assinatura, publicação e decisões produto/SDK. Nenhum código alterado por intenção desta auditoria. Auditoria integral pendente de confronto detalhado, evidências externas e relatório CI individual. Não declarar 100%.

## Complemento documental — 14/12/2026
Referência de documentação anterior 0461f11dccbec9a8de7d91f044699155bec9cc75; código auditado continua e371f69. Conferência de EconomyRulesConfig.kt, EconomyModels.kt, Color.kt, Theme.kt, Type.kt, CurrencyVisuals.kt, SplashOnboardingScreens.kt, AdMobCoordinator.kt, app/build.gradle.kts e PortableEcdsaKeyProvider.kt. Confirmados: regras econômicas e catálogo; ofertas demonstrativas apenas debug; tokens e fontes, textos do onboarding; Ads staging sem SDK e configurações padrão por formato; armazenamento ECDSA portátil e limites KDF/backup. A política HTML foi lida integralmente, sem publicação e sem evidência de hospedagem/canal operacional. Foram atualizados os seis Markdown restantes do inventário inicial e este documento central; total acumulado 24 Markdown preexistentes atualizados e um novo. Não confundir cobertura dos arquivos com comprovação exaustiva de cada item. Permanecem limitações externas e evidências individuais não recuperadas; nenhuma necessidade de repetir testes só para atualizar documentos.
