# 13 — Registro de Implementações

## Rigor de Classificação
Status válidos: `Concluído` | `Implementado e não testado` | `Parcialmente implementado` | `Em desenvolvimento` | `Pendente` | `Bloqueado` | `Não iniciado`.

| Item | Fase / Bloco | Status | Observação |
|---|---|---|---|
| Design System `QrCashTheme`, fontes locais, moedas Canvas/3D e `22` telas originais | 01 / Blocos 01–03 | Implementado e não testado em UI | Tema dinâmico `str-1` Obsidian Gold adicionado ao `Theme.kt`; textos Anotação 007 e preços `U$-D` v1.0 preservados |
| Centralização de Regras (`EconomyRulesConfig.kt`) | Reestruturação Local-First | Concluído | Parâmetros `v1.0`, `QR Store`, missões, níveis, conquistas e limites AdMob consolidados e cobertos por testes JVM |
| Remoção de acoplamentos `Retrofit`/`OkHttp`/`Outbox`/`DemoRepo` em `app/` | Reestruturação Local-First | Concluído | App independente de VPS/Laravel/MySQL; `backend/` mantido em disco como legado desacoplado |
| Banco Local Room v4 (`12` tabelas `local_*` + `MIGRATION_1_2`, `MIGRATION_2_3` & `MIGRATION_3_4`) | Reestruturação Local-First / QR Friends | Concluído (Robolectric) / Aguardando dispositivo | Migrações explícitas `v1 -> v2 -> v3 -> v4` não destrutivas validadas em SQLite real (`StartupMigrationAndCrashAuditTest` e `QrFriendsIntegrationTest`), adicionando `pendingRotation*` em `local_accounts` e suporte a `@Update` em `local_referral_events` sem `fallbackToDestructiveMigration` |
| Repositório Atômico Local-First (`LocalEcosystemRepository`) | Reestruturação Local-First / QR Friends | Concluído (Robolectric) / Aguardando dispositivo | Mutações em `withTransaction`, digest HMAC-SHA256, cadastro remoto, retry de pendência, paginação `/v1/referrals/sync`, rotação resiliente com dupla chave + `/v1/auth/verify`, validação estrita de integridade/titularidade, proteção a legados, complemento de `referee` (`0 -> 5 U$-D`) e recompensa de `+5 U$-D` para `referrer` e `referee` |
| Cofre Criptográfico e identidade portátil | QR Friends | Concluído no cenário homologado | AES-GCM com chave de envelopamento Keystore, ECDSA P-256 portátil e suporte legado; revisão de segurança pré-release pendente |
| Auth Local, Força Bruta, Auto-Lock e Biometria (`LocalAuthStore`, `BiometricUnlockHelper`, `AuthGateScreen`) | Reestruturação Local-First / QR Friends | Concluído (Robolectric/JVM) / Aguardando dispositivo | DataStore resistente a corrupção, exclusão de Auto Backup, consultas online `Verificar ID` / `Validar` indicador no `AuthGateScreen` e fallback offline honesto |
| Navegação Inicial, `Camera2`, `NfeQrParser` e Ciclo de Vida UI | Auditoria Crash | Concluído (Robolectric/JVM) / Aguardando dispositivo | Gate `isStartupHydrated` na Splash, `navigateBackSafely()`, sincronização de `HandlerThread` no `Camera2` e proteção contra overflow em `NfeQrParser` |
| Backup Criptografado Portátil SAF | QR Friends | Concluído no cenário homologado | Esquema 2 inclui chave e eventos; restauração e sincronização aprovadas, saldo 5 U$-D preservado sem duplicação |
| Integração Definitiva QR Friends (`QrFriendsApiGateway`, `ConnectivityObserver`, `FriendsScreen`) | Integração QR Friends | Concluído (JVM & Robolectric) / Aguardando dispositivo | Cliente `HttpsURLConnection` para `qr-game-api` v1.2.0 (`health`, `users/check`, `referrals/validate`, `users/register`, `referrals/sync`, `auth/verify`, `auth/rotate-key` + fallback JSON GitHub v2), validação na raiz do `/v1/health`, paginação fail-safe, retry por clock skew e sincronização no boot/login/desbloqueio/`FriendsScreen`/rede |
| `ScanScreen` (`Camera2` + `NfeQrParser` + Contrato Fiscal Externo) | Local-First | Parcialmente testado | Parser Módulo-11/CNPJ/UF e gateway honesto `LocalOnlyFiscalLookupGateway` testados em JVM; ML Kit & SEFAZ pendentes |
| `AdMobCoordinator` Modular (UMP, Cooldown, Cota Diária Room, `QR-XP` Exclusivo) | Local-First | Concluído (JVM) / Aguardando SDK Maven | Reidratação via Room e deduplicação de `adNetworkTxId`; usa `StagingAdMobSdkBridge` e Test Ads |
| CI GitHub Actions, Maven/Robolectric e Eliminação de `APP_KEY` | Bloco Maven/Robolectric/CI | Concluído | Removido `APP_KEY` residual do Laravel; workflow CI atualizado para JDK 21, Android SDK 36, cache Robolectric (`~/.m2`), `chmod +x gradlew`, timeouts HTTP e suíte completa sem filtros |
| Testes Automatizados (`61` testes em `10` suítes JVM + Robolectric) | Verificação | Concluído | `compile_applet`, `./gradlew :app:testDebugUnitTest --rerun-tasks` (`61/61`) e `:app:assembleDebug` aprovados, incluindo `QrFriendsIntegrationTest` (24 testes de integração e regressão em SDK 24) e `StartupMigrationAndCrashAuditTest` (`v1 -> v2 -> v3 -> v4`) |
| Documentação Integral (`README.md` + `docs/`) | Documentação | Concluído | Atualizada para `0.9.3-qr-friends` com regras econômicas definitivas (`5 U$-D` para indicador e indicado), Room v4, rotação resiliente, legados, paginação `since`-only, healthcheck, integridade e remoção da pendência em `docs/14` |
| Itens Pendentes (`docs/14`) — Cashback %, Rewarded, Módulo `500 U$-D`, SDKs Maven & Docs Jurídicos | Futuro | Pendente | Aguardando definições/aprovações explícitas do produto antes da implementação |

