# QR CASH GAME

**Slogan:** *Escaneie. Acumule. Evolua.*

Aplicativo Android nativo (Kotlin + Jetpack Compose) de economia virtual interna e gamificação baseado na leitura de documentos fiscais (NFC-e / CF-e), operando em **arquitetura Local-First**.

> **Estado Atual do Projeto (QR Friends + backup integral homologado em 2026-12-13):** Arquitetura **Local-First** no módulo Android (`app/`), preservando o Design System exclusivo, a economia virtual 100% interna (`QR-COIN → conversão interna → U$-D → Carteira Virtual → QR Store` e `QR-XP` para progressão/AdMob) e a integração definitiva do **QR Friends** conectada ao Worker `qr-game-api` v1.2.0 (`https://qr-game-api.dietasmilenares.workers.dev`) com autenticação criptográfica **ECDSA P-256 (`QRGAME-V1`)** e regras econômicas definitivas (`5 U$-D` para indicador e indicado). **O aplicativo não depende de VPS dedicada, backend Laravel, MySQL remoto ou painel administrativo web para funcionar** (`backend/` permanece em disco apenas como legado desacoplado).

**Referência vigente:** [Estado atual e rastreabilidade](docs/20%20-%20ESTADO%20ATUAL%20E%20RASTREABILIDADE.md). Os resultados abaixo são históricos, não homologação integral da QA.

## Estado da homologação (atualizado em 14/12/2026)

- Nove testes do roteiro QR Friends concluídos e aprovados segundo relato do proprietário; teste 09 reexecutado após correção do backup.
- Código homologado `982068b9a685df05fbd6b7ee7eb2ce05a22d558f` consolidado em `main` por fast-forward. [CI de homologação](https://github.com/dietasmilenares/QR-GAME-ANDROID-2/actions/runs/49122347198) e [CI pós-consolidação](https://github.com/dietasmilenares/QR-GAME-ANDROID-2/actions/runs/49158676776) concluídos com sucesso (APK debug, assinatura e testes).
- Anotações 001 (rotação em Configurações → Segurança) e 002 (backup integral) concluídas e aprovadas nos cenários homologados. Commit de código `afe637e5a173e282beb4fd5748a2da74f0ed9fdc`; [CI 49211875682](https://github.com/dietasmilenares/QR-GAME-ANDROID-2/actions/runs/49211875682) concluído com sucesso (APK debug, verificação de assinatura e testes unitários/Robolectric); aprovação física da nova localização relatada pelo proprietário em 14/12/2026.
- Ainda não liberado para produção: segurança, privacidade/termos, Google Play, AdMob/UMP, AAB release e pendências do produto (ver docs/14).
- U$-D é unidade virtual própria, sem equivalência ou conversão em dinheiro real.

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

- [17 - Build Debug CI](docs/17%20-%20BUILD%20DEBUG%20CI.md)
- [18 - Homologação física](docs/18%20-%20HOMOLOGACAO%20FISICA%202026-12-13.md)
- [Recuperação QR Friends](docs/RECUPERACAO-QR-FRIENDS.md)

## Stack Atual (Android Local-First + QR Friends)

- **Linguagem & Arquitetura Android:** Kotlin + Coroutines / `StateFlow` / `ViewModel` + injeção manual (`AppContainer`)
- **UI & Design System:** Jetpack Compose + Material 3 + Design System exclusivo `QrCashTheme` (suporte dinâmico ao tema adquirível `str-1` Obsidian Gold)
- **Tipografia Local:** `Space Grotesk`, `Plus Jakarta Sans`, `JetBrains Mono` (`app/src/main/res/font/`)
- **Navegação & Auth Gate:** Navigation Compose com **`23` destinos** (`splash`, `onboarding`, `auth`, `5` rotas principais com `QrCashBottomBar`/`QrCashNavRail` adaptativos e `15` rotas secundárias), protegidos por `AppRouteGatePolicy` + bloqueio automático por inatividade
- **Persistência Local & Backup:** Room/KSP **v4** (`QrCashDatabase` com `12` tabelas locais e migrações não destrutivas `MIGRATION_1_2` / `MIGRATION_2_3` / `MIGRATION_3_4`) + Jetpack DataStore (`UserPreferencesStore`, `LocalAuthStore`) + Backup Criptografado AES-256-GCM/PBKDF2 via Storage Access Framework (`CreateDocument` / `OpenDocument`; esquema 2 inclui chave ECDSA recuperável e eventos de indicação, dentro do envelope cifrado; senha mínima de 12 caracteres para backup integral)
- **Segurança Local, ECDSA & Biometria:** `LocalCryptoVault` (`PBKDF2WithHmacSHA256` 600k iterações para novos hashes/backups (legado 120k–600k) + salt aleatório, Android Keystore AES-256-GCM e HMAC-SHA256) + `QrFriendsCrypto` (ECDSA P-256 `secp256r1` com `PortableEcdsaKeyProvider`, cifragem local por AES do Android Keystore e suporte a chaves legadas não exportáveis, SEC1 65B -> 87c Base64URL, P1363 64B, assinatura canônica `QRGAME-V1`, rotação resiliente com preservação de dupla chave durante confirmação incerta) + `BiometricUnlockHelper` opcional
- **Configuração Econômica Centralizada:** `EconomyRulesConfig` (`RULE_VERSION = "v1.0"`, catálogo `QR Store` em `U$-D`, indicação `5 U$-D` para indicador e indicado, missões, níveis, conquistas, limites AdMob em `QR-XP`)
- **QR Friends & Contratos Externos:** `QrFriendsApiGateway` (`HttpsUrlConnection` conectado ao `qr-game-api` v1.2.0 + `ConnectivityObserver`, validação estrita de `/v1/health`, paginação segura e eventos `referral.created`, zero segredos no APK) e `LocalOnlyFiscalLookupGateway` (validação fiscal estrutural local sem simulação falsa da SEFAZ)
- **Monetização Modular (Google AdMob):** `AdMobCoordinator` + `StagingAdMobSdkBridge` (6 formatos, consentimento UMP, cooldown, cota diária hidratada no Room, deduplicação local de `ad_network_tx_id`, IDs oficiais de teste e recompensa travada exclusivamente em `QR-XP`)
- **Legado Desacoplado em Disco:** `backend/` preservado no repositório apenas como histórico/legado da fase anterior, sem qualquer acoplamento no código Android nem dependência operacional
- **Testes Automatizados (11 arquivos de suítes JVM/Robolectric; cobertura física por API não comprovada):** `QrFriendsIntegrationTest`, `StartupMigrationAndCrashAuditTest`, `EconomyMathTest`, `QrXpAndTechFoundationTest`, `NfeQrParserAndFiscalScanTest`, `EconomyGamificationAndFriendsTest`, `AdMobAndRewardsStoreTest`, `LocalFirstArchitectureTest`, `ExampleRobolectricTest` e `ExampleUnitTest` e `SecurityHardeningTest` (suíte aprovada no CI pós-consolidação; contagem atual não aferida nesta revisão)

## Auditoria pré-publicação — 14/12/2026

Primeira rodada registrada em [19 — Auditoria de Segurança](docs/19%20-%20AUDITORIA%20DE%20SEGURANCA.md), como histórico. Na QA, correções 01.01–07 e 01.10 implementadas, 01.08/09 parcialmente mitigadas; CI verde. Segurança final, exclusão remota, conformidade e AAB release pendentes.
