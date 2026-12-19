# 31 — Continuidade do MVP e liberação Google Play

## 19/12/2026 — Foto da nota e resultado automático

Fluxo atualizado para QR, foto inteira, total lido e envio. A consulta é agendada sem releitura, com notificação do crédito ou da duplicidade. Ao abrir o aviso, o histórico aparece primeiro. Anúncios de teste dependem de consentimento, disponibilidade e intervalo. A primeira consulta tem atraso sorteado de 60 a 300 segundos; a decisão oficial e o Android podem demorar mais.

Passaram localmente os 51 testes do Worker e o teste de unicidade no SQLite. O CI reaproveita os resultados anteriores do scanner e cobre OCR de valores e ciclo fiscal. A validação no aparelho e a integração D1/FCM dependem de staging configurado. Ver cloudflare-worker/fiscal/README.md.


## 19/12/2026 — Scanner e conferência do valor

Removidos os exemplos de R$ 246 e a liberação pelo total declarado. Câmera e importação preservam a leitura já testada. A solicitação permanece pendente até a aprovação privada, com um único registro aprovado por chave na base de homologação. O crédito usa o total conferido.

Validados localmente a sintaxe do Worker e o teste SQLite de concorrência, imutabilidade e anonimização. O CI da branch cobre a montagem do APK e os testes Android afetados. Pendentes o resultado do CI, a configuração de FISCAL_DB, a publicação em staging e o teste com duas contas no dispositivo. Procedimento técnico em [conferência fiscal](../cloudflare-worker/fiscal/README.md).

**Data de referência original:** 14/12/2026, 22h51 BRT. **Atualização de continuidade:** 15/12/2026. **Status:** desenvolvimento essencial encerrado por aceite do proprietário; configuração administrativa AdMob encerrada no escopo executável agora; retomar a preparação da publicação na Google Play Console pela atividade 06 da seção 5, sem repetir a preparação técnica já realizada. Este documento é o ponto de entrada vigente. As instruções e estados cronológicos anteriores são históricos; não executar novamente atividades aprovadas.


> **Atualização de produção — 15/12/2026:** o proprietário autorizou expressamente implantar o Worker v1.3.3 e informou que os dados existentes são de teste. Deployment `7ddbd65b-e809-4650-b059-b6d02a7ceb0e`, versão `90a2384b-7f16-4d05-84f2-ec63d63b20fc`, 100% do tráfego. Código corresponde ao SHA-256 `32ed50aa6b50c250d11992ca05b10186681a640b6f77bbe371121353fe4164b1`; mantidos namespace `RG_STATE`, registro e segredo GitHub, com `REGISTRY_MODE=production`, `SELFTEST_ENABLED=false` e novo `TOMBSTONE_PEPPER` secreto. Health observado: versão 1.3.3, GitHub acessível, DO ativo, 6 usuários e 2 indicações; blob do registro inalterado `4df9565f95fc28c25acca8a479c9d555b8348992`. Exportações temporárias de dois objetos DO passaram na verificação de integridade ZIP; não constituem backup consistente durável nem restauração testada. A exclusão efetiva em produção ainda não foi testada; validação prática controlada permanece pendente. As referências abaixo a produção v1.2.0 e à implantação futura são históricas onde conflitarem com esta atualização. Nenhuma autorização de publicação Google Play ou anúncios reais decorre deste deploy.


