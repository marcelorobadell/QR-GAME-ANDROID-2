# Homologação física AdMob — MVP

> **Continuidade vigente — 14/12/2026, 22h51:** consultar primeiro [31 — Continuidade MVP e liberação Google Play](31%20-%20CONTINUIDADE%20MVP%20E%20LIBERACAO%20GOOGLE%20PLAY.md). Este é o estado consolidado após confronto com código, CI e infraestrutura. Próximo item: **05 — configuração definitiva do AdMob**. Política pública publicada, canal externo definido; exclusão em produção, assinatura/AAB adiados para a fase final. Mudança de visibilidade do registro dispensada conforme decisão registrada em docs/01 e docs/11, sem atestar conformidade dos dados. AdMob: seis aceites preservados, 07 aprovado no cenário observado, critério de botão no cadastro não aplicável; validação UMP obrigatória regional pendente conforme aplicabilidade. As seções abaixo são histórico e não devem reabrir atividades aprovadas.
14/12/2026. APK QA do run 49424676124, artifact 16827445790. Proprietário confirmou instalação. Todos os resultados abaixo começam pendentes, salvo instalação relatada. Executar um teste por vez, inclusive no Live; registrar APROVADO, REPROVADO ou NÃO APLICÁVEL com observação. Não repetir cadastro, indicação, backup ou outros aceites anteriores. Somente IDs de teste; não clicar nos anúncios.

01 — Banner adaptativo
Abrir Recompensas. Verificar banner de teste na parte inferior, sem sobrepor conteúdo ou navegação.

02 — Consentimento UMP
Se o Google apresentar formulário de privacidade, revisar as opções. Se não aparecer, não presumir falha: pode não ser exigido na região/configuração. Registrar o comportamento.

03 — Anúncio recompensado
Anotar saldo QR-XP. Tocar voluntariamente em Assistir anúncio; verificar que o anúncio de teste abre sem travar. Não tocar na publicidade.

04 — Crédito da recompensa
Concluir o anúncio até a confirmação de recompensa e fechá-lo. Conferir crédito único de 80 QR-XP, sem alteração em U$-D.

05 — Intervalo entre anúncios
Após o crédito, conferir contador de 60 segundos e bloqueio de nova apresentação imediata. Após o intervalo, a opção deve voltar a ficar disponível quando permitido.

06 — Encerramento sem recompensa
Após o intervalo, iniciar outro anúncio e fechá-lo antes de obter a recompensa, se o formato permitir. Confirmar que não houve crédito. Se não for possível encerrar antes da recompensa, marcar NÃO APLICÁVEL.

07 — Opções de privacidade
Acessar Configurações > Privacidade dos anúncios. Verificar o comportamento da UMP e retorno normal ao aplicativo; formulário de revisão depende da exigência/configuração do Google.

08 — Estabilidade e indisponibilidade
Navegar para outra tela e voltar a Recompensas; verificar ausência de sobreposição, travamento e anúncio forçado. Se ocorrer falha de carregamento/no fill, verificar que o restante do aplicativo continua utilizável e sem crédito indevido. Não provocar falta de internet, pois o gate global já foi homologado.

O teto diário de 8 recompensas e a deduplicação têm testes automatizados; não exigir oito visualizações físicas adicionais. Native, interstitial, rewarded interstitial e app open não estão ativos no MVP. Não autoriza anúncios de produção ou publicação.


## Resultado vigente — homologação física de 14/12/2026

Resultados informados pelo proprietário no Live e classificação final solicitada expressamente no checklist. APK QA: run 49424676124, artifact 16827445790; CI concluído com sucesso.

| Teste | Status vigente | Observação |
|---|---|---|
| 01 — Banner adaptativo | APROVADO | Banner exibido na tela Recompensas. Preferência visual: banner mais slim (menor altura); melhoria não impeditiva, respeitar dimensões oficiais do SDK. |
| 02 — Consentimento UMP | PENDENTE | Formulário Google não apareceu; o link de política no cadastro não é o formulário UMP. Inicialmente classificado como reprovado no Live; classificação final solicitada: pendente de revisão de aplicabilidade e configuração. Ausência de formulário não comprova falha por si só. |
| 03 — Anúncio recompensado | APROVADO | Anúncio oficial de teste exibido e recompensa concedida. |
| 04 — Crédito de 80 QR-XP | APROVADO | Proprietário confirmou aumento de 80 QR-XP, U$-D inalterado. |
| 05 — Intervalo de 60 segundos | APROVADO | Botão bloqueado e reabilitado após 60 segundos. |
| 06 — Encerramento sem recompensa | APROVADO | Anúncio não permitiu fechamento antecipado pela interface; proprietário fechou e reabriu o aplicativo e confirmou saldo inalterado. Aceite restrito ao cenário realizado. |
| 07 — Opções de privacidade | PENDENTE | Toque em Configurações > Privacidade dos anúncios não apresentou interface visível. Inicialmente reprovado no Live; classificação final solicitada: pendente de revisão. |
| 08 — Estabilidade e navegação | APROVADO | Proprietário confirmou estabilidade e navegação satisfatórias. |

Total: 8 testes; 6 aprovados (75%), 2 pendentes de resolução (25%), 0 classificados como reprovados na lista vigente. Os oito foram abordados; os dois pendentes não estão aprovados. Observações originais preservadas, sem inventar evidências de SDK ou diagnóstico. Resultados físicos por relato do proprietário.