## Registro de 13/12/2026

- Implementação `982068b9a685df05fbd6b7ee7eb2ce05a22d558f`: provedor portátil, snapshot v2, proteção de conflitos e teste adicional de recuperação. [CI develop](https://github.com/dietasmilenares/QR-GAME-ANDROID-2/actions/runs/49122347198) e [CI main](https://github.com/dietasmilenares/QR-GAME-ANDROID-2/actions/runs/49158676776) aprovados.
- Consolidação fast-forward em main, preservando develop e histórico. Sem publicação ou mudança de Worker.
- Anotação 001: mover Rotacionar Chave para Configurações → Segurança — pendente na data deste registro, posteriormente concluída em 14/12/2026. Anotação 002: backup integral — implementada e aprovada no teste 09.
- Detalhes e limites: [homologação](18%20-%20HOMOLOGACAO%20FISICA%202026-12-13.md).

## 14/12/2026 — Anotação 001

Transferência da ação Rotacionar Chave de QR Friends para Configurações → Segurança. Mantidos ViewModel, repositório, protocolo remoto, mensagens de resultado e ressincronização. Incluídos confirmação/cancelamento, orientação de backup e proteção contra acionamento sem registro/chave ou durante sincronização. Testes Compose adicionados e aprovados no CI. Commit de código `afe637e5a173e282beb4fd5748a2da74f0ed9fdc`; [CI 49211875682](https://github.com/dietasmilenares/QR-GAME-ANDROID-2/actions/runs/49211875682) concluído com sucesso (APK debug, verificação de assinatura e testes unitários/Robolectric); aprovação física da nova localização relatada pelo proprietário em 14/12/2026. Anotação 001 encerrada.

## 14/12/2026 — Auditoria de segurança (primeira rodada)

Análise estática e conferência de CI registradas em [19 — Auditoria de Segurança](19%20-%20AUDITORIA%20DE%20SEGURANCA.md), achados SEC-001 a SEC-009 abertos. Esta etapa é documental; correções e testes de regressão específicos não iniciados.

## Candidato QA (14/12/2026)
Ledger, isolamento, HMAC, resposta auth, KDF/limites, backup Android e biometria em 085a849..c584e11; proteção fiscal, aviso e scanner debug em 203240d/50c931f/88bd9a3; exclusão local serializada e isolamento em 605b18b. CI https://github.com/dietasmilenares/QR-GAME-ANDROID-2/actions/runs/49334282873 aprovado. Não inferir homologação física integral. Exclusão remota inexistente; teste integral reprovado. [Estado atual e rastreabilidade](20%20-%20ESTADO%20ATUAL%20E%20RASTREABILIDADE.md).
