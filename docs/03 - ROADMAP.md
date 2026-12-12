# 03 — Roadmap de Implementação por Fases

| Fase | Escopo | Status Atual |
|---|---|---|
| **Fase 00** | Planejamento, domínios, arquitetura, banco, API, riscos e documentação | **Concluído** |
| **Fase 01** | Identidade visual, Design System, moedas, temas, navegação, todas as telas em modo demonstrativo + **Blocos 01, 02 e 03** | **Concluído (app Android); aguardando verificação visual em dispositivo** |
| **Fase 02** | Fundação tecnológica (DI manual `AppContainer`, Room/KSP, `OutboxSyncCoordinator`, Retrofit/Moshi, `SessionTokenStore`, DDL MySQL, controllers/middlewares Laravel `/api/v1`, Nginx/backup e CI/CD) | **Concluído em código/artefatos (aguardando deploy em VPS Linux e URL real)** |
| **Fase 03** | Usuários, autenticação, edição de perfis e exclusão de conta (LGPD) | **Implementado no app + controllers Auth/Profile/Account (aguardando VPS ativa para login remoto real)** |
| **Fase 04** | Camera2 ao vivo + parser estrutural NFC-e/Módulo-11 + anti-duplicidade SHA-256 + `ReceiptController` & `SefazAdapterResolver` | **Implementado (Camera2 + validação estrutural + API); aguardando ML Kit online e worker SEFAZ em VPS** |
| **Fase 05** | Economia QR-COIN (ledger atômico e regras versionadas no servidor) | **Implementado no app + API (`EconomyPrecisionService`, `WalletController` e `ReceiptSettlementService`); aguarda worker SEFAZ ao vivo** |
| **Fase 06** | Conversão QR-COIN → U$-D com idempotência server-side | **Implementado no app (`ExchangeScreen` + outbox) e API (`ExchangeController` atômico); aguardando VPS** |
| **Fase 07** | Carteira virtual interna sincronizada, extrato auditável e marco de 500 U$-D | **Implementado no app (`WalletScreen` exclusivamente interna + `refreshWalletFromServer`) e API (`WalletController`); sem resgates financeiros/PIX** |
| **Fase 08** | Programa QR Friends com antifraude e verificação server-side | **Implementado no app (`FriendsScreen` + `REFERRAL_LINK` anti-autoindicação) e API (`FriendsController` + qualificação em `ReceiptSettlementService`)** |
| **Fase 09** | Missões, Níveis (01–10) e Conquistas orientados por eventos reais | **Implementado no app (`MISSION_CLAIM` em outbox) e API (`GamificationController` + DDL `000003`); aguarda VPS** |
| **Fase 10** | Monetização Google AdMob (Consentimento UMP, cache, cooldown, SSV para QR-XP — única receita financeira real autorizada para o proprietário) | **Implementado em arquitetura modular + API (`AdMobCoordinator`, `AdMobSsvController`, DDL `000004`); aguarda SDK Maven e VPS** |
| **Fase 11** | Central de Recompensas e QR Store expansível em `U$-D` conectadas à API | **Implementado no app (`RewardsScreen`/`StoreScreen` sincronizáveis com compras em `U$-D` + `STORE_UNLOCK` outbox) e API (`RewardsController`, `StoreController`); aguarda VPS** |
| **Fase 12** | Painel Administrativo Web (gestão da economia virtual, `QR Store`, missões, campanhas, usuários, antifraude, auditoria e AdMob; sem saques/PIX) | **Não iniciado** |
| **Fase 13** | Hardening de segurança, Play Integrity e antifraude em produção | **Não iniciado** |
| **Fase 14** | Consolidação da economia virtual interna, conversões, integridade de saldos, inventário e aquisições na QR Store | **Não iniciado** |
| **Fase 15** | Otimização, acessibilidade e homologação integral em dispositivos | **Não iniciado** |
| **Fase 16** | Auditoria final de conformidade Google Play & AdMob | **Não iniciado** |
| **Fase 17** | Preparação para publicação em produção | **Não iniciado** |