> **AAB gerado em 15/12/2026:** a pedido do proprietário, compilação release concluída na execução [49606917849](https://github.com/marcelorobadell/QR-GAME-ANDROID-2/actions/runs/49606917849), commit `e7818cd02c892a181930580f0b80914ed6eab2e9`. O CI utilizou assinatura temporária, removida e substituída localmente pela chave de upload fornecida pelo proprietário; a chave e senha não foram enviadas ao repositório. Arquivo final `QR_Cash_Game_1.0_release.aab`, SHA-256 `5ee24583b9b24324efb4b0e14ff9c5874a27e979680e7189736b3ca9758fbecb`, certificado SHA-256 `3ADA185C87F40ECC913596E35DA716CDDAA8BDBFC82C5E8E368985BE47329840`; assinatura e integridade ZIP verificadas. Os oito ELFs têm alinhamento de segmento LOAD de pelo menos 16 KB; compatibilidade completa e APKs gerados ainda não foram validados. Anúncios reais permanecem desabilitados (IDs não injetados, sem autorização específica); manifesto mesclado e funcionamento/exclusão em produção ainda exigem conferência antes do envio. Não submetido à Google Play. Dados de cadastro/formulários informados como realizados pelo proprietário, sem verificação independente. As referências históricas abaixo a AAB ainda não gerado são substituídas por este registro; demais portões finais permanecem.


> **Conferência do AAB — 15/12/2026:** leitura do manifesto protobuf do arquivo assinado confirmou pacote `com.aistudio.qrcashgame.xkqzpm`, versionCode 1, versionName 1.0, minSdk 24 e targetSdk 36. Permissões mescladas incluem INTERNET, ACCESS_NETWORK_STATE, VIBRATE, CAMERA, USE_BIOMETRIC, USE_FINGERPRINT (máx. API 27), READ_BASIC_PHONE_STATE, AD_ID, WAKE_LOCK, FOREGROUND_SERVICE e permissão interna DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION; câmera opcional. App ID de teste no manifesto corresponde à configuração sem anúncios reais. `BundleConfig.pb`: bundletool 1.18.3, uncompressNativeLibraries habilitado e alinhamento enum 2 (PAGE_ALIGNMENT_16K). Verificação de configuração não substitui teste dos APKs gerados e execução em dispositivo 16 KB. Reconciliar formulário Play com binário efetivamente enviado. Exclusão prática em produção e decisão específica de habilitação dos anúncios reais permanecem pendentes.


> **Exclusão de conta em produção — teste controlado 15/12/2026:** autorizado expressamente pelo proprietário, usando apenas nova identidade fictícia `96521055`, sem indicação. Cadastro retornou HTTP 201 (request `36d9a373-4337-47fd-8c83-20d91fed9744`), exclusão retornou HTTP 200 `deleted=true`, `completed=true` (request `dc5f1af8-bb70-444a-b3ca-b61db34d8421`); consulta posterior indicou `registered=false`, `ID_TOMBSTONED`, autenticação respondeu HTTP 401 `ACCOUNT_DELETED`. Registro atual blob `7221d94a8e13c3db683f49b1c9b8e1799e9e1b62`: seis usuários existentes, duas indicações e uma revogação; identidade fictícia ausente dos usuários atuais. Isto valida o cenário remoto observado, não atendimento externo, limpeza do histórico Git ou todos os casos de falha. A revogação da ID é permanente e prevista.


> **AAB com AdMob autorizado — 15/12/2026:** proprietário autorizou anúncios reais. Arquivo `QR_Cash_Game_1.0_AdMob.aab`, SHA-256 `4bf34a8ba2263344a62a48cf5ead1dd3f5514861612801e87e3763c0ad4f73ba`, compilado na [execução 49610386358](https://github.com/marcelorobadell/QR-GAME-ANDROID-2/actions/runs/49610386358) a partir de `2405f8e1a4b0bdcfa4ee4cb6d332ea3c5f678668`; assinatura temporária do CI substituída localmente pela chave de upload do proprietário, verificada SHA-256 `3ADA185C87F40ECC913596E35DA716CDDAA8BDBFC82C5E8E368985BE47329840`. Integridade ZIP e assinatura verificadas; manifesto confirma pacote, versionCode 1, versionName 1.0, minSdk 24, targetSdk 36, AD_ID e App ID real; as unidades banner e rewarded reais constam no DEX. Oito bibliotecas ELF com segmentos LOAD alinhados a 16 KB; BundleConfig define PAGE_ALIGNMENT_16K. Não implica teste em dispositivo 16 KB nem APKs gerados verificados. AAB anterior sem anúncios é supersedido. Nenhum envio ou publicação efetuado.
>
> **Teste regional UMP — 15/12/2026:** [execução 49610996598](https://github.com/marcelorobadell/QR-GAME-ANDROID-2/actions/runs/49610996598), debug de QA com geografia EEA simulada, App ID do proprietário e unidades de teste. Logs indicaram GDPR aplicável e carregamento do formulário; captura de tela mostrou formulário de consentimento com opções Consent, Do not consent e Manage options. Uma janela de erro do Pixel Launcher do emulador sobrepôs parte da tela; não foi exercitada a escolha nem demonstrada a abertura posterior de opções de privacidade, ainda pendentes antes da monetização regional. O sucesso do workflow não equivale à aprovação completa da UMP. Política e seção externa de exclusão responderam HTTP 200 e exibiram nome do app e contato. Conta fictícia de produção excluída conforme evidência anterior; atendimento externo e limites de histórico seguem pendentes. A autorização de anúncios não autoriza submissão/publicação na Play.


> **Verificações complementares — 15/12/2026:** [Bundletool 49612822121](https://github.com/marcelorobadell/QR-GAME-ANDROID-2/actions/runs/49612822121) validou o bundle intermediário com IDs reais, confirmou PAGE_ALIGNMENT_16K, gerou APK universal e aprovou `zipalign -c -P 16`; package/versionCode/versionName/minSdk/targetSdk conferem. Comparação local dos 246 arquivos não relacionados à assinatura demonstrou conteúdo idêntico ao AAB final, cuja assinatura foi verificada separadamente. Isto não é teste em aparelho 16 KB. [UMP regional 49614433837](https://github.com/marcelorobadell/QR-GAME-ANDROID-2/actions/runs/49614433837): emulador debug simulando EEA, usando IDs de anúncio de teste, exibiu formulário, selecionou `Do not consent`, retornou à tela inicial e registrou `privacy requirement=REQUIRED`; SDK informou `canRequestAds=true` após a escolha, o que isoladamente não prova personalização nem veiculação. Não foi demonstrada a abertura posterior das opções de privacidade; validar antes de monetizar nas regiões aplicáveis. Uma tentativa anterior 49612751265 falhou no roteiro do emulador, não é falha comprovada do app. Link público de privacidade/exclusão retornou HTTP 200; URL exata do domínio de app-ads.txt ainda precisa ser confirmada na ficha Play. As verificações não autorizam submissão/publicação.

## 1. Instruções de continuidade
Acesse o repositório **marcelorobadell/QR-GAME-ANDROID-2**, branch **qa/security-hardening-20261214**. Leia este documento e, quando necessário, os documentos técnicos referenciados. Retome exclusivamente a próxima atividade indicada ao final da seção 7 (atividade 06 da seção 5: preenchimento de Segurança dos dados na Google Play Console durante a preparação da publicação, sem repetir a auditoria técnica).
- Trabalhar com o escopo MVP aprovado: cadastro, autenticação, indicações, backup e economia virtual já suficientes. Não ampliar funcionalidades, não repetir homologações aceitas, não refatorar por preferência nem perseguir perfeição técnica. Corrigir somente impedimentos reais de publicação, falhas críticas, segurança e privacidade.
- Preservar funcionalidades, histórico e decisões. Diferenciar implementação, teste automatizado, aceite físico, configuração de painel e implantação efetiva. Registrar resultados verificáveis no GitHub.
- Não fazer merge, deploy de produção, mudança de visibilidade, exclusão administrativa de dados, ativação de anúncios reais ou submissão/publicação na loja sem autorização específica. Não solicitar nem gravar tokens, senhas ou chaves em chat ou documentação.
- O proprietário prefere avançar uma etapa por vez quando sua intervenção for necessária; executar em paralelo tarefas técnicas independentes quando possível. Assinatura definitiva, AAB e atualização do Worker de produção ficam para a fase final, antes do envio.

## 2. Confronto projeto × documentação (evidências desta revisão)
| Objeto | Constatação |
|---|---|
| Branch QA, base auditada em 15/12/2026 (anterior a esta atualização exclusivamente documental) | `1a7cfd464b5c667eaba7ef1dc7f2cd697b1b7d67`; PR #1 aberto em rascunho para main |
| Main / develop | `61648a8eae8a071d4a263c7186346ae71f283c65` / `982068b9a685df05fbd6b7ee7eb2ce05a22d558f`; não promover agora |
| Código do último APK aprovado | `54ceb0692dffdb99dfc0f6e0e68d827c68418b26`; Actions 49431949340 concluído com sucesso; artefato APK 16830395230 conforme documentação |
| Diferença entre APK e base auditada | 12 commits posteriores, 11 arquivos alterados (10 modificados e 1 adicionado), todos em docs/; nenhuma alteração funcional ou de build detectada pela comparação GitHub. A contagem corresponde à base auditada acima e não inclui o commit desta atualização documental. |
| Gradle/manifesto fonte | Kotlin/Compose, applicationId `com.aistudio.qrcashgame.xkqzpm`, minSdk 24, targetSdk 36, versionName 1.0, versionCode 1; INTERNET, ACCESS_NETWORK_STATE, VIBRATE, CAMERA, USE_BIOMETRIC e USE_FINGERPRINT até API 27. AD_ID e demais permissões transitivas devem ser verificadas no manifesto mesclado do binário final. |
| SDK publicidade | GMA Next-Gen 1.7.0 e UMP 4.0.0 confirmados no Gradle; runtime consulta UMP e canRequestAds; configurações condicionadas a privacyOptionsRequired; simulação exclusiva de debug |
| Worker candidato | v1.3.3, blob `99f76cc4c2b5854a928dac8e054967f6f7962acf`, endpoint POST /v1/users/delete e requisitos REGISTRY_MODE/TOMBSTONE_PEPPER presentes |
| Produção Cloudflare | Consulta administrativa desta revisão: deployment `a77a2fe1-267f-44e6-b3fd-427c4e051dee`, versão `eb29726a-cca9-4882-a351-686b0931410f`, 100% do tráfego; v1.2.0 conforme inspeção anterior da mesma versão. Bindings GITHUB_TOKEN, RG_STATE, REGISTRY_PATH=qr-game/registry.json, SELFTEST_ENABLED=false; REGISTRY_MODE e TOMBSTONE_PEPPER não constam nos bindings atuais. Não confundir com candidato. Health operacional registrado anteriormente, não repetido nesta revisão. |
| Registro de produção | dietasmilenares/json público, main, qr-game/registry.json, blob `4df9565f95fc28c25acca8a479c9d555b8348992` (6 usuários/2 indicações), igual à linha de base anterior |
| Registro homologação | dietasmilenares/qr-game-staging-data privado, main, qr-game/registry.test.json, blob `b303c1bb96301cb51315c2ff6e54ce457e7bc991` (7 usuários/4 indicações/8 revogações). Contagens de staging são apenas fotografia atual, não reexecutar ou limpar testes por isso. |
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

Classificação histórica: seis aprovados, dois pendentes após Live; 07 posteriormente aprovado no cenário observado. Não declarar 8/8 nem afirmar confirmação do valor interno da UMP sem evidência. O parecer posterior concluiu não haver requisito formal de gerar APK europeu para submissão; proprietário avançou para conformidade Play. Por decisão expressa do proprietário em 15/12/2026, reservar a simulação regional e a validação do formulário de opções de privacidade para a fase final, antes de monetizar em regiões aplicáveis, sem reabrir os seis aceites. Novo cadastro realizado pelo proprietário no Brasil em 15/12/2026 não exibiu formulário nem entrada de privacidade; isso não comprova falha nem aprovação do cenário REQUIRED. A auditoria estática do runtime, ViewModel, navegação, tela de configurações e banner confirmou os mecanismos implementados; não houve novo CI nem homologação regional. Não adicionar checkbox de consentimento no cadastro. Referência: https://developers.google.com/admob/android/next-gen/privacy.

## 5. Conformidade Google Play — situação vigente
| Item | Status | Ação restante |
|---|---|---|
| 01 Política de privacidade pública | Concluído no escopo de publicação | Nenhuma nova implementação; manter coerência com versão efetiva |
| 02 Canal externo de exclusão | Disponibilizado e documentado | Monitorar e-mail, atender solicitações e garantir exclusão real; preencher campo na Play Console |
| 03 Exclusão integral em produção | Worker v1.3.3 implantado; exclusão remota de uma conta fictícia validada em produção | Preservar revogações e comprovar atendimento externo quando necessário |
| 04 Registro remoto | Mudança para privado dispensada por decisão registrada do proprietário em docs/01 e docs/11 | Registro continua público. Risco de exposição de IDs/chaves públicas/vínculos e cópias históricas permanece; não confundir decisão com conformidade LGPD/Google. Avaliar se proteção e base legal efetivas são suficientes antes do lançamento. Não alterar visibilidade sem nova autorização. |
| 05 AdMob definitivo | Configuração administrativa concluída no escopo atual (6/7 atividades; 85,7%) | Mensagens GDPR e US Privacy publicadas pelo proprietário; 05.07 e verificações pós-publicação reservadas. Ativação real ainda depende de autorização. Prosseguir para item 06; ver seção 7 |
| 06 Segurança dos dados | Preparação técnica e documental realizada; preenchimento na Play Console ainda não realizado | Na preparação da publicação, cadastrar o aplicativo na Play Console, se necessário, e preencher o formulário com base no inventário e nas orientações já documentados (docs/11, docs/10 e docs/29), declarando fluxos reais, inclusive SDK, compartilhamento/publicidade, identificadores e dados de diagnóstico; não afirmar que tudo fica no aparelho. Não repetir auditorias técnicas já aceitas. Conferir as declarações com a configuração efetiva do build final antes do envio. |
| 07 Anúncios e AD_ID | Pendente | Declarar conforme build final e manifesto mesclado |
| 08 Público-alvo e classificação | Público-alvo adulto (18+) definido pelo proprietário; preenchimento pendente | Declarar na Play Console, responder questionário de classificação indicativa conforme conteúdo efetivo e conferir adequação dos anúncios. MA mantida no AdMob; não equivale a classificação indicativa aprovada nem comprova conformidade |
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

## 7. Plano auditado — Configuração definitiva do Google AdMob
Revisão: 15/12/2026. Escopo: MVP aprovado; sem reabrir homologações. Configuração administrativa pausada após conclusão de todas as verificações possíveis nesta fase, por decisão do proprietário. Preservar numeração original 05.01–05.07.
Aplicativo: QR Cash Game | Android
Pacote: com.aistudio.qrcashgame.xkqzpm
Painel: https://admob.google.com/

### 05.01 — Cadastro [CONCLUÍDO]
- Cadastro como aplicativo Android ainda não publicado, confirmado por captura do proprietário.
- Não criar outro cadastro. Manter o App ID existente.
- Vincular a ficha pública do Google Play após disponibilização, conferindo o pacote. A vinculação e a revisão AdMob são pendências de monetização, não pré-requisitos para o primeiro envio à Play.
Fonte: https://support.google.com/admob/answer/9989980

### 05.02 — Identificadores [CONCLUÍDO]
- App ID: ca-app-pub-6870241712967285~8330237849
- Banner ID: ca-app-pub-6870241712967285/5451270556
- Rewarded ID: ca-app-pub-6870241712967285/8341332784
- IDs recebidos do proprietário; formato, publisher comum e distinção entre blocos conferidos. Não houve consulta direta autenticada ao painel.
Fontes:
https://support.google.com/admob/answer/7311346
https://support.google.com/admob/answer/7311747

### 05.03 — Configuração de lançamento [REGISTRO CONCLUÍDO; ATIVAÇÃO PENDENTE]
- Gradle já recebe admobAppId, admobBannerId e admobRewardedId via propriedades -P; o manifesto usa o placeholder admobAppId.
- GMA Next-Gen 1.7.0 e UMP 4.0.0 conferidos no Gradle. Não atualizar dependências sem necessidade comprovada.
- Debug mantém unidades de teste. A presença dos três IDs válidos habilita anúncios no release; não injetá-los no CI nem em gradle.properties antes de autorização específica.
- Na geração autorizada do AAB, fornecer os três IDs; conferir o App ID no manifesto mesclado e na inicialização do SDK, e as unidades no build. Não gerar APK adicional somente para registrar IDs.
Fontes:
https://developers.google.com/admob/android/next-gen/quick-start
https://developers.google.com/admob/android/next-gen/test-ads
https://developers.google.com/admob/android/privacy/release-notes

### 05.04 — Recompensa [CONCLUÍDO]
- Bloco Premiado (Rewarded): 80 QR-XP, confirmado pelo proprietário em 15/12/2026.
- Preservar intervalo de 60 segundos, limite de 8 por dia e crédito mediante confirmação do SDK; U$-D inalterado.
- Recompensa exclusivamente interna, sem dinheiro real, conversão monetária ou transferência a terceiros. Preservar uso voluntário, informação prévia clara e possibilidade de dispensar o anúncio sem prejudicar o uso normal.
- Manter os aceites anteriores. A confirmação do painel é declaratória, não inspeção independente; o cenário de encerramento antecipado aprovado não comprova todos os comportamentos de dispensa.
Fonte: https://support.google.com/admob/answer/7313578

### 05.05 — Privacidade e consentimento [PAINEL CONCLUÍDO; HOMOLOGAÇÃO PRÁTICA RESERVADA]
1. Abrir AdMob > Privacidade e mensagens.
2. Definir países de distribuição/monetização antes de escolher a abrangência das mensagens. Não presumir lançamento exclusivo no Brasil.
3. Para EEE, Reino Unido e Suíça, configurar a mensagem de regulamentações europeias da CMP do Google, quando aplicável; CMP certificada com TCF é exigida para publicidade personalizada nessas regiões.
4. Selecionar QR Cash Game, idiomas compatíveis com o app e política:
   https://sistemacodigolucrativo.github.io/politicas_de_privacidade/qr-game-cash/
5. Recomenda-se segmentação regional, opção de recusa visível e gestão de escolhas. Revisar prévia, parceiros e idiomas; salvar rascunho ou publicar a mensagem mediante orientação do proprietário.
6. Para distribuição nos EUA, avaliar obrigações estaduais e configurar mensagem de opt-out quando aplicável; preferir todos os estados suportados, atuais e futuros, se adotada essa cobertura.
7. Para Brasil e demais regiões, avaliar obrigações locais de privacidade; não presumir que UMP ou ausência de formulário equivale à conformidade integral. Não adicionar checkbox de consentimento ao cadastro.
8. Confirmar no cenário regional aplicável, antes de monetizar, a atualização de consentimento por sessão, apresentação quando exigida, liberação de anúncios somente conforme canRequestAds() e acesso às opções de privacidade quando REQUIRED.
9. Usar QA debug com unidades oficiais de teste, App ID do publisher para carregar a mensagem configurada, geografia simulada e dispositivo de teste (emulador ou físico registrado). Reset apenas em QA quando necessário. Não forçar geografia nem reset no release. Não repetir banner, recompensa ou demais aceites anteriores.

**Resultados e decisões registrados em 15/12/2026:**
- Distribuição internacional definida pelo proprietário.
- Mensagem `QR Cash Game - GDPR`: publicada pelo proprietário; aplicativo selecionado, URL oficial de privacidade informada e confirmada, português como idioma padrão e inglês adicional, consentir/gerenciar opções/não consentir/fechar sem consentir ativados, recusa habilitada para todas as regiões da lista, segmentação dos países sujeitos ao GDPR (EEE, Reino Unido e Suíça), método substituto desativado e estilo padrão revisado.
- Configurações gerais GDPR revisadas; maximização da cobertura e interesse legítimo ativado por padrão foram preservados para não modificar outros apps da conta.
- Mensagem US Privacy: publicada pelo proprietário; QR Cash Game selecionado, idioma inglês, todos os estados suportados atuais e futuros, opção de recusa e estilo padrão revisados. Configurações complementares dos EUA revisadas; parceiros ativos preservados, sem impor tratamento restrito global nem adicionar mediação.
- IDFA não aplicável ao Android.
- Auditoria estática concluída: UMP automática, formulário quando exigido, canRequestAds(), opções de privacidade condicionadas a REQUIRED, banner e rewarded condicionados ao estado de autorização, IDs de teste e simulação exclusiva de debug. Evidências no código: [RealAdMobRuntime.kt](../app/src/main/java/com/example/domain/ads/RealAdMobRuntime.kt), [RewardsAndStoreScreens.kt](../app/src/main/java/com/example/ui/screens/RewardsAndStoreScreens.kt), [MainActivity.kt](../app/src/main/java/com/example/MainActivity.kt), [QrCashViewModel.kt](../app/src/main/java/com/example/ui/QrCashViewModel.kt) e [Gradle](../app/build.gradle.kts). Nenhuma alteração funcional ou execução de testes nesta auditoria estática.
- Homologação prática do formulário e opções de privacidade em cenário regional aplicável transferida para 05.07 por decisão expressa; não declarar funcionamento prático comprovado nem repetir o cadastro no Brasil. Publicação das mensagens confirmada pelo proprietário, sem acesso autenticado independente ao AdMob.
Fontes:
https://support.google.com/admob/answer/10113207
https://support.google.com/admob/answer/13554116
https://support.google.com/admob/answer/10860309
https://developers.google.com/admob/android/next-gen/privacy

### 05.06 — Prontidão AdMob [CONCLUÍDO NO ESCOPO ADMINISTRATIVO ATUAL]
ANTES DO ENVIO À GOOGLE PLAY:
- Conta e perfil de pagamentos revisados pelas capturas; informações fiscais já configuradas segundo o proprietário. Verificações adicionais somente quando solicitadas pelo painel; não reabrir configurações financeiras concluídas.
- Central de políticas: proprietário confirmou ausência de problemas e aplicativos reprovados em 15/12/2026. Não equivale a aprovação antecipada do QR Cash Game; não houve acesso autenticado independente ao painel.
- Classificação publicitária MA mantida por decisão do proprietário, considerando impacto estimado da alteração global para G (−56% impressões e −77% receita da rede AdMob nos últimos 30 dias, conforme tela). Público-alvo adulto (18+) confirmado; compatibilidade em princípio, sujeita à classificação indicativa e conteúdo efetivo na Play. Bebidas alcoólicas e jogos de azar/apostas já bloqueados; bloqueio de referências a sexo orientado, sem confirmação visual final de salvamento; não declarar esse último verificado. Saúde reprodutiva e sexual não foi indicada para bloqueio. Não presumir mudança específica no app quando o painel é global.
- app-ads.txt existente e utilizado em outro app monetizado, conforme proprietário. Decisão: reutilizar o mesmo domínio de desenvolvedor e arquivo como padrão para os apps, desde que os registros autorizados sejam os mesmos. A URL exata do host não foi informada nesta conversa e o arquivo não foi consultado diretamente; conferir o endereço público e o registro autorizado durante o preenchimento da ficha Play, sem recriar o arquivo existente.
- Informar o site de desenvolvedor na ficha Play durante a preparação da loja, sem publicar sem autorização. A configuração administrativa foi encerrada; esta ação e as verificações abaixo continuam registradas nos momentos apropriados.
- Dispensados no MVP: serviços vinculados, limite adicional de frequência no AdMob, alterações de anúncios de alto engajamento, mediação, SSV, IDFA e novos formatos. Não reabrir configurações anteriores.
APÓS DISPONIBILIZAÇÃO PÚBLICA NA LOJA (PENDÊNCIAS RESERVADAS, NÃO EXECUTADAS):
- Vincular o aplicativo existente no AdMob à ficha pública com o pacote correto.
- Verificar app-ads.txt no painel. Desde janeiro de 2025, a verificação é exigida para novos apps nessa modalidade de distribuição.
- Acompanhar revisão de prontidão, Central de políticas e eventuais limitações de veiculação. A monetização plena depende da verificação e aprovação; não confundir com revisão da Play.
Fontes:
https://support.google.com/admob/answer/15948559
https://support.google.com/admob/answer/9363762
https://support.google.com/admob/answer/14538460
https://support.google.com/admob/answer/10564477

### 05.07 — Validação final [RESERVADO PARA A FASE FINAL]
- Antes do envio: conferir no AAB final a configuração autorizada, ausência de opções de simulação UMP, manifesto mesclado (incluindo AD_ID se presente), declaração de anúncios, Segurança dos dados e público-alvo conforme o comportamento efetivo e os requisitos Play aplicáveis.
- Preservar os resultados de CI e aceites físicos anteriores; executar somente verificações direcionadas de pendências: formulário UMP e opções de privacidade em cenário regional aplicável (adiados expressamente pelo proprietário), e alterações do binário final. Não confundir ausência de formulário no Brasil com reprovação. Antes de monetizar nas regiões aplicáveis, validar as mensagens publicadas com ambiente de teste e sem tráfego real.
- Não clicar em anúncios reais para testar, nem estimular cliques. Não declarar monetização aprovada até obter evidência no painel.
- Avançar com itens 06–12 de conformidade e portões finais já documentados; não bloquear a preparação da Play por revisão AdMob que depende da ficha pública.
- Não fazer merge, deploy de produção, ativação de anúncios reais ou submissão/publicação sem autorização específica.
Fonte:
https://developers.google.com/admob/android/next-gen/privacy/play-data-disclosure

**Progresso administrativo: 6 de 7 atividades (85,7%).** 05.01–05.06 encerradas no escopo executável atual; 05.07 reservada para a fase final. A contagem não significa aprovação integral do AdMob nem autorização de tráfego real. Permanecem registradas a homologação UMP regional, autorização e injeção dos IDs no AAB, declarações Play/manifesto, vinculação à loja, verificação individual de app-ads.txt e revisão/aprovação AdMob após disponibilização pública.

**Ponto exato de retomada: preparação do aplicativo na Google Play Console, seção 5, item 06 — Segurança dos dados (preenchimento do formulário; preparação técnica e documental já realizada).** O aplicativo ainda não foi enviado à Google Play. Criar seu cadastro na Play Console se ainda inexistente; utilizar a documentação vigente para preencher os campos, sem repetir auditorias ou presumir submissão anterior. Prosseguir na ordem dos itens 06–12, respeitando os portões finais das seções 5 e 6, incluindo exclusão efetiva em produção, assinatura e AAB antes do envio. Não reabrir configurações administrativas do AdMob nem executar homologações já aprovadas. Nenhum merge, deploy, ativação de anúncios reais ou submissão/publicação autorizado por esta atualização documental.

## 8. Backlog, não autorização de desenvolvimento
Banner mais slim, novos formatos AdMob, SSV/mediação, otimizações, telemetria ampliada, escalabilidade, scanner adicional, cobertura ampliada e refatorações não impeditivas. Manter o MVP. Não tratar privacidade/segurança obrigatórias como backlog por conveniência.
Histórico detalhado: docs/10, 11, 14, 20, 22, 27, 28, 29, 30. Reabrir somente fonte necessária à tarefa atual; nenhuma instrução histórica de recomeçar testes prevalece sobre este documento.

## QA de interface — 18/12/2026

| Itens | Implementação e verificação no código |
| --- | --- |
| 1 | Revisados os textos visíveis em acesso, biometria, carteira, leitura de notas, recompensas e mensagens da conta. A política mantém a explicação sobre armazenamento e compartilhamento. |
| 2–7 | Retirado o aviso amarelo compartilhado. As abas Entrar e Criar conta usam verde e laranja. Os campos de entrada mostram Usuário e Senha e o botão mostra Acessar. O cadastro usa Usuário e Senha local. O controle de olho volta a ocultar a senha ao trocar de aba. |
| 8–12 | Mantidos o filtro numérico e o máximo de oito dígitos, inclusive zeros à esquerda. Rótulo ID do indicador. O registro público é explicado na política. O cadastro permite ler o documento combinado em uma janela rolável sem perder o formulário e exige um único aceite. Rodapé público removido. Suporte exige sessão desbloqueada. |
| 13–18 | Atualizados os rótulos de autenticação, restauração, bloqueio e estado do cofre, sessão atual e proteções. |
| 19–24 | Removidas as linhas sobre Keystore e duplicidade. Salvaguardas identifica as proteções restantes. Revisados o status da chave e o rótulo Excluir conta e todos os dados. O contato por e-mail continua no botão de solicitação, sem endereço duplicado no card. |
| 25–29 | Cada resposta aparece abaixo da pergunta. Atualizados o título da anotação e a ação de registro sem a mensagem antiga. Configurações e Perfil abrem os mesmos termos e política combinados. |
| 30–32 | Check-in mantém ação e recompensa e mostra a sequência em linha própria nos dois estados. Simplificados o texto de QR Levels e os cards de missões. Missões já cadastradas usam a descrição atual do catálogo e conservam progresso e resgates. |
| 33 | O botão Copiar ID de convite grava a própria sequência de dígitos no clipboard, inclusive zeros iniciais. |
| 34 | Estatísticas agrupa atividade e saldos em blocos de uma ou duas colunas conforme a largura. O gráfico mantém até sete notas e valores com quebra de linha. O estado sem notas continua disponível. |

**Validação reaproveitada.** A suíte completa da base passou na [execução 49626171835](https://github.com/marcelorobadell/QR-GAME-ANDROID-2/actions/runs/49626171835). Entre seu commit e a base desta branch mudaram apenas scripts e workflows de QA. Esse resultado cobre as partes preservadas. O cenário de emulador da base falhou na [execução 49636395450](https://github.com/marcelorobadell/QR-GAME-ANDROID-2/actions/runs/49636395450) e não conta como aprovação de login em dispositivo.

**Conferido nesta revisão.** Diferenças sem erros de espaços, sintaxe Python do roteiro de emulador, leitura do YAML e verificações estáticas dos rótulos, do limite de ID, do aceite, da proteção de rota, do valor copiado e das condições dos layouts.

**Validação Android pendente.** O CI desta branch prepara APK debug de homologação, verifica assinatura e seleciona os testes Compose 21a–21d, a política de rotas, o cadastro online e a gamificação. O teste de cadastro verifica aceite, limite de oito dígitos e alternância da senha. O teste de convite lê o conteúdo copiado. Para o aparelho, conferir entrada e cadastro, voltar do documento combinado, suporte após autenticação, check-in antes/depois e estatísticas em tela estreita e com fonte ampliada. Registrar o resultado e o artefato após confirmação do proprietário.

### Resultado da validação Android — 18/12/2026

A [execução 50338669636](https://github.com/marcelorobadell/QR-GAME-ANDROID-2/actions/runs/50338669636) concluiu o job Android com sucesso no commit `47b865d8`. Passaram a compilação debug, a verificação da assinatura, a inspeção do pacote e do alinhamento e os testes selecionados acima. A suíte completa permaneceu coberta pela referência da base para o código preservado. O arquivo ZIP baixado corresponde ao digest do GitHub e o APK extraído passou na verificação de integridade. APK de homologação: 30.266.756 bytes, SHA-256 `44a63ac4993df8dbbadbff051fc5f3ef29714d8f479e74719c0924642d19a31f`. Instalação e revisão visual no dispositivo continuam pendentes.

### Segunda revisão — cadastro, foto, suporte e carteira

| Anotações | Alteração e verificação |
| --- | --- |
| 01–02 | O rótulo no cadastro é Senha. O aceite mantém a mesma validação e usa branco sobre azul-escuro nos dois temas. Conferência de texto e contraste calculado de 15,53:1. |
| 03 | O toque no emblema ou no nome da moldura oferece Adicionar foto ou Trocar foto. O seletor do Android fornece uma imagem, que é reduzida, orientada e salva como JPEG privado da conta. A imagem original pode ser removida após a cópia. A foto fica fora da sincronização e dos backups exportados. Na exclusão integral, a limpeza da imagem ocorre após a confirmação do QR Friends. Nenhuma migração de banco. |
| 04–06 | A resposta sobre os dados usa a comparação com carteira de hardware solicitada e mantém a instrução do backup. A pergunta de QR-XP termina em U$-D e a resposta menciona somente níveis e conquistas. |
| 07 | O texto sobre o marco explica que QR-Coin pode ser trocada por U$-D e mantém a observação sobre o marco de 500 U$-D. Sem alteração nas regras de conversão. |

**Verificação.** Conferidos os textos, o cálculo de contraste, as ligações de interface, a seleção de testes no YAML e o diff. Reaproveitada a [execução anterior aprovada](https://github.com/marcelorobadell/QR-GAME-ANDROID-2/actions/runs/50338669636) para os fluxos preservados. O CI desta revisão seleciona o teste de cadastro, o de abertura/cancelamento da opção de foto e o de persistência, isolamento e exclusão com tentativa repetida. Aguardam resultado a compilação, a assinatura e esses testes. A escolha de uma foto pela galeria e a aparência final dependem de conferência no dispositivo.

### Resultado da segunda revisão — 18/12/2026

A [execução 50351669050](https://github.com/marcelorobadell/QR-GAME-ANDROID-2/actions/runs/50351669050) aprovou o commit `3264bdd6`. O relatório Gradle registra três testes executados, todos aprovados: cadastro, abertura e cancelamento da opção de foto, e persistência e exclusão da foto por conta. A instalação e a seleção pela galeria no aparelho continuam pendentes. O CI verificou a assinatura debug e o alinhamento. O ZIP baixado corresponde ao digest do GitHub. APK `QR-Game-Correcoes-QA-R2.apk`, 30.283.140 bytes, SHA-256 `b43af46acb24cbd19cc58e1989761e9133ef1910ee341241b61efdda6eca9505`.

### 19/12/2026 — Leitura de QR por câmera e foto

| Alteração | Comportamento e validação |
| --- | --- |
| Visor | CameraX 1.5.0 já constava no catálogo do projeto. O PreviewView aplica FILL_CENTER e acompanha o ciclo de vida. A câmera traseira tem preferência. A interface usa o estado do fluxo de vídeo e a disponibilidade da lanterna. O controle de foco foi mantido. |
| Quadros ao vivo | ImageAnalysis mantém o último quadro, com um único executor e limite de frequência de análise. O leitor considera recorte e espaçamento real do plano Y. Cada ImageProxy é liberado no finally. Um QR mantido no visor não dispara confirmações a cada quadro. |
| Galeria | O Photo Picker existente entrega a URI para decodificação fora da thread da interface. A imagem tem resolução de leitura limitada. Cancelar a seleção preserva o formulário. Há mensagens para falha de abertura, ausência de QR e rejeição fiscal. |
| Tratamento da nota | ZXing Core 3.5.4 vem no APK. Câmera e galeria aproveitam o mesmo parser e formulário. Não há serviço de decodificação, chave de API, upload da nota ou abertura da URL. O total começa vazio quando não está no conteúdo. O usuário confirma o registro. |
| Valor e duplicidade | A extração do total em posição fixa aplica-se apenas ao payload de CF-e SAT modelo 59. As URLs NFC-e não alimentam esse campo com o ambiente da emissão. O repositório mantém verificação por chave e conta na transação existente. |

**Evidência local.** ZXing-C++ leu a foto do cupom e a captura do visor recebidas na auditoria, com conteúdo idêntico (NFC-e v2, ambiente 1). Foi conferida a correspondência da base com a branch e foram validados o diff e a seleção de testes do workflow.

**Testes desta revisão.** O CI seleciona o parser fiscal (incluindo NFC-e nos ambientes 1 e 2 e valor explícito de SAT), o leitor Java (quadro girado com padding e recorte, JPEG e imagem vazia) e o teste de persistência que rejeita NFC-e sem total, registra a URL confirmada e reconhece a chave digitada como duplicada. Resultados anteriores das áreas preservadas: [QA da interface](https://github.com/marcelorobadell/QR-GAME-ANDROID-2/actions/runs/50338669636) e [segunda revisão](https://github.com/marcelorobadell/QR-GAME-ANDROID-2/actions/runs/50351669050). Pendentes o resultado do novo CI e a homologação física no Android. Verificar retrato e paisagem, foco, lanterna, foto da galeria com e sem permissão da câmera, retomada, valor da nota e segunda leitura sem crédito extra.

**Fontes oficiais.** [Análise e descarte de quadros no CameraX](https://developer.android.com/media/camera/camerax/analyze), [escala e recorte do PreviewView](https://developer.android.com/reference/androidx/camera/view/PreviewView.ScaleType), [Photo Picker](https://developer.android.com/training/data-storage/shared/photo-picker), [release do ZXing](https://github.com/zxing/zxing/releases/tag/zxing-3.5.4) e [manual do DANFE NFC-e, parâmetros do QR v2](https://www.nfe.fazenda.gov.br/PORTAl/exibirArquivo.aspx?AspxAutoDetectCookieSupport=1&conteudo=Dw3K4SSf2zg%3D#page=28).

### Resultado do QA do scanner e observações de campo — 19/12/2026

A [execução 50491386185](https://github.com/marcelorobadell/QR-GAME-ANDROID-2/actions/runs/50491386185) aprovou o commit `e322acc8`: 8 testes, 0 falhas e 0 ignorados. O proprietário confirmou a leitura pela câmera no aparelho. A nova evidência mostra que o formulário aceita valor autodeclarado e que o botão de demonstração de R$ 246,00 causa confusão. O índice de unicidade no Room protege por conta e chave; a exclusividade global e a comprovação do total no Android permanecem pendentes. A validação do scanner não homologa a concessão de créditos com valores autodeclarados. APK debug: `QR-Game-Scanner-QA.apk`. SHA-256: `c4cbbe048bd57638b953e28f7a5a519f2f3d4db55aad01f1af37082ee15ab1fb`. O esquema SQL do backend já prevê índice único de chave fiscal; sua aplicação no fluxo Android depende de integração.
