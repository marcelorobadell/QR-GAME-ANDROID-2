# 01 — Prompt de Continuação (Handover Técnico)

Este documento permite retomar o desenvolvimento exatamente do ponto atual sem perda de contexto.

## Estado Atual — homologação atualizada em 14/12/2026
- **Integração Definitiva QR Friends (`qr-game-api` v1.2.0):** Concluída sobre `https://qr-game-api.dietasmilenares.workers.dev` com `QrFriendsCrypto` (ECDSA P-256 com chave portátil cifrada por AES do `AndroidKeyStore` e suporte legado, SEC1 87 chars, IEEE P1363 64 bytes, assinatura canônica `QRGAME-V1`), `QrFriendsApiGateway` (`HttpsUrlConnectionTransport`), `ConnectivityObserver`, rotação resiliente de chaves (`/v1/auth/rotate-key` + recuperação via `/v1/auth/verify`), pré-validação (`/v1/users/check`, `/v1/referrals/validate`), healthcheck estrito na raiz do JSON (`/v1/health`) e sincronização paginada/idempotente (`/v1/referrals/sync`) creditando **`+5 U$-D` para indicador (`referrer`) e indicado (`referee`)** em `referral.created`.
- **Arquitetura Local-First & Banco Room v4 Preservados:** Tudo o mais permanece 100% Local-First com `EconomyRulesConfig`, `LocalCryptoVault`, `LocalAuthStore` / `UserPreferencesStore`, `QrCashDatabase` v4 (`12` tabelas `local_*` + `MIGRATION_1_2` + `MIGRATION_2_3` + `MIGRATION_3_4` não destrutivas) e `LocalEcosystemRepository` atômico (`@Transaction` + `Mutex` de sincronização + auditoria de legados e complemento idempotente de `referee`).
- **Segurança & Higiene:** sem segredos estáticos no APK. Backup esquema 2 inclui chave ECDSA recuperável e eventos de indicação em envelope AES-256-GCM/PBKDF2; mínimo 12 caracteres para chave portátil. Chaves antigas não exportáveis exigem rotação enquanto disponíveis. Backups sem chave não recuperam identidade perdida. Arquivo e senha juntos permitem copiar a identidade; rotação invalida a chave antiga.
- **Verificação:** CI debug e testes aprovados em develop e main para o commit `982068b9a685df05fbd6b7ee7eb2ce05a22d558f`. Homologação física do roteiro QR Friends: 9/9 aprovados segundo relato do proprietário (ver [registro](18%20-%20HOMOLOGACAO%20FISICA%202026-12-13.md)).

