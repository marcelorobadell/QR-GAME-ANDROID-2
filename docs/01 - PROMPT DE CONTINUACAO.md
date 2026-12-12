# 01 — Prompt de Continuação (Handover Técnico)

Este documento permite retomar o desenvolvimento exatamente do ponto atual sem perda de contexto.

## Estado Atual (`0.9.3-qr-friends`)
- **Integração Definitiva QR Friends (`qr-game-api` v1.2.0):** Concluída sobre `https://qr-game-api.dietasmilenares.workers.dev` com `QrFriendsCrypto` (ECDSA P-256 no `AndroidKeyStore`, SEC1 87 chars, IEEE P1363 64 bytes, assinatura canônica `QRGAME-V1`), `QrFriendsApiGateway` (`HttpsUrlConnectionTransport`), `ConnectivityObserver`, rotação resiliente de chaves (`/v1/auth/rotate-key` + recuperação via `/v1/auth/verify`), pré-validação (`/v1/users/check`, `/v1/referrals/validate`), healthcheck estrito na raiz do JSON (`/v1/health`) e sincronização paginada/idempotente (`/v1/referrals/sync`) creditando **`+5 U$-D` para indicador (`referrer`) e indicado (`referee`)** em `referral.created`.
- **Arquitetura Local-First & Banco Room v4 Preservados:** Tudo o mais permanece 100% Local-First com `EconomyRulesConfig`, `LocalCryptoVault`, `LocalAuthStore` / `UserPreferencesStore`, `QrCashDatabase` v4 (`12` tabelas `local_*` + `MIGRATION_1_2` + `MIGRATION_2_3` + `MIGRATION_3_4` não destrutivas) e `LocalEcosystemRepository` atômico (`@Transaction` + `Mutex` de sincronização + auditoria de legados e complemento idempotente de `referee`).
- **Segurança & Higiene:** Zero segredos/PATs/`SELFTEST_KEY`/`APP_KEY` no APK; backup portátil AES-256-GCM exclui chaves privadas ECDSA do dispositivo (tratamento honesto `KEY_LOST` em restaurações em outro aparelho e preservação de `remoteKeyAlias` para restauração no mesmo aparelho).
- **Verificação:** `compile_applet`, **61/61 testes** (`10` suítes JVM + Robolectric SDK 24–36, incluindo `QrFriendsIntegrationTest` e `StartupMigrationAndCrashAuditTest`) e build Debug APK aprovados sem desativar testes.

## Próximas Etapas Autorizáveis (ver `docs/14`)
1. Executar homologação manual em **dois dispositivos Android físicos** conectados à internet validando o fluxo QR Friends fim a fim contra `https://qr-game-api.dietasmilenares.workers.dev` (e em instalação limpa + atualização sobre versão anterior, biometria, `Camera2`, SAF).
2. Definir itens pendentes fora do escopo QR Friends: novo percentual de cashback, regra final do Rewarded AdMob, especificação segura do módulo aos `500 U$-D` e autorização futura de documentos jurídicos.
3. Quando houver ativação de produção: vincular `play-services-ads` + `user-messaging-platform` em `AdMobSdkBridge` e ML Kit Barcode Scanning em `ScanScreen`.

## Instruções para Próxima Sessão
1. Consultar `docs/08 - DOCUMENTACAO API.md`, `docs/13 - REGISTRO DE IMPLEMENTACOES.md`, `docs/14 - PENDENCIAS.md` e `docs/15 - DECISOES TECNICAS.md` antes de codificar.
2. Nunca enviar registros fictícios para a API de produção durante testes automatizados; nunca incorporar tokens GitHub/PATs/`SELFTEST_KEY`/`APP_KEY` no APK; nunca reintroduzir PIX/saques.
3. Nunca usar `fallbackToDestructiveMigration()` no Room nem desativar testes no CI ou alterar `applicationId` / `signingConfigs`.
