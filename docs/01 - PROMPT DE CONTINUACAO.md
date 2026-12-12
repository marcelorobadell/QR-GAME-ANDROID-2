# 01 — Prompt de Continuação (Handover Técnico)

Este documento permite retomar o desenvolvimento exatamente do ponto atual sem perda de contexto.

## Estado Atual (`0.9.0-local-first`)
- **Arquitetura Local-First Implantada:** Todo o módulo `app/` opera localmente sobre `EconomyRulesConfig`, `LocalCryptoVault`, `LocalAuthStore`, `QrCashDatabase` (Room v2 com `11` tabelas + `MIGRATION_1_2` não destrutiva) e `LocalEcosystemRepository` (`@Transaction` atômico).
- **Dependências Remotas Removidas do App:** Eliminados `Retrofit`, `OkHttp`, `QrCashApiService`, `NetworkClientFactory`, `OutboxSyncCoordinator`, `SessionTokenStore` e `DemoEcosystemRepository`. O diretório `backend/` foi mantido em disco como **legado desacoplado**, sem vínculo com o aplicativo.
- **Alinhamento & Decisões Confirmadas Preservadas:** Economia 100% interna sem PIX/saques/dinheiro real; **Anotação 007** preservada na Tela 2 do Onboarding; preços v1.0 da `QR Store` em `U$-D` (`1,50` a `5,00 U$-D`) com persistência de inventário e aplicação real de tema (`str-1` Obsidian Gold) e moldura (`str-2`); marco `500 U$-D`, conversão `100.000 : 1`, indicação `5 U$-D` e **Test Ads** do AdMob travado em `QR-XP`.
- **Segurança & Identidade Local:** `AuthGateScreen` protege todas as rotas autenticadas (`AppRouteGatePolicy`), com cadastro local, login `PBKDF2WithHmacSHA256`, bloqueio contra força bruta (`5` tentativas / `60s`), bloqueio automático por inatividade (`0/1/5/15` min), biometria nativa opcional, ID de indicação exclusivo de `4` a `8` dígitos numéricos preservando zeros à esquerda, e exportação/restauração de backup criptografado `AES-256-GCM` via SAF.

## Próximas Etapas Autorizáveis (ver `docs/14`)
1. Aprovar ou ajustar a arquitetura externa proposta para `QR Friends` (leitor JSON público somente leitura no GitHub + intermediário mínimo de escrita sem PAT/segredos no APK).
2. Definir itens pendentes de produto: novo percentual de cashback, regra final do Rewarded AdMob, especificação segura do módulo aos `500 U$-D` e autorização futura de documentos jurídicos.
3. Quando houver acesso ao repositório Maven: vincular `play-services-ads` + `user-messaging-platform` em `AdMobSdkBridge` e ML Kit Barcode Scanning em `ScanScreen`.

## Instruções para Próxima Sessão
1. Consultar `docs/13 - REGISTRO DE IMPLEMENTACOES.md`, `docs/14 - PENDENCIAS.md` e `docs/15 - DECISOES TECNICAS.md` antes de codificar.
2. Nunca reintroduzir dependência obrigatória de VPS/Laravel/MySQL, nem incorporar tokens GitHub/PATs no APK, nem criar transações financeiras reais/PIX/saques.
3. Nunca usar `fallbackToDestructiveMigration()` no Room nem quebrar o Auth Gate ou a validação numérica de 4–8 dígitos das IDs de indicação.
