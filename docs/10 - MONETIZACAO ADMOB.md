# 10 — Monetização Google AdMob (Arquitetura Modular Local-First)

> **Continuidade vigente — 14/12/2026, 22h51:** consultar primeiro [31 — Continuidade MVP e liberação Google Play](31%20-%20CONTINUIDADE%20MVP%20E%20LIBERACAO%20GOOGLE%20PLAY.md). Este é o estado consolidado após confronto com código, CI e infraestrutura. Próximo item: **05 — configuração definitiva do AdMob**. Política pública publicada, canal externo definido; exclusão em produção, assinatura/AAB adiados para a fase final. Mudança de visibilidade do registro dispensada conforme decisão registrada em docs/01 e docs/11, sem atestar conformidade dos dados. AdMob: seis aceites preservados, 07 aprovado no cenário observado, critério de botão no cadastro não aplicável; validação UMP obrigatória regional pendente conforme aplicabilidade. As seções abaixo são histórico e não devem reabrir atividades aprovadas.

## Formatos Previstos
- Banner, Native Ads (com selo `"Publicidade"` explícito), Interstitial, Rewarded, Rewarded Interstitial e App Open.

## Regras Inegociáveis de Conformidade
1. **Separação Monetária e Fonte Única de Receita Real:** A monetização pelo **Google AdMob** destinada ao proprietário do aplicativo é a **única atividade financeira real autorizada** no projeto. Anúncios recompensados concedem ao jogador **exclusivamente `QR-XP`** (experiência/progressão). A hipótese antiga de conceder `2 U$-D` por anúncio permanece **definitivamente desativada**.
2. **Consentimento:** Integração obrigatória com UMP SDK antes de carregar anúncios em produção.
3. **Controle Operacional Local:** Flags configuradas em `EconomyRulesConfig`, controle de frequência (cooldown de `60s`), cota diária (`8/dia`), IDs oficiais de teste e persistência no Room (`local_ad_rewards`) para impedir duplicidade de `adNetworkTxId` e reidratar a contagem diária ao reiniciar o app.

## Estado Atual no Código (`0.9.0-local-first`)
- **Camada Modular (`domain/ads/AdMobCoordinator.kt`):** Gerencia os 6 formatos com separação estrita (`TEST_DEVELOPMENT` usando IDs oficiais de teste do Google AdMob vs `PRODUCTION`), estado de consentimento simulado/local persistido em `UserPreferencesStore` (não integração com SDK UMP), cache de formatos habilitados, cooldown, teto diário hidratado via `hydrateDailyUsage()`, prevenção de sobreposição e trava estrutural `require(rewardUnit == CurrencyUnit.QR_XP)`.
- **Persistência Local de Recompensas (`LocalEcosystemRepository.recordRewardedAdXp`):** Grava `LocalAdRewardEntity` com índice `UNIQUE(accountId, adNetworkTxId)` e lança `QR-XP` atomicamente em `local_wallets` e `local_ledger`.
- **Limitação Transparente e Pendência Maven:** Sem backend SSV ativo e antes da vinculação dos SDKs Maven (`play-services-ads` e `user-messaging-platform`), a camada usa `StagingAdMobSdkBridge`, que retorna disponibilidade para IDs oficiais de teste; não carrega nem exibe anúncios reais do SDK e não possui validação SSV criptográfica remota.

## Configuração confirmada no código — 14/12/2026
| Formato | Habilitado por padrão | Cooldown | Cota diária |
|---|---|---|---|
| Banner | Sim | 0 s | 100 |
| Native | Sim | 0 s | 100 |
| Interstitial | Não | 180 s | 4 |
| Rewarded | Sim | 60 s | 8 |
| Rewarded Interstitial | Não | 120 s | 4 |
| App Open | Não | 300 s | 3 |
Fonte: EconomyRulesConfig.defaultAdConfigs; ambos formatos recompensados usam 80 QR-XP. Flags não representam formatos efetivamente servidos. AdMobCoordinator.kt:114–125 implementa bridge staging; app/build.gradle.kts não inclui SDK Ads/UMP. SDKs, consentimento real e homologação de entrega publicitária permanecem pendentes. [Estado atual](20%20-%20ESTADO%20ATUAL%20E%20RASTREABILIDADE.md).


