# QR CASH GAME

**Slogan:** *Escaneie. Acumule. Evolua.*

Aplicativo Android nativo (Kotlin + Jetpack Compose) de economia virtual interna e gamificação baseado na leitura de documentos fiscais (NFC-e / CF-e), operando em **arquitetura Local-First**.

> **Estado Atual do Projeto (`0.9.0-local-first`):** Reestruturação integral para **Arquitetura Local-First** concluída no módulo Android (`app/`), preservando o Design System exclusivo, a economia virtual 100% interna (`QR-COIN → conversão interna → U$-D → Carteira Virtual → QR Store` e `QR-XP` para progressão/AdMob) e todas as decisões confirmadas em `0.8.1-decisoes-produto`. **O aplicativo não depende de VPS dedicada, backend Laravel, MySQL remoto ou painel administrativo web para funcionar.** O diretório `backend/` permanece em disco exclusivamente como **legado desacoplado**, sem dependência no build Android. A única exceção externa planejada para indicações (`QR Friends`: leitor JSON público no GitHub + intermediário mínimo de escrita sem tokens no APK) está especificada em contrato e aguarda aprovação arquitetural em `docs/14`.

## Navegação da Documentação

- [00 - Visão Geral](docs/00%20-%20VISAO%20GERAL.md)
- [01 - Prompt de Continuação](docs/01%20-%20PROMPT%20DE%20CONTINUACAO.md)
- [02 - Arquitetura](docs/02%20-%20ARQUITETURA.md)
- [03 - Roadmap](docs/03%20-%20ROADMAP.md)
- [04 - Mapeamento Funcional](docs/04%20-%20MAPEAMENTO%20FUNCIONAL.md)
- [05 - Design System](docs/05%20-%20DESIGN%20SYSTEM.md)
- [06 - Economia Virtual](docs/06%20-%20ECONOMIA%20VIRTUAL.md)
- [07 - Banco de Dados](docs/07%20-%20BANCO%20DE%20DADOS.md)
- [08 - Documentação API e Contratos Externos](docs/08%20-%20DOCUMENTACAO%20API.md)
- [09 - Segurança](docs/09%20-%20SEGURANCA.md)
- [10 - Monetização AdMob](docs/10%20-%20MONETIZACAO%20ADMOB.md)
- [11 - Conformidade Google Play](docs/11%20-%20CONFORMIDADE%20GOOGLE%20PLAY.md)
- [12 - Checklist de Homologação](docs/12%20-%20CHECKLIST%20DE%20HOMOLOGACAO.md)
- [13 - Registro de Implementações](docs/13%20-%20REGISTRO%20DE%20IMPLEMENTACOES.md)
- [14 - Pendências](docs/14%20-%20PENDENCIAS.md)
- [15 - Decisões Técnicas](docs/15%20-%20DECISOES%20TECNICAS.md)
- [16 - Controle de Versões](docs/16%20-%20CONTROLE%20DE%20VERSOES.md)

## Stack Atual (Android Local-First)

- **Linguagem & Arquitetura Android:** Kotlin + Coroutines / `StateFlow` / `ViewModel` + injeção manual (`AppContainer`)
- **UI & Design System:** Jetpack Compose + Material 3 + Design System exclusivo `QrCashTheme` (suporte dinâmico ao tema adquirível `str-1` Obsidian Gold)
- **Tipografia Local:** `Space Grotesk`, `Plus Jakarta Sans`, `JetBrains Mono` (`app/src/main/res/font/`)
- **Navegação & Auth Gate:** Navigation Compose com **`23` destinos** (`splash`, `onboarding`, `auth`, `5` rotas principais com `QrCashBottomBar`/`QrCashNavRail` adaptativos e `15` rotas secundárias), protegidos por `AppRouteGatePolicy` + bloqueio automático por inatividade
- **Persistência Local & Backup:** Room/KSP v2 (`QrCashDatabase` com `11` tabelas locais e `MIGRATION_1_2` não destrutiva) + Jetpack DataStore (`UserPreferencesStore`, `LocalAuthStore`) + Backup Criptografado AES-256-GCM/PBKDF2 via Storage Access Framework (`CreateDocument` / `OpenDocument`)
- **Segurança Local & Biometria:** `LocalCryptoVault` (`PBKDF2WithHmacSHA256` 120k iterações + salt aleatório, Android Keystore AES-256-GCM e assinatura HMAC-SHA256 de saldos, proteção contra força bruta) + `BiometricUnlockHelper` (`android.hardware.biometrics.BiometricPrompt` opcional)
- **Configuração Econômica Centralizada:** `EconomyRulesConfig` (`RULE_VERSION = "v1.0"`, catálogo `QR Store` em `U$-D`, missões, níveis, conquistas, limites AdMob em `QR-XP`)
- **Contratos Externos Desacoplados:** `PendingApprovalReferralGateway` (ID numérica de `4` a `8` dígitos preservando zeros à esquerda; aguardando aprovação da arquitetura GitHub JSON + intermediário mínimo) e `LocalOnlyFiscalLookupGateway` (validação fiscal estrutural local sem simulação falsa da SEFAZ)
- **Monetização Modular (Google AdMob):** `AdMobCoordinator` + `StagingAdMobSdkBridge` (6 formatos, consentimento UMP, cooldown, cota diária hidratada no Room, deduplicação local de `ad_network_tx_id`, IDs oficiais de teste e recompensa travada exclusivamente em `QR-XP`)
- **Legado Desacoplado em Disco:** `backend/` preservado no repositório apenas como histórico/legado da fase anterior, sem qualquer acoplamento no código Android nem dependência operacional
- **Testes Verificados em JVM Pura:** `EconomyMathTest`, `QrXpAndTechFoundationTest`, `NfeQrParserAndFiscalScanTest`, `EconomyGamificationAndFriendsTest`, `AdMobAndRewardsStoreTest`, `LocalFirstArchitectureTest` e `ExampleUnitTest` (`30` testes passando; `ExampleRobolectricTest` segue requerendo artefato SDK 36 indisponível no container offline)
