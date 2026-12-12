# 10 — Monetização Google AdMob (Arquitetura Modular Local-First)

## Formatos Previstos
- Banner, Native Ads (com selo `"Publicidade"` explícito), Interstitial, Rewarded, Rewarded Interstitial e App Open.

## Regras Inegociáveis de Conformidade
1. **Separação Monetária e Fonte Única de Receita Real:** A monetização pelo **Google AdMob** destinada ao proprietário do aplicativo é a **única atividade financeira real autorizada** no projeto. Anúncios recompensados concedem ao jogador **exclusivamente `QR-XP`** (experiência/progressão). A hipótese antiga de conceder `2 U$-D` por anúncio permanece **definitivamente desativada**.
2. **Consentimento:** Integração obrigatória com UMP SDK antes de carregar anúncios em produção.
3. **Controle Operacional Local:** Flags configuradas em `EconomyRulesConfig`, controle de frequência (cooldown de `60s`), cota diária (`8/dia`), IDs oficiais de teste e persistência no Room (`local_ad_rewards`) para impedir duplicidade de `adNetworkTxId` e reidratar a contagem diária ao reiniciar o app.

## Estado Atual no Código (`0.9.0-local-first`)
- **Camada Modular (`domain/ads/AdMobCoordinator.kt`):** Gerencia os 6 formatos com separação estrita (`TEST_DEVELOPMENT` usando IDs oficiais de teste do Google AdMob vs `PRODUCTION`), consentimento UMP persistido em `UserPreferencesStore`, cache de formatos habilitados, cooldown, teto diário hidratado via `hydrateDailyUsage()`, prevenção de sobreposição e trava estrutural `require(rewardUnit == CurrencyUnit.QR_XP)`.
- **Persistência Local de Recompensas (`LocalEcosystemRepository.recordRewardedAdXp`):** Grava `LocalAdRewardEntity` com índice `UNIQUE(accountId, adNetworkTxId)` e lança `QR-XP` atomicamente em `local_wallets` e `local_ledger`.
- **Limitação Transparente e Pendência Maven:** Sem backend SSV ativo e antes da vinculação dos SDKs Maven (`play-services-ads` e `user-messaging-platform`), a exibição utiliza `StagingAdMobSdkBridge` e IDs oficiais de teste, sem validação SSV criptográfica remota.