Item 02 do roteiro de lançamento (AdMob) permanece em andamento. Próxima ação: revisar somente UMP e opções de privacidade (testes 02 e 07), verificando aplicabilidade, configuração e retorno visível ao usuário. Não repetir os seis testes aprovados nem reabrir homologações de cadastro, indicações e backup. Banner slim é melhoria não impeditiva. Sem alteração de código, produção, anúncios reais ou publicação neste registro.


## Revisão direcionada 02 e 07 — 14/12/2026

Decisão autorizada pelo proprietário: não inserir botão de consentimento no cadastro; manter coleta automática UMP e exibir opções de privacidade somente quando requeridas pelo SDK. Fonte oficial: https://developers.google.com/admob/android/next-gen/privacy?hl=pt-BR. A ausência do formulário no cadastro brasileiro não comprova falha; o link geral da política permanece distinto da UMP. A causa da opção sem efeito era a visibilidade incondicional em SettingsScreen (via MainActivity) e a apresentação do card Recompensas mesmo sem requisito do SDK. A observação física não comprova o valor retornado pela UMP, portanto o diagnóstico do estado do dispositivo permanece em aberto.

Correção no commit e97537fa9e4ab2f4d6894e32d53fda775b4f01e9: ambos pontos de entrada passam a depender de privacyOptionsRequired; chamada desatualizada sem requisito não força novo consentimento; formulário requerido retorna feedback explícito de sucesso/falha; falhas preservam bloqueio de solicitações de anúncios quando não autorizadas. Cadastro, banner, rewarded, economia, backup e demais fluxos não alterados. Teste unitário adicional cobre independência entre autorização de anúncios e requisito da entrada de privacidade. Run 49431828463 iniciado; não declarar build ou execução aprovada até evidência. Política candidata esclarece a natureza condicional da opção; página externa não publicada.

### Homologação UMP mínima, sem repetir seis aceites

- Teste 02 (critério corrigido): não exigir botão no cadastro. Em região/configuração onde consentimento não é requerido, ausência de formulário é esperada; verificar consulta real do SDK. Quando exigido, formulário oficial automático e anúncios somente conforme canRequestAds. Não declarar aprovado o cenário obrigatório sem executá-lo.
- Teste 07: se PrivacyOptionsRequirementStatus != REQUIRED, entrada oculta em Configurações e Recompensas; quando REQUIRED, entrada visível e acionável, abre formulário oficial ou apresenta erro explícito, não simular sucesso. Registrar ambos cenários.
- O build QA normal mantém geografia real e IDs oficiais de teste. Para simular EEA, opção Gradle -PumpTestEea=true; em emulador de teste a identificação é automática, em aparelho físico obter o hash registrado pelo UMP em logcat (mensagem addTestDeviceHashedId), passar -PumpTestDeviceHash=HASH. Opcional -PumpTestReset=true reinicia somente consentimento UMP uma vez por processo de teste; não limpa contas/dados. Se o ID demo não fornecer mensagem de consentimento, utilizar -PumpTestAppId=APP_ID do titular com mensagem europeia publicada em Privacidade e mensagens no AdMob; banner/rewarded continuam IDs oficiais de teste. Nunca forçar geografia ou reset em release. Não inventar hash, ID ou disponibilidade de mensagem.
- Comando local QA: ./gradlew :app:assembleDebug -PqrFriendsStaging=true -PumpTestEea=true -PumpTestReset=true (acrescentar propriedades opcionais quando necessárias). Workflow manual android-ci.yml disponibiliza as mesmas opções apenas na branch QA. Não publicar mensagens nem alterar o painel sem autorização. Não afirmar teste EEA executado apenas pela compilação ou existência das flags.

Estado: 6/8 aprovados (75%); 02 e 07 pendentes da validação específica do novo candidato. Não reexecutar homologações já aprovadas. Banner slim permanece backlog não impeditivo. Sem promoção de produção, anúncios reais, merge ou publicação. Próximo passo: conferir CI, depois validar somente UMP conforme aplicabilidade; caso mensagem real não esteja disponível no ID demo, configurar a mensagem e o ID do titular na etapa de configuração AdMob.


## Validação do candidato UMP — 14/12/2026
Run 49431949340 concluído com sucesso, APK artifact 16830395230, commit de código 54ceb0692dffdb99dfc0f6e0e68d827c68418b26. Proprietário instalou o APK e confirmou que a opção Privacidade dos anúncios deixou de aparecer em Configurações: teste 07 aprovado no cenário observado (sem exigência aparente de revisão), sem prova independente do valor do SDK. Seis aceites anteriores preservados. Testes 02 e 07 no cenário de consentimento obrigatório permanecem pendentes. Critério 02 não exige botão no cadastro. Próximo passo: obter App ID do titular com mensagem europeia configurada/publicada no painel, manter unidades de anúncio oficiais de teste; simular EEA em emulador ou aparelho físico registrado com hash oficial UMP. A simulação não é garantida com o App ID demonstrativo nem com aparelho físico não registrado. Workflow preparado para execução manual; conector atual não oferece dispatch. Não gerar builds sem pré-requisitos nem alterar produção. Fonte: https://developers.google.com/admob/android/next-gen/privacy. Sem nova alteração de código.
