# 01 — Prompt de Continuação (Handover Técnico)

Este documento permite retomar o desenvolvimento exatamente do ponto atual sem perda de contexto.

## Estado Atual — backup integral homologado (13/12/2026)
- **Integração Definitiva QR Friends (`qr-game-api` v1.2.0):** Concluída sobre `https://qr-game-api.dietasmilenares.workers.dev` com `QrFriendsCrypto` (ECDSA P-256 com chave portátil cifrada por AES do `AndroidKeyStore` e suporte legado, SEC1 87 chars, IEEE P1363 64 bytes, assinatura canônica `QRGAME-V1`), `QrFriendsApiGateway` (`HttpsUrlConnectionTransport`), `ConnectivityObserver`, rotação resiliente de chaves (`/v1/auth/rotate-key` + recuperação via `/v1/auth/verify`), pré-validação (`/v1/users/check`, `/v1/referrals/validate`), healthcheck estrito na raiz do JSON (`/v1/health`) e sincronização paginada/idempotente (`/v1/referrals/sync`) creditando **`+5 U$-D` para indicador (`referrer`) e indicado (`referee`)** em `referral.created`.
- **Arquitetura Local-First & Banco Room v4 Preservados:** Tudo o mais permanece 100% Local-First com `EconomyRulesConfig`, `LocalCryptoVault`, `LocalAuthStore` / `UserPreferencesStore`, `QrCashDatabase` v4 (`12` tabelas `local_*` + `MIGRATION_1_2` + `MIGRATION_2_3` + `MIGRATION_3_4` não destrutivas) e `LocalEcosystemRepository` atômico (`@Transaction` + `Mutex` de sincronização + auditoria de legados e complemento idempotente de `referee`).
- **Segurança & Higiene:** sem segredos estáticos no APK. Backup esquema 2 inclui chave ECDSA recuperável e eventos de indicação em envelope AES-256-GCM/PBKDF2; mínimo 12 caracteres para chave portátil. Chaves antigas não exportáveis exigem rotação enquanto disponíveis. Backups sem chave não recuperam identidade perdida. Arquivo e senha juntos permitem copiar a identidade; rotação invalida a chave antiga.
- **Verificação:** CI debug e testes aprovados em develop e main para o commit `982068b9a685df05fbd6b7ee7eb2ce05a22d558f`. Homologação física do roteiro QR Friends: 9/9 aprovados segundo relato do proprietário (ver [registro](18%20-%20HOMOLOGACAO%20FISICA%202026-12-13.md)).

## Próximas Etapas Autorizáveis (ver docs/14)
1. Revisar segurança do backup, consistência de restauração, assinatura release, privacidade, conformidade Google Play e AdMob/UMP; não confundir o roteiro QR Friends aprovado com homologação universal.
2. Revalidar a interface da Anotação 001 (Rotacionar Chave em Configurações → Segurança, implementada em 14/12/2026); resolver pendências de produto/SDKs mediante autorização.
3. Gerar AAB release assinado somente após revisão das configurações e autorização; não publicar automaticamente.

## Instruções para Próxima Sessão
1. Consultar `docs/08 - DOCUMENTACAO API.md`, `docs/13 - REGISTRO DE IMPLEMENTACOES.md`, `docs/14 - PENDENCIAS.md` e `docs/15 - DECISOES TECNICAS.md` antes de codificar.
2. Nunca enviar registros fictícios para a API de produção durante testes automatizados; nunca incorporar tokens GitHub/PATs/`SELFTEST_KEY`/`APP_KEY` no APK; nunca reintroduzir PIX/saques.
3. Nunca usar `fallbackToDestructiveMigration()` no Room nem desativar testes no CI ou alterar `applicationId` / `signingConfigs`.
