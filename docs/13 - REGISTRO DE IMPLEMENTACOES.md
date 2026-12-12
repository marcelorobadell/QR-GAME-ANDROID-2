# 13 — Registro de Implementações

## Rigor de Classificação
Status válidos: `Concluído` | `Implementado e não testado` | `Parcialmente implementado` | `Em desenvolvimento` | `Pendente` | `Bloqueado` | `Não iniciado`.

| Item | Fase | Status | Observação |
|---|---|---|---|
| Documentação técnica base e auditoria integral (18 arquivos) | 00 / Bloco 03 | Concluído | Estruturada em `README.md` e `docs/`, auditada contra o código real na Anotação 004 |
| Identidade visual, fontes locais e ícone adaptativo | 01 | Concluído | Fontes em `res/font/`, ícone adaptativo + mipmaps PNG |
| Aritmética econômica exata (`ExactEconomyMath`) | 01 | Concluído | Verificada por `EconomyMathTest` em JVM pura |
| Design System `QrCashTheme` + Tema Claro/Escuro/Sistema | 01 | Implementado e não testado em UI | Compilado e persistido via `UserPreferencesStore` (DataStore) |
| Moedas customizadas (`QR-COIN`, `U$-D`, `QR-XP`) em Canvas | 01 / Bloco 01 | Implementado e não testado em UI | `QrCoin3D`, `UsdUnitEmblem` (cédulas verdes) e `QrXpCrystal` |
| Navegação principal (5 abas) + 15 rotas secundárias (+ 2 iniciais) | 01 | Implementado e não testado em UI | Total de 22 destinos Compose com `QrCashBottomBar` / `QrCashNavRail` adaptativos |
| Fluxo demonstrativo isolado (`DemoEcosystemRepository`) | 01 | Parcialmente testado | Mutação e débito/crédito testados em JVM; UI validada por compilação |
| Bloco 01 — Anotações 001, 002, 003 e 005 | Bloco 01 | Implementado e não testado em UI | Textos da tela 1, título da tela 2 e ícone `UsdUnitEmblem` em cédulas verdes preservados |
| Bloco 01 — Anotações 004 e 006 (`QR-XP` na tela 2) | Bloco 01 → Bloco 03 | Substituído pelo Bloco 03 | Substituídas pela Anotação 001 do Bloco 03, que restaurou o `QR-XP` na tela 2 do tour inicial |
| Bloco 01 — Anotação 007 (Nova descrição do `U$-D`) | Bloco 01 | Pendente | Texto sugerido aguardando aprovação definitiva; não implementado |
| Bloco 02 — Anotação 001 (Botão Regra `v1.0` em QR Wallet) | Bloco 02 | Implementado e não testado em UI | `FlowRow` responsivo + botão `wallet_rule_version_btn` com modal detalhando a regra `v1.0` |
| Bloco 02 — Anotação 002 (Reestruturação QR-XP + Microinterações) | Bloco 02 | Concluído (lógica) / Aguardando UI | `QrXpMicrointeractionPulseBanner`, feedback tátil/sonoro unificado, `AnimatedLongCounter` e débito `QR Store` |
| Bloco 02 — Anotação 003 (Card Central de Resgates) | Bloco 02 | Implementado e não testado em UI | Cabeçalho ponderado, `RedemptionMetricPill` em 2 colunas responsivas (`Acumulado` / `Faltam`) |
| Bloco 03 — Anotações 001 e 002 (Tela 2 do Tour Inicial) | Bloco 03 | Implementado e não testado em UI | Restauração de `QrXpCrystal` + `"QR-XP: progressão e personalização"` e card reorganizado com hierarquia tipográfica, divisores e ícones |
| Bloco 03 — Anotação 003 (Tela 3 — Evolução) | Bloco 03 | Implementado e não testado em UI | Novo título `"Sua evolução abre novas possibilidades."` e descrição com quebra obrigatória antes de `"QR Cash Game."` em linha exclusiva |
| Bloco 03 — Anotação 004 (Auditoria documental completa) | Bloco 03 | Concluído | Divergências identificadas e corrigidas em `README.md` e `docs/00`–`16` |
| Fase 02 — Fundação Tecnológica Android (`Room`, `OutboxSyncCoordinator`, DI, `Retrofit/Moshi`, `SessionTokenStore`) | 02 | Concluído (Android) | `QrCashDatabase`, DAOs, `LocalCacheCoordinator`, `OutboxSyncCoordinator`, `AppContainer`, `QrCashApiService` e `SessionTokenStore` |
| Fase 02 — Backend Laravel base, DDL MySQL, Nginx, backup e CI | 02 | Concluído (artefatos no repo) | `composer.json`, `EconomyPrecisionService`, middlewares, 5 controllers `/api/v1`, DDL `000001`/`000002`, Nginx e script de backup; falta deploy em VPS |
| Fase 03 — Usuários, Auth e Edição de Perfil (Android + API) | 03 | Implementado (app + API base) | Edição de perfil persistida em DataStore, modal Login/Cadastro sem mock falso, botão Sincronizar, status de sessão em `SecurityScreen` e controllers `Auth`/`Profile`/`Account` |
| Fase 04 — Camera2 + Validação Estrutural NFC-e/CF-e + Anti-Duplicidade | 04 | Implementado (estrutural) / Aguardando ML Kit & SEFAZ ao vivo | `CameraScannerPreview` (`Camera2`), permissão runtime `CAMERA`, `NfeQrParser` (Módulo-11, CNPJ, UF, URL/SAT), `ReceiptDao.countByAccessKeyHash`, `FiscalAccessKeyValidator`, `SefazAdapterResolver` e `ReceiptController` |
| Fase 05 — Economia `QR-COIN` (Liquidação Atômica e Ledger Versionado) | 05 | Implementado (Backend + Contratos) | `ReceiptSettlementService` com `DB::transaction`, `lockForUpdate()`, `EconomyPrecisionService` e lançamento duplo `QR_COIN`/`QR_XP` no `ledger_transactions` |
| Fase 06 — Conversão `QR-COIN -> U$-D` no Backend (`ExchangeController`) | 06 | Implementado (app + API) | `ExchangeController@simulate` e `convert` com `lockForUpdate()`, `X-Idempotency-Key` e `EconomyPrecisionService`; app já conectado via `sync_outbox` |
| Fase 07 — Carteira Digital Sincronizável e Trava de Resgate | 07 | Implementado (app + API) | Botão `Sincronizar` em `WalletScreen`, `OutboxSyncCoordinator.fetchRemoteWalletSnapshot()`, `applyRemoteWalletSnapshot()` e `RedemptionController` (`redemptions_enabled = 0` + meta `500 U$-D`) |
| Fase 08 — QR Friends Antifraude e Qualificação | 08 | Implementado (app + API) | Formulário de vínculo de código em `FriendsScreen` com bloqueio de autoindicação, fila `REFERRAL_LINK`, `FriendsController` (`index`, `link` + `fraud_signals`) e qualificação automática na 1ª NFC-e válida via `ReceiptSettlementService` |
| Fase 09 — Missões, Níveis (01–10) e Conquistas via Eventos | 09 | Implementado (app + API) | Fila `MISSION_CLAIM` em `sync_outbox`, `GamificationController` (`missions`, `claimMission`, `levels`, `achievements`) com XP derivado apenas do banco e migração SQL `000003` |
| Fase 10 — Monetização Google AdMob Modular + SSV (`QR-XP` Exclusivo) | 10 | Implementado (arquitetura + API) / Aguardando SDK Maven | `AdMobCoordinator` (6 formatos, consentimento UMP persistido em DataStore, cooldown, cota diária, IDs oficiais de teste e trava contra `U$-D`), `AdMobSsvController` (`config`, `verifyRewarded`), fila `AD_REWARD_SSV` e DDL `000004` |
| Fase 11 — Central de Recompensas e `QR Store` via API | 11 | Implementado (app + API) | `RewardsController`, `StoreController` (`index`, `unlock` atômico/idempotente com `QR-XP`), `OutboxSyncCoordinator.fetchRemoteCatalogSnapshot()`, fila `STORE_UNLOCK` e botões de sincronização em `RewardsScreen` / `StoreScreen` |
| Pendência Documental (Regulamento, Termos e Privacidade) | Futuro | Pendente | Registrado em `14 - PENDENCIAS.md` para etapa posterior mediante autorização |
| Integrações ao vivo (ML Kit Barcode, AdMob/UMP SDK Maven, SEFAZ worker, Painel Web, PIX, Play Integrity) | 04–14 | Não iniciado / Aguardando rede & VPS | Aguardando acesso Maven para ML Kit/WorkManager/AdMob SDK e provisionamento de servidor/credenciais em produção (Fases 12–14) |
