# Homologação física AdMob — MVP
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
