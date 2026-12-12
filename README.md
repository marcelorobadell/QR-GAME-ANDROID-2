# QR CASH GAME

**Slogan:** *Escaneie. Acumule. Evolua.*

Plataforma Android nativa (Kotlin + Jetpack Compose) de recompensas digitais gamificadas e economia virtual baseada na leitura de documentos fiscais (NFC-e / CF-e).

> **Estado Atual do Projeto (`0.8.1-decisoes-produto`):** **Fases 00 e 01 concluídas** (Blocos 01, 02 e 03 + **Anotação 007 aprovada**), **Fases 02–11 implementadas e alinhadas integralmente à economia virtual interna** (zero dinheiro real, zero PIX, zero saques financeiros e zero paridade fiduciária; fluxo exclusivo `QR-COIN → conversão interna → U$-D → Carteira Virtual → QR Store`, com preços v1.0 confirmados em `U$-D`, `QR-XP` dedicado à progressão/níveis/missões/conquistas/AdMob SSV e **Google AdMob** com **Test Ads** como única atividade financeira real autorizada para o proprietário do aplicativo). Faltam decisões pendentes em `docs/14`, provisionamento em VPS real, SDKs Maven online e Fases 12–17.

## Navegação da Documentação

- [00 - Visão Geral](docs/00%20-%20VISAO%20GERAL.md)
- [01 - Prompt de Continuação](docs/01%20-%20PROMPT%20DE%20CONTINUACAO.md)
- [02 - Arquitetura](docs/02%20-%20ARQUITETURA.md)
- [03 - Roadmap](docs/03%20-%20ROADMAP.md)
- [04 - Mapeamento Funcional](docs/04%20-%20MAPEAMENTO%20FUNCIONAL.md)
- [05 - Design System](docs/05%20-%20DESIGN%20SYSTEM.md)
- [06 - Economia Virtual](docs/06%20-%20ECONOMIA%20VIRTUAL.md)
- [07 - Banco de Dados](docs/07%20-%20BANCO%20DE%20DADOS.md)
- [08 - Documentação API](docs/08%20-%20DOCUMENTACAO%20API.md)
- [09 - Segurança](docs/09%20-%20SEGURANCA.md)
- [10 - Monetização AdMob](docs/10%20-%20MONETIZACAO%20ADMOB.md)
- [11 - Conformidade Google Play](docs/11%20-%20CONFORMIDADE%20GOOGLE%20PLAY.md)
- [12 - Checklist de Homologação](docs/12%20-%20CHECKLIST%20DE%20HOMOLOGACAO.md)
- [13 - Registro de Implementações](docs/13%20-%20REGISTRO%20DE%20IMPLEMENTACOES.md)
- [14 - Pendências](docs/14%20-%20PENDENCIAS.md)
- [15 - Decisões Técnicas](docs/15%20-%20DECISOES%20TECNICAS.md)
- [16 - Controle de Versões](docs/16%20-%20CONTROLE%20DE%20VERSOES.md)

## Stack Atual (Android + Artefatos Base de Backend)

- **Linguagem Android:** Kotlin + Coroutines / `StateFlow` / `ViewModel`
- **UI:** Jetpack Compose + Material 3 como base técnica + Design System exclusivo `QrCashTheme`
- **Tipografia Local:** `Space Grotesk`, `Plus Jakarta Sans`, `JetBrains Mono` (`app/src/main/res/font/`)
- **Navegação:** Navigation Compose (`22` destinos: `splash`, `onboarding`, `5` rotas principais com `QrCashBottomBar`/`QrCashNavRail` adaptativos e `15` rotas secundárias)
- **Persistência Local:** Jetpack DataStore (`UserPreferencesStore` incluindo consentimento UMP, `SessionTokenStore`) e Room/KSP (`QrCashDatabase` com `wallet_cache`, `fiscal_receipts_cache`, `ledger_entries_cache`, `sync_outbox`)
- **Rede / Contratos REST:** Retrofit + Moshi + OkHttp (`QrCashApiService`, `SecurityAndIdempotencyInterceptor` com `X-Idempotency-Key`) via injeção manual (`AppContainer`)
- **Monetização Modular (Fase 10):** `AdMobCoordinator` + `StagingAdMobSdkBridge` (6 formatos, consentimento UMP, cooldown, cota diária, IDs oficiais de teste e recompensa exclusivamente em `QR-XP`; monetização real restrita ao **Google AdMob** para o proprietário do aplicativo)
- **Artefatos Backend & CI/CD:** DDL MySQL 8+ (`backend/database/migrations/000001`–`000005`), rotas `/api/v1` (`backend/routes/api.php`), 12 controllers Laravel (`Bootstrap`, `Auth`, `Profile`, `Account`, `Wallet`, `Receipt`, `Exchange`, `Gamification`, `Friends`, `AdMobSsv`, `Rewards`, `Store`), serviços (`EconomyPrecisionService`, `FiscalAccessKeyValidator`, `SefazAdapterResolver`, `ReceiptSettlementService`), `backend/.env.example`, Nginx TLS 1.3, backup MySQL e workflow CI (`.github/workflows/android-ci.yml`) — aguardando provisionamento vivo em VPS Linux
- **Testes Verificados em JVM:** `EconomyMathTest`, `QrXpAndTechFoundationTest`, `NfeQrParserAndFiscalScanTest`, `EconomyGamificationAndFriendsTest`, `AdMobAndRewardsStoreTest`, `ExampleUnitTest` (JUnit 4); `ExampleRobolectricTest` requer download offline-bloqueado do jar SDK 36 neste container
