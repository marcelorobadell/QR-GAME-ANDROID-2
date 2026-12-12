# 10 — Monetização Google AdMob (Arquitetura Modular)

## Formatos Previstos (Fase 10)
- Banner, Native Ads (com selo `"Publicidade"` explícito), Interstitial, Rewarded, Rewarded Interstitial e App Open.

## Regras Inegociáveis de Conformidade
1. **Separação Monetária e Fonte Única de Receita Real:** A monetização pelo **Google AdMob** destinada ao proprietário do aplicativo é a **única atividade financeira real autorizada** no projeto. Anúncios recompensados concedem ao jogador **exclusivamente QR-XP** (experiência/progressão). A hipótese antiga de conceder `2 U$-D` por anúncio permanece **definitivamente desativada**, mantendo `U$-D` exclusivamente para conversões de `QR-COIN`, indicações qualificadas, campanhas autorizadas e compras internas na `QR Store`.
2. **Consentimento:** Integração obrigatória com UMP SDK (Google User Messaging Platform) antes de carregar anúncios em produção.
3. **Controle Operacional:** Flags remotas por formato, controle de frequência (cooldown), cache, IDs oficiais de teste em debug e validação server-side (`POST /api/v1/ads/ssv/rewarded`) para recompensas.

## Estado Atual no Código (Fase 10)
- **Camada Modular Implementada (`domain/ads/AdMobCoordinator.kt`):** Gerencia os 6 formatos (`BANNER`, `NATIVE`, `INTERSTITIAL`, `REWARDED`, `REWARDED_INTERSTITIAL`, `APP_OPEN`) com separação estrita de ambiente (`TEST_DEVELOPMENT` com os IDs oficiais de teste do Google AdMob vs `PRODUCTION`), consentimento UMP persistido em `UserPreferencesStore`, cache de formatos habilitados, controle de frequência (cooldown de 60s), cota diária (`8/dia`), guarda anti-sobreposição e trava em código impedindo qualquer recompensa diferente de `QR-XP`.
- **Backend SSV (`AdMobSsvController` + DDL `000004`):** Endpoints `GET /api/v1/ads/config` e `POST /api/v1/ads/ssv/rewarded` (`idempotency`) rejeitam qualquer `reward_unit != 'QR_XP'` (gerando `fraud_signals`), validam cooldown/cota diária, verificam unicidade de `ad_network_tx_id` em `ad_reward_logs` e lançam `QR-XP` atomicamente no `ledger_transactions`.
- **Pendência Maven:** A interface `AdMobSdkBridge` opera com `StagingAdMobSdkBridge` até que `com.google.android.gms:play-services-ads` e `com.google.android.ump:user-messaging-platform` sejam vinculados em ambiente com acesso ao repositório Maven.
- A tela `RewardsScreen` exibe o gate de consentimento UMP, status de cooldown/cota no card `"PUBLICIDADE • RECOMPENSA QR-XP"` e slot nativo rotulado `"Publicidade"`, enfileirando `AD_REWARD_SSV` em `sync_outbox`.
