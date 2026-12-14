# 10 — Monetização Google AdMob (Arquitetura Modular Local-First)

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