## Estado vigente — escopo MVP autorizado em 14/12/2026
Proprietário encerrou o ciclo de ampliações, otimizações e testes não indispensáveis; cadastro, QR Friends, backup e homologações funcionais aceitos como suficientes para primeira versão. Foco exclusivo: AdMob real, conformidade Play, falhas críticas/segurança/privacidade, release final. Não publicar ou alterar produção sem autorização específica. Mantém-se a ADR-005: recompensa exclusivamente 80 QR-XP, sem U$-D, PIX, dinheiro ou transferência; cota 8/dia e intervalo 60 s. Não reabrir a hipótese antiga de recompensa em U$-D.

### Integração inicial real (QA)
- GMA Next-Gen SDK `com.google.android.libraries.ads.mobile.sdk:ads-mobile-sdk:1.7.0` e UMP `com.google.android.ump:user-messaging-platform:4.0.0`, versões dos guias oficiais consultados em 14/12. Min SDK existente 24, compile SDK 36. IDs de teste oficiais fixos em debug (App ID ~3347511713, banner adaptativo /9214589741, rewarded /5224354917); release depende de três propriedades Gradle `admobAppId`, `admobBannerId`, `admobRewardedId`; IDs inválidos, demo, de publishers distintos ou ausentes desabilitam solicitações em release. Não confundir fallback de metadata do manifesto com habilitação de anúncios reais. Não usar tráfego de produção para testes.
- Implementação `RealAdMobRuntime.kt`: atualização UMP na sessão, formulário oficial quando exigido, inicialização do SDK em background após permissão `canRequestAds()`, opções de privacidade em Configurações/Recompensas, falha fechada sem bloquear demais telas. Preferência antiga simulada não é fonte de autorização.
- MVP selecionado pela execução: banner adaptativo fixo na tela Recompensas (fora do conteúdo rolável) e rewarded solicitado voluntariamente pelo jogador. Sem interstitial automático, app open, rewarded interstitial ou native no MVP; formatos planejados continuam no modelo e estão desabilitados em runtime. Não há funcionalidade publicitária real previamente homologada sendo removida. Demais formatos e mediação/SSV ficam em backlog.
- Rewarded: evita sobreposição, carrega mediante ação explícita, revalida tela/conta/rede/atividade antes de mostrar, somente callback de recompensa do Google seguido de fechamento libera crédito. Usa ID local único por tentativa (não equivale a ID transacional SSV), persistência Room idempotente, conta originadora explícita e recompensa fixa QR-XP. Em indisponibilidade, erro ou encerramento sem recompensa, não credita. Sem SSV/mediação nesta versão. Limite local não equivale a antifraude de servidor. Não condicionar acesso a serviços à publicidade.
- Commits de implementação: 7a497daa9383b578283779dc78ecf676c3aba826 e f251003133194c894f7bbfa1162ac7eac27e2d9f. Teste novo focado em gate de consentimento e callback negativo/positivo; run Android CI 49424403239 iniciado, resultado pendente na hora do registro. Compilação e entrega real de anúncios ainda não comprovadas; não declarar conclusão da etapa.
- Configuração de produção a executar após QA: criar/vincular app Android com pacote com.aistudio.qrcashgame.xkqzpm, copiar App ID e IDs dos blocos Banner e Rewarded (identificadores públicos, não credenciais), configurar reward 80 QR-XP, publicar mensagens de privacidade apropriadas no painel AdMob, usar refresh recomendado pelo Google e nunca incentivar cliques. Verificar público-alvo antes da liberação; não assumir classificação etária. Configurar app-ads.txt e verificar elegibilidade conforme o painel AdMob (domínio público/ficha da loja). Não ativar anúncios reais ou publicar sem autorização.
- Homologação indispensável apenas do novo SDK: build QA, consentimento e reabertura de opções, banner teste, vídeo completado = 80 QR-XP uma vez, fechar sem prêmio não credita, funcionamento normal sem ad/no fill. Inspecionar manifesto mesclado/permissões AD_ID e alinhamento 16 KB do APK alterado; o APK antigo 8/8 ELF não prova novas dependências. Não repetir roteiro QR Friends/backup. Assinatura definitiva/AAB ficam para o final. Configuração Google Play: contém anúncios, Data Safety refletindo SDK efetivo, ID de publicidade, política pública e canal de exclusão, público-alvo/classificação, demais campos obrigatórios. Versão definitiva somente após resolução de bloqueios.

### Referências oficiais
- https://developers.google.com/admob/android/next-gen/quick-start
- https://developers.google.com/admob/android/next-gen/privacy
- https://developers.google.com/admob/android/next-gen/banner
- https://developers.google.com/admob/android/next-gen/rewarded
- https://support.google.com/admob/answer/7313578
- https://developers.google.com/admob/android/next-gen/privacy/play-data-disclosure
- https://support.google.com/googleplay/android-developer/answer/9859455
