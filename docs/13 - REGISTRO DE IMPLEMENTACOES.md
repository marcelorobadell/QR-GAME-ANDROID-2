# 13 — Registro de Implementações

## Rigor de Classificação
Status válidos: `Concluído` | `Implementado e não testado` | `Parcialmente implementado` | `Em desenvolvimento` | `Pendente` | `Bloqueado` | `Não iniciado`.

| Item | Fase / Bloco | Status | Observação |
|---|---|---|---|
| Design System `QrCashTheme`, fontes locais, moedas Canvas/3D e `22` telas originais | 01 / Blocos 01–03 | Implementado e não testado em UI | Tema dinâmico `str-1` Obsidian Gold adicionado ao `Theme.kt`; textos Anotação 007 e preços `U$-D` v1.0 preservados |
| Centralização de Regras (`EconomyRulesConfig.kt`) | Reestruturação Local-First | Concluído | Parâmetros `v1.0`, `QR Store`, missões, níveis, conquistas e limites AdMob consolidados e cobertos por testes JVM |
| Remoção de acoplamentos `Retrofit`/`OkHttp`/`Outbox`/`DemoRepo` em `app/` | Reestruturação Local-First | Concluído | App independente de VPS/Laravel/MySQL; `backend/` mantido em disco como legado desacoplado |
| Banco Local Room v2 (`11` tabelas `local_*` + `MIGRATION_1_2`) | Reestruturação Local-First | Implementado e não testado em emulador | Migração explícita não destrutiva e índices únicos configurados; versão validada em `LocalFirstArchitectureTest` |
| Repositório Atômico Local-First (`LocalEcosystemRepository`) | Reestruturação Local-First | Implementado e não testado em emulador | Todas as mutações financeiras virtuais em `withTransaction`, recalculando digest HMAC-SHA256 |
| Cofre Criptográfico (`LocalCryptoVault`, `PBKDF2`, Keystore AES/HMAC) | Reestruturação Local-First | Concluído (JVM) / Aguardando dispositivo | Hashing `PBKDF2WithHmacSHA256`, HMAC-SHA256 anti-adulteração, AES-GCM e envelopamento de backup validados em JVM |
| Auth Local, Força Bruta, Auto-Lock e Biometria (`LocalAuthStore`, `BiometricUnlockHelper`, `AuthGateScreen`) | Reestruturação Local-First | Implementado e não testado em UI | Auth Gate estrito (`AppRouteGatePolicy`) em `MainActivity.kt` protegendo todas as rotas autenticadas |
| Backup Criptografado Portátil SAF (`LocalBackupSnapshot` + `CreateDocument`/`OpenDocument`) | Reestruturação Local-First | Parcialmente testado | Roundtrip AES-256-GCM/SHA-256 testado em JVM; fluxos SAF UI aguardam verificação em emulador |
| Indicações (`ReferralContracts` — ID `4–8` dígitos com zeros à esquerda) | Reestruturação Local-First | Concluído (Local & Contrato) | Regex `^\d{4,8}$`, bloqueio de autoindicação e contrato `PendingApprovalReferralGateway`; infra externa aguarda aprovação |
| `ScanScreen` (`Camera2` + `NfeQrParser` + Contrato Fiscal Externo) | Local-First | Parcialmente testado | Parser Módulo-11/CNPJ/UF e gateway honesto `LocalOnlyFiscalLookupGateway` testados em JVM; ML Kit & SEFAZ pendentes |
| `AdMobCoordinator` Modular (UMP, Cooldown, Cota Diária Room, `QR-XP` Exclusivo) | Local-First | Concluído (JVM) / Aguardando SDK Maven | Reidratação via Room e deduplicação de `adNetworkTxId`; usa `StagingAdMobSdkBridge` e Test Ads |
| Testes JVM Pura (`30` testes em `6` suítes) | Verificação | Concluído | `compile_applet` + `testDebugUnitTest` (exceto Robolectric SDK 36 bloqueado offline) aprovados |
| Documentação Integral (`README.md` + `docs/00`–`16`) | Documentação | Concluído | Atualizada integralmente para `0.9.0-local-first` e proposta de indicações |
| Itens Pendentes (`docs/14`) — Cashback %, Rewarded, Módulo `500 U$-D`, Infra Indicações & Docs Jurídicos | Futuro | Pendente | Aguardando definições/aprovações explícitas do produto antes da implementação |
