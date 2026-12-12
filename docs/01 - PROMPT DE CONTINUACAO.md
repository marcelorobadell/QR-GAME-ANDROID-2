# 01 — Prompt de Continuação (Handover Técnico)

Este documento permite retomar o desenvolvimento exatamente do ponto atual sem perda de contexto.

## Estado Atual (`0.7.0-fase10-fase11`)
- **Fases 00 e 01 (Blocos 01, 02 e 03):** Concluídas no app Android (`QrCashTheme`, moedas em Canvas, Splash, Onboarding atualizado, 22 destinos Compose, `QR Wallet` responsiva e `QR-XP` integrado às microinterações).
- **Fases 02–09:** Implementadas no código Android (`AppContainer`, `QrCashDatabase`, `OutboxSyncCoordinator`, `SessionTokenStore`, `Camera2` + `NfeQrParser`, `WalletScreen` sincronizável, `FriendsScreen` antifraude, missões/níveis) e no backend Laravel (`Bootstrap`, `Auth`, `Profile`, `Account`, `Wallet`, `Receipt`, `Exchange`, `Gamification`, `Friends`, `Redemption`).
- **Fases 10 e 11 (AdMob Modular + Central de Recompensas & QR Store via API):** Implementadas no código Android (`AdMobCoordinator` com consentimento UMP persistido em DataStore, controle de frequência/cooldown, cota diária, cache por formato, prevenção de sobreposição, IDs oficiais de teste e bloqueio de `U$-D`; `RewardsScreen` e `StoreScreen` com sincronização remota e filas `AD_REWARD_SSV` + `STORE_UNLOCK` em `sync_outbox`) e no backend (`AdMobSsvController`, `RewardsController`, `StoreController` e migração DDL `000004`).
- **Próximas Etapas Autorizáveis:** Provisionamento da API Laravel em VPS Linux com domínio real, instalação de SDKs Maven online (ML Kit Barcode, WorkManager e Google Mobile Ads + UMP SDK) e avanço para Fases 12–17 (Painel Administrativo Web, Hardening Play Integrity, Resgates autorizados e Auditoria final).

## Instruções para Próxima Sessão
1. Consultar `docs/13 - REGISTRO DE IMPLEMENTACOES.md` e `docs/14 - PENDENCIAS.md` antes de codificar (preservando a **Anotação 007 do Bloco 01** e a **Pendência Documental — QR GAME** até autorização).
2. Não ativar valores reais financeiros, validação SEFAZ simulada como real ou recompensa de `U$-D` por anúncios.
3. Ao ter acesso ao repositório Maven/Gradle e VPS ativa, descomentar CameraX/ML Kit, plugar `play-services-ads` + `user-messaging-platform` na interface `AdMobSdkBridge`, conectar `NetworkClientFactory` à URL real e habilitar worker SEFAZ autenticado.
