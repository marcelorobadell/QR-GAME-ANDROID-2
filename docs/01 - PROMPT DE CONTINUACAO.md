# 01 — Prompt de Continuação (Handover Técnico)

Este documento permite retomar o desenvolvimento exatamente do ponto atual sem perda de contexto.

## Estado Atual (`0.8.1-decisoes-produto`)
- **Alinhamento & Decisões Confirmadas Aplicadas:** Removidos permanentemente PIX, saques financeiros, `RedemptionController` e paridade fiduciária; **Bloco 01 — Anotação 007** aplicada na Tela 2 do Onboarding (`"U$-D: a cada 100 mil QR-COINS acumulados, você poderá convertê-los em 1 U$-D. Sua meta inicial é alcançar 500 U$-D."`); preços oficiais v1.0 da `QR Store` confirmados em `U$-D` (`1,50` a `5,00 U$-D`, `is_demo_pricing = false`); mantidos `500 U$-D`, `100.000 : 1`, `5 U$-D` de indicação e **Test Ads** no AdMob.
- **Fases 00–11:** Design System, 22 destinos Compose, Room/Outbox, Camera2 + `NfeQrParser`, `AdMobCoordinator` (UMP + `QR-XP`), `QR Store` em `U$-D`, `WalletScreen` exclusivamente interna e 12 controllers Laravel prontos em código/contratos.
- **Próximas Etapas Autorizáveis:** Definir itens pendentes em `docs/14 - PENDENCIAS.md` (novo cashback %, recompensa/cooldown/limite do Rewarded AdMob e especificação segura do módulo futuro desbloqueado aos `500 U$-D`), provisionar VPS Linux + SDKs Maven online (ML Kit Barcode, WorkManager e Google Mobile Ads + UMP SDK) e avançar para Fases 12–17.

## Instruções para Próxima Sessão
1. Consultar `docs/13 - REGISTRO DE IMPLEMENTACOES.md` e `docs/14 - PENDENCIAS.md` antes de codificar (verificando itens pendentes do checklist de produto: Cashback %, Rewarded AdMob, Banco Virtual/Tabuleiro aos `500 U$-D` e Pendência Documental).
2. Jamais introduzir dinheiro real, PIX, saques financeiros, marca registrada de terceiros ("Monopoly"), terminologia bancária enganosa ou mecânica de jogo de azar. Manter **Google AdMob** como única atividade financeira real autorizada (para o proprietário do app).
3. Ao ter acesso ao repositório Maven/Gradle e VPS ativa, plugar `play-services-ads` + `user-messaging-platform` na interface `AdMobSdkBridge`, habilitar ML Kit Barcode + WorkManager, conectar `NetworkClientFactory` à URL real e ativar worker SEFAZ autenticado.
