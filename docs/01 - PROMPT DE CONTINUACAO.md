# 01 — Prompt de Continuação (Handover Técnico)

Este documento permite retomar o desenvolvimento exatamente do ponto atual sem perda de contexto.

## Estado Atual (`0.8.0-alinhamento-economia-interna`)
- **Alinhamento Conceitual, Documental e Funcional Concluído:** Removidos permanentemente quaisquer fluxos, rotas, tabelas, DTOs e textos relacionados a saques financeiros, PIX, transferências bancárias ou paridade com moedas fiduciárias (`RedemptionController` e `redemption_requests` excluídos; DDL `000005` adicionada). `QR Store` migrada integralmente para compras exclusivas em **`U$-D`** (lê-se *"U cifrão D"*) com `QR-XP` restrito a níveis, missões, conquistas, microinterações e AdMob SSV.
- **Fases 00–11:** Design System, 22 destinos Compose, Room/Outbox, Camera2 + `NfeQrParser`, `AdMobCoordinator` (UMP + `QR-XP`), `QR Store` em `U$-D`, `WalletScreen` exclusivamente interna e 12 controllers Laravel prontos em código/contratos.
- **Próximas Etapas Autorizáveis:** Provisionamento da API Laravel em VPS Linux com domínio real, instalação de SDKs Maven online (ML Kit Barcode, WorkManager e Google Mobile Ads + UMP SDK) e avanço para Fases 12–17 (Painel Administrativo Web focado em economia virtual e AdMob, Play Integrity, Fase 14 de consolidação da economia virtual interna e auditoria final).

## Instruções para Próxima Sessão
1. Consultar `docs/13 - REGISTRO DE IMPLEMENTACOES.md` e `docs/14 - PENDENCIAS.md` antes de codificar (preservando a **Anotação 007 do Bloco 01**, a **Pendência Documental — QR GAME** e as definições pendentes da gestão do produto para a finalidade final da meta `500 U$-D` e precificação definitiva da `QR Store`).
2. Jamais introduzir dinheiro real, PIX, saques financeiros, conversão para moeda fiduciária ou recompensa de `U$-D` por anúncios; manter **Google AdMob** como única atividade financeira real autorizada (para o proprietário do app).
3. Ao ter acesso ao repositório Maven/Gradle e VPS ativa, plugar `play-services-ads` + `user-messaging-platform` na interface `AdMobSdkBridge`, habilitar ML Kit Barcode + WorkManager, conectar `NetworkClientFactory` à URL real e ativar worker SEFAZ autenticado.