- **Anotação 001:** concluída e aprovada. A ação Rotacionar Chave está em Configurações → Segurança, com confirmação/cancelamento, estado da chave e aviso de novo backup. Commit de código `afe637e5a173e282beb4fd5748a2da74f0ed9fdc`; [CI 49211875682](https://github.com/dietasmilenares/QR-GAME-ANDROID-2/actions/runs/49211875682) concluído com sucesso (APK debug, verificação de assinatura e testes unitários/Robolectric); aprovação física da nova localização relatada pelo proprietário em 14/12/2026. A anotação 002 (backup integral) foi aprovada no teste 09 em 13/12. Não reabrir essas tarefas como pendências sem evidência de regressão.
- **Baseline:** branch principal `main`, código homologado `afe637e5a173e282beb4fd5748a2da74f0ed9fdc`; os commits documentais posteriores não alteram o código executável. `develop` permanece preservada como referência anterior à Anotação 001. Não realizar merge reverso ou exclusão sem autorização.

## Auditoria de segurança — primeira rodada registrada em 14/12/2026

Consultar obrigatoriamente [19 — Auditoria de Segurança](19%20-%20AUDITORIA%20DE%20SEGURANCA.md). Nove achados SEC-001 a SEC-009, quatro de prioridade alta preliminar (integridade do backup, isolamento entre contas, HMAC e validação da autenticação remota). Nenhuma correção de segurança foi aplicada nesta rodada. CI da baseline `233f8c9b79441277d26610400802bb1feda4ab3c` aprovado, sem equivaler a auditoria final. Worker v1.2.0, dependências transitivas e AAB release ainda exigem revisão. Retomar pela validação e correção autorizada dos achados, sem repetir tarefas homologadas sem motivo de regressão.

## Próximas Etapas Autorizáveis (ver docs/14)
1. Revisar segurança do backup, consistência de restauração, assinatura release, privacidade, conformidade Google Play e AdMob/UMP; não confundir o roteiro QR Friends aprovado com homologação universal.
2. Resolver pendências de produto/SDKs mediante autorização. Anotações 001 e 002 encerradas nos cenários aprovados; manter testes de regressão.
3. Gerar AAB release assinado somente após revisão das configurações e autorização; não publicar automaticamente.

## Instruções para Próxima Sessão
1. Consultar `docs/08 - DOCUMENTACAO API.md`, `docs/13 - REGISTRO DE IMPLEMENTACOES.md`, `docs/14 - PENDENCIAS.md` e `docs/15 - DECISOES TECNICAS.md` antes de codificar.
2. Nunca enviar registros fictícios para a API de produção durante testes automatizados; nunca incorporar tokens GitHub/PATs/`SELFTEST_KEY`/`APP_KEY` no APK; nunca reintroduzir PIX/saques.
3. Nunca usar `fallbackToDestructiveMigration()` no Room nem desativar testes no CI ou alterar `applicationId` / `signingConfigs`.

## Restrições de continuidade

- Retomar pela revisão de segurança e conformidade pré-publicação, preservando o código homologado e as decisões de economia virtual. Não tratar U$-D como dólar ou dinheiro real.
- A aprovação física da Anotação 001 refere-se à alteração de interface solicitada; não presumir nova execução detalhada de rotação, revogação ou restauração após rotação. Testes automatizados de confirmação/cancelamento e proteção contra chave ausente aprovados no CI.
- Não publicar, alterar assinatura de produção, Worker ou registro remoto sem autorização. Não registrar senhas, chaves privadas ou backups de teste em documentação.


## Atualização — checklist mestre de segurança, rodada de verificação 14/12/2026
Consultar a nova seção de [19 — Auditoria de Segurança](19%20-%20AUDITORIA%20DE%20SEGURANCA.md). Baseline analisada `2338f2819999391d4eccd54422d54b9165d43fa5`; CI 49294260388 confirmado por logs, com APK debug e suíte JVM/Robolectric aprovados (chave debug descartável registrada). 17 itens originais avaliados: 1 aprovado (01.15, preservação da baseline), 10 reprovados (01.01–01.09 e 01.17), 5 pendentes (01.11–01.14 e 01.16), 1 exige validação física (01.10). Experimentos isolados não equivalem a testes no APK. Nenhuma correção aplicada. Risco residual alto; etapa 01 não homologada. Próximo teste físico individual: 01.10, autenticação/biometria/sessão. Não avançar para etapa 02 nem alterar código/Worker/produção sem autorização. Resultados documentais autorizados pelo proprietário no protocolo de execução; preservar histórico e funcionalidades aprovadas.


## Revalidação complementar — 14/12/2026 (resultado vigente)
Consultar a seção mais recente de [19 — Auditoria de Segurança](19%20-%20AUDITORIA%20DE%20SEGURANCA.md). CI 49303197520 aprovado; relatório HTML original baixado e conferido: 64/64, 0 falhas, 0 ignorados, 10 suítes (QR Friends 27/27). APK debug baixado, manifesto mesclado inspecionado e varredura limitada de segredos executada. Confirmada ausência de USE_BIOMETRIC no manifesto fonte e APK: ACH-01.10, prioridade média, dentro do item original 01.10. Esse item agora está REPROVADO; reteste físico após correção autorizada e build compatível. Consolidado: 17 avaliados, 1 aprovado (01.15), 11 reprovados (01.01–01.10 e 01.17), 5 pendentes (01.11–01.14 e 01.16), 0 exclusivos de validação física nesta rodada; 01.10 requer reteste físico posteriormente. Experimentos locais isolados confirmados, sem execução de APK. 10 achados (4 altos/6 médios, preliminares). Sem código alterado, sem produção modificada. Etapa 01 NÃO HOMOLOGADA; aguardar autorização de correções. Preservar o histórico anterior; esta atualização substitui seu status de 01.10.


## Implementação de correções — 14/12/2026
Correções autorizadas em `qa/security-hardening-20261214`, PR #1 em rascunho, código candidato `c584e11f8d0d0108478adb1b114d5ecd291b295a`. Consultar seção mais recente de 19 — AUDITORIA DE SEGURANÇA. Itens 01.01–01.07 e 01.10 com alterações de código para validação; 01.08 e 01.09 parcialmente mitigados sem alterar a portabilidade homologada ou produção. Cinco novos métodos de regressão, mais ajuste de expectativa KDF. CI do candidato deve ser conferido; não confundir o 64/64 da baseline com os testes novos. Main preservada; não realizar merge até validação. Retomar pela verificação CI, correção de falhas, testes de backup/isolamento/legado e reteste físico de biometria em build compatível. 01.11–01.14 e 01.16 ainda pendentes; 01.17 não homologado. Não avançar etapa 02.


## 14/12/2026 — Validação automatizada do candidato e autorização de continuidade

Autorização expressa do proprietário: aplicar todas as correções necessárias até preparação para homologação do AAB e envio à Play Store, condicionada à documentação de absolutamente todas as alterações no repositório remoto. Não equivale a autorização para publicar, mudar produção ou revogar identidades reais. Preservar assinatura, dados e funcionalidades.

Candidato `309ea84a1c36e0c2e2dca68eee81247d4e87d400` (branch `qa/security-hardening-20261214`, PR #1). CI [49311619615](https://github.com/dietasmilenares/QR-GAME-ANDROID-2/actions/runs/49311619615) concluído com sucesso; job 151730425270. Relatório HTML original do Gradle baixado (artefato 16764431739): **69 testes, 0 falhas, 0 ignorados, 11 suítes**, incluindo 5/5 de SecurityHardeningTest. APK debug (artefato 16765650393) extraído, tamanho 23.226.949 bytes, SHA-256 `5e387c8e9e4edd0460c9d92b73c9d8cc3a10f9fb644d4f76d11afe5cdfd709cd`. Assinatura v2 validada no CI; certificado SHA-256 `d8c4b031f913a15289ba50223723052ea26a20bbae347792643bd4efa22d65ef`. **Chave debug descartável de CI** (aviso explícito no log): não garante atualização da instalação existente; não recomendar desinstalação nem perda de dados. A assinatura/configuração do código não foi alterada. Main continua em 61648a8. Não houve merge.

Correções 01.01–01.07 e 01.10 compiladas e suíte automatizada verde; não declarar homologação integral dos itens só pelo CI. Reteste físico de biometria, proteção de backup e compatibilidade com dados existentes continuam necessários. 01.08 e 01.09 permanecem parcialmente mitigados; 01.11–01.14 e 01.16 ainda exigem revisão complementar. 01.17 não homologado. Próximo trabalho: tratar pendências de segurança e assinatura compatível, depois demais requisitos de conformidade e release sob autorização registrada. Nenhum AAB release gerado nesta rodada.

## 14/12/2026 — Homologação mínima, etapa 02 iniciada
Proprietário solicitou foco em versão funcional e aceitável Play/AdMob, sem repetir testes aprovados. Etapa 01: 01.01, 01.02 (com ressalva), 01.05 e 01.06 aprovados por relato; 01.03 e 01.04 pendentes; ver docs/12. Etapa 02 executada parcialmente: docs/11 contém evidências oficiais, inventário de dados e roteiro de declarações. Target SDK 36 e alinhamento 16 KB das 8 libs do APK entregue confirmados; revisar release. Corrigida transparência no app sobre QR Friends e exclusão local, restringidas simulações de scanner ao debug. Política pública final, canal operacional de exclusão remota, integração real AdMob/UMP, scanner e conferência do painel continuam abertos. Não considerar homologado; não publicar. CI do novo commit deve ser validado. Não alterar Worker ou registros reais sem autorização específica.
