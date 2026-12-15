# 31 — Continuidade do MVP e liberação Google Play
**Data de referência:** 14/12/2026, 22h51 BRT. **Status:** desenvolvimento essencial encerrado por aceite do proprietário; preparação para publicação em andamento. Este documento é o ponto de entrada vigente. As instruções e estados cronológicos anteriores são históricos; não executar novamente atividades aprovadas.

## 1. Instruções de continuidade
Acesse o repositório **marcelorobadell/QR-GAME-ANDROID-2**, branch **qa/security-hardening-20261214**. Leia este documento e, quando necessário, os documentos técnicos referenciados. Retome exclusivamente a próxima pendência indicada na seção 7.
- Trabalhar com o escopo MVP aprovado: cadastro, autenticação, indicações, backup e economia virtual já suficientes. Não ampliar funcionalidades, não repetir homologações aceitas, não refatorar por preferência nem perseguir perfeição técnica. Corrigir somente impedimentos reais de publicação, falhas críticas, segurança e privacidade.
- Preservar funcionalidades, histórico e decisões. Diferenciar implementação, teste automatizado, aceite físico, configuração de painel e implantação efetiva. Registrar resultados verificáveis no GitHub.
- Não fazer merge, deploy de produção, mudança de visibilidade, exclusão administrativa de dados, ativação de anúncios reais ou submissão/publicação na loja sem autorização específica. Não solicitar nem gravar tokens, senhas ou chaves em chat ou documentação.
- O proprietário prefere avançar uma etapa por vez quando sua intervenção for necessária; executar em paralelo tarefas técnicas independentes quando possível. Assinatura definitiva, AAB e atualização do Worker de produção ficam para a fase final, antes do envio.

## 2. Confronto projeto × documentação (evidências desta revisão)
| Objeto | Constatação |
|---|---|
| Branch QA, base auditada | `7b4d7795a01294d0a698677706ffce9fd5ae671e`; PR #1 aberto em rascunho para main |
| Main / develop | `61648a8eae8a071d4a263c7186346ae71f283c65` / `982068b9a685df05fbd6b7ee7eb2ce05a22d558f`; não promover agora |
| Código do último APK aprovado | `54ceb0692dffdb99dfc0f6e0e68d827c68418b26`; Actions 49431949340 concluído com sucesso; artefato APK 16830395230 conforme documentação |
| Diferença entre APK e base auditada | 7 commits posteriores, 5 arquivos modificados, todos em docs/; nenhuma alteração funcional ou de build detectada pela comparação GitHub |
| Gradle/manifesto fonte | Kotlin/Compose, applicationId `com.aistudio.qrcashgame.xkqzpm`, minSdk 24, targetSdk 36, versionName 1.0, versionCode 1; INTERNET, ACCESS_NETWORK_STATE, VIBRATE, CAMERA, USE_BIOMETRIC e USE_FINGERPRINT até API 27. AD_ID e demais permissões transitivas devem ser verificadas no manifesto mesclado do binário final. |
| SDK publicidade | GMA Next-Gen 1.7.0 e UMP 4.0.0 confirmados no Gradle; runtime consulta UMP e canRequestAds; configurações condicionadas a privacyOptionsRequired; simulação exclusiva de debug |
| Worker candidato | v1.3.3, blob `99f76cc4c2b5854a928dac8e054967f6f7962acf`, endpoint POST /v1/users/delete e requisitos REGISTRY_MODE/TOMBSTONE_PEPPER presentes |
| Produção Cloudflare | Consulta administrativa desta revisão: deployment `a77a2fe1-267f-44e6-b3fd-427c4e051dee`, versão `eb29726a-cca9-4882-a351-686b0931410f`, 100% do tráfego; v1.2.0 conforme inspeção anterior da mesma versão. Bindings GITHUB_TOKEN, RG_STATE, REGISTRY_PATH=qr-game/registry.json, SELFTEST_ENABLED=false; REGISTRY_MODE e TOMBSTONE_PEPPER não constam nos bindings atuais. Não confundir com candidato. Health operacional registrado anteriormente, não repetido nesta revisão. |
| Registro de produção | dietasmilenares/json público, main, qr-game/registry.json, blob `4df9565f95fc28c25acca8a479c9d555b8348992` (6 usuários/2 indicações), igual à linha de base anterior |
| Registro homologação | dietasmilenares/qr-game-staging-data privado, main, qr-game/registry.test.json, blob `56218d9eea3b5cdfd6fc2678e5a617b9e43f250f` (6 usuários/4 indicações/8 revogações). Contagens de staging são apenas fotografia atual, não reexecutar ou limpar testes por isso. |
| Política pública | sistemacodigolucrativo/politicas_de_privacidade, main, qr-game-cash/index.html, blob `32083f5efbcee6a0505251cdc7b02cfa24a860b3`; Actions 49438589103 build/deploy/report aprovados; disponibilidade confirmada pelo proprietário anteriormente; HTML contém AdMob, registro público e seção externa de exclusão com mailto. |

Fontes primárias: [branch QA](https://github.com/marcelorobadell/QR-GAME-ANDROID-2/tree/qa/security-hardening-20261214), [CI UMP](https://github.com/marcelorobadell/QR-GAME-ANDROID-2/actions/runs/49431949340), [PR #1](https://github.com/marcelorobadell/QR-GAME-ANDROID-2/pull/1), [política versionada](https://github.com/sistemacodigolucrativo/politicas_de_privacidade/blob/main/qr-game-cash/index.html), consulta administrativa Cloudflare. Nenhuma alteração funcional, de dados ou produção executada nesta revisão.

## 3. Escopo funcional encerrado
- Cadastro e sessão; unicidade global de ID, obrigatoriedade de internet, indicações e crédito de 5 U$-D virtuais para cada participante; idempotência; rotação de chave; backup/restore local; preservação de recompensas; exclusão e anonimização em homologação. Aceites anteriores preservados. Teste 15 encerrado por aceite formal, sem alegar nova exclusão remota da conta fictícia residual. Testes de falta de internet relativos à exclusão foram dispensados anteriormente; gate geral já aprovado.
- QR Coin, U$-D e QR-XP são unidades internas sem dinheiro real, PIX, saques, transferência ou resgate monetário. QR-XP é recompensa de publicidade, não U$-D. Não anunciar autenticação oficial fiscal pela SEFAZ.
- Histórico: 80/80 testes Android e 51/51 regressões simuladas Worker no candidato anterior, além das homologações aprovadas; o CI AdMob/UMP posterior também terminou com sucesso. Não reutilizar números antigos como contagem dos testes do novo CI.
- 16 KB: 8/8 bibliotecas ELF do APK anterior foram aprovadas; não extrapolar para o AAB final com novas dependências. Conferir somente no binário de lançamento.
- Backup: funcionalidade local aceita; ensaio de recuperação de JSON sintético aprovado em branch isolada, sem alteração de registro ativo. Não equivale a backup completo de produção/DO/pepper.

## 4. AdMob — implementação e homologação
Integração real concluída no código em QA; CI aprovado. Banner adaptativo em Recompensas e rewarded voluntário. Recompensa 80 QR-XP, intervalo 60 s, limite 8/dia, sem alteração de U$-D; crédito condicionado à confirmação SDK. Demais formatos, SSV e mediação ficam para versões futuras. Debug usa IDs oficiais de teste; release fica sem solicitar anúncios se IDs reais válidos não forem fornecidos.
| Teste | Status consolidado e limite |
|---|---|
| 01 Banner | Aprovado; banner mais slim é melhoria não impeditiva |
| 02 Consentimento UMP | Critério de botão no cadastro não aplicável; ausência de formulário observada no Brasil não comprova falha. UMP automática implementada. Cenário obrigatório regional ainda não executado. |
| 03 Rewarded | Aprovado |
| 04 80 QR-XP | Aprovado, U$-D inalterado |
| 05 60 s | Aprovado |
| 06 Sem recompensa | Aprovado no cenário de fechamento/reabertura do app; saldo preservado |
| 07 Opções de privacidade | Aprovado no cenário observado após correção: botão oculto. Cenário REQUIRED com formulário não validado fisicamente. |
| 08 Estabilidade | Aprovado |

Classificação histórica: seis aprovados, dois pendentes após Live; 07 posteriormente aprovado no cenário observado. Não declarar 8/8 nem afirmar confirmação do valor interno da UMP sem evidência. O parecer posterior concluiu não haver requisito formal de gerar APK europeu para submissão; proprietário avançou para conformidade Play. Manter simulação regional como validação direcionada na configuração definitiva AdMob, antes de monetizar em regiões aplicáveis, sem reabrir os seis aceites. Não adicionar checkbox de consentimento no cadastro. Referência: https://developers.google.com/admob/android/next-gen/privacy.

## 5. Conformidade Google Play — situação vigente
| Item | Status | Ação restante |
|---|---|---|
| 01 Política de privacidade pública | Concluído no escopo de publicação | Nenhuma nova implementação; manter coerência com versão efetiva |
| 02 Canal externo de exclusão | Disponibilizado e documentado | Monitorar e-mail, atender solicitações e garantir exclusão real; preencher campo na Play Console |
| 03 Exclusão integral em produção | Adiado para fase final por decisão expressa | Promover Worker homologado sob autorização, preparar configuração segura e confirmar operação |
| 04 Registro remoto | Mudança para privado dispensada por decisão registrada do proprietário em docs/01 e docs/11 | Registro continua público. Risco de exposição de IDs/chaves públicas/vínculos e cópias históricas permanece; não confundir decisão com conformidade LGPD/Google. Avaliar se proteção e base legal efetivas são suficientes antes do lançamento. Não alterar visibilidade sem nova autorização. |
| 05 AdMob definitivo | Configuração em andamento | Cadastro e IDs registrados; recompensa confirmada pelo proprietário; próxima atividade: mensagens de privacidade (05.05). Prontidão/revisão e autorização de ativação pendentes; ver seção 7 |
| 06 Segurança dos dados | Pendente de preenchimento | Declarar fluxos reais, inclusive SDK, compartilhamento/publicidade, identificadores e dados de diagnóstico; não afirmar que tudo fica no aparelho |
| 07 Anúncios e AD_ID | Pendente | Declarar conforme build final e manifesto mesclado |
| 08 Público-alvo e classificação | Pendente | Definir no painel, considerar regras Families quando aplicáveis |
| 09 Recursos financeiros | Pendente | Responder de acordo com economia virtual sem dinheiro real; não inferir respostas sem ver formulário |
| 10 Acesso para análise | Pendente | Disponibilizar instruções/credenciais de revisão por mecanismo seguro, quando necessárias |
| 11 Descrição/imagens | Pendente | Sem promessa de dinheiro, saque ou validação SEFAZ oficial |
| 12 Teste fechado da conta | Aplicabilidade pendente | Verificar tipo/data da conta e exigências efetivas do painel |
| 13 AAB, assinatura, 16 KB | Reservado para fase final | Chave definitiva já existente segundo proprietário; gerar/validar apenas ao final |

Dados oficiais definidos:
- Suporte: sistemacodigolucrativo@gmail.com
- Política: https://sistemacodigolucrativo.github.io/politicas_de_privacidade/qr-game-cash/
- Exclusão: https://sistemacodigolucrativo.github.io/politicas_de_privacidade/qr-game-cash/#exclusao

Campos da Play Console ainda não comprovados como preenchidos. Canal e-mail não comprova atendimento, verificação de titularidade ou exclusão em produção. Referências: https://support.google.com/googleplay/android-developer/answer/10144311, https://support.google.com/googleplay/android-developer/answer/13327111 e https://developers.google.com/admob/android/next-gen/privacy/play-data-disclosure.

## 6. Etapa 10 — rastreabilidade histórica e portões finais
Manter as cinco atividades integralmente encerradas (10.01–10.04 e 10.07), sem reiniciar a contagem ou confundir implantação com homologação. 10.05 avançou: política publicada e canal externo disponível, mas proteção e exclusão operacional não integralmente comprovadas. 10.06: comunicação restaurada, risco de credenciais e configuração do candidato ainda a conferir; decisão anterior do proprietário sobre token respeitada, sem presumir revogação. 10.08 e 10.09: assinatura/AAB e recuperação de infraestrutura de produção não finalizados; conferir proteção de dados/reversão mínima na fase final, sem ciclo adicional não essencial. 10.10–10.12: autorização, implantação e verificação pós-implantação aguardam fase final. Este quadro substitui cronogramas históricos como orientação vigente, sem inventar conclusão.
Na fase final: conferir configuração de produção (incluindo modo, pepper estável e seguro, registro e DO; manter segredos fora do código), ponto de recuperação consistente e revogações, autorização específica, promover candidato v1.3.3, validar saúde e integridade e exclusão efetiva com procedimento controlado; não repetir homologação completa. Não reverter cegamente para versão incompatível com revogações. Depois preparar AAB assinado, conferir pacote/versionCode/certificado/16 KB/manifesto, formulários e autorização de submissão. Não declarar pronto antes de resolver impedimentos efetivos.

## 7. Ponto exato de retomada
**Próxima atividade: 05 — Configuração definitiva do Google AdMob.**
1. Cadastro do QR Cash Game (Android) no AdMob confirmado por captura do proprietário em 14/12/2026; painel indica `Requer revisão`. Vinculação à loja/pacote definitivo ainda não comprovada.
2. Identificadores públicos informados pelo proprietário e conferidos sintaticamente; mesmo publisher, blocos distintos. Registro de configuração de lançamento em 15/12/2026, sem ativação:
   - `admobAppId=ca-app-pub-6870241712967285~8330237849`
   - `admobBannerId=ca-app-pub-6870241712967285/5451270556`
   - `admobRewardedId=ca-app-pub-6870241712967285/8341332784`
   - O `app/build.gradle.kts` já aceita essas propriedades via `-P` no Gradle e mantém IDs de teste no debug. Como a presença dos três IDs válidos habilita anúncios no release, manter os valores somente neste registro até autorização específica de ativação; não adicionar a `gradle.properties` nem injetar no CI neste momento. Nenhum build adicional necessário para registrar os IDs. A configuração efetiva do AAB fica condicionada à autorização de anúncios reais. Não solicitar credenciais.
3. Recompensa de 80 QR-XP no bloco Premiado: configuração no painel confirmada pelo proprietário em 15/12/2026 (aceite declaratório, sem inspeção direta do painel). Manter recompensa, intervalo e limites já homologados no aplicativo.
   - 05.01 Cadastro: concluído; vinculação à loja ainda pendente.
   - 05.02 Identificadores: recebidos e conferidos sintaticamente.
   - 05.03 Registro da configuração de lançamento: concluído; injeção efetiva dos IDs e ativação de anúncios reais aguardam autorização específica.
   - 05.04 Recompensa: confirmada pelo proprietário.
   - **05.05 Privacidade e consentimento: próxima atividade.** Abrir Privacidade e mensagens no painel AdMob, configurar mensagens aplicáveis e validar UMP somente onde necessário.
   - 05.06 Prontidão: pendente; conferir revisão, vinculação à loja e app-ads.txt quando exigido pelo painel.
   - 05.07 Validação final: pendente; verificar apenas requisitos indispensáveis, sem repetir aceites anteriores. Não gerar APK adicional sem motivo técnico.
4. Prosseguir com itens 06–12 de conformidade, depois com portões finais adiados (Worker, exclusão efetiva, assinatura/AAB e envio). Não iniciar deploy nem publicação sem autorização.

## 8. Backlog, não autorização de desenvolvimento
Banner mais slim, novos formatos AdMob, SSV/mediação, otimizações, telemetria ampliada, escalabilidade, scanner adicional, cobertura ampliada e refatorações não impeditivas. Manter o MVP. Não tratar privacidade/segurança obrigatórias como backlog por conveniência.
Histórico detalhado: docs/10, 11, 14, 20, 22, 27, 28, 29, 30. Reabrir somente fonte necessária à tarefa atual; nenhuma instrução histórica de recomeçar testes prevalece sobre este documento.
