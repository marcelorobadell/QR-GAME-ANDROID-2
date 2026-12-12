# 08 — Contratos Externos, Indicações e Legado Backend

> **Diretriz Local-First (`0.9.0-local-first`):** O aplicativo Android não utiliza mais API REST Laravel (`Retrofit`/`OkHttp`/`QrCashApiService` removidos do módulo `app/`) nem requer VPS para operar. As únicas comunicações externas previstas na arquitetura são exceções pontuais governadas por contratos explícitos.

## 1. Exceções Externas Permitidas e Contratos Implementados em `app/`
1. **Consultas Fiscais Externas (`domain/fiscal/ExternalFiscalContract.kt`):**
   - Implementação atual: `LocalOnlyFiscalLookupGateway`, que retorna `ExternalFiscalLookupStatus.NotConfiguredLocalOnly`.
   - O aplicativo não simula respostas da SEFAZ nem promete consulta fiscal online enquanto um provedor/adaptador oficial não for habilitado.
2. **Sistema de Indicações (`domain/referrals/ReferralContracts.kt`):**
   - Implementação atual: `PendingApprovalReferralGateway`, mantendo todo o controle de IDs (`^\d{4,8}$`) e prevenção de autoindicação no dispositivo até aprovação formal da infraestrutura externa abaixo.
3. **Google AdMob (`domain/ads/AdMobCoordinator.kt`):**
   - Opera em `TEST_DEVELOPMENT` com IDs oficiais de teste do Google AdMob via `StagingAdMobSdkBridge` até integração dos SDKs Maven.

## 2. Proposta Arquitetural Pendente de Aprovação — Registro Externo de Indicações (`QR Friends`)
Para suportar validação e unicidade global de IDs numéricas (`4` a `8` dígitos) **sem manter um backend pesado completo**, propõe-se a seguinte arquitetura aguardando aprovação do proprietário (sem ativação nesta entrega):

- **Leitura Pública via GitHub JSON (`PublicReferralRegistryDocument`):**
  - Repositório/endpoint JSON público **somente leitura** contendo exclusivamente `version`, `users[]` (`id`, `public_alias` opcional) e `referrals[]` (`event_id`, `referrer_id`, `referred_id`, `status`).
  - **Proibido publicar no JSON público:** senhas, hashes de senha, e-mails, dados fiscais, saldos, nível, progresso ou chaves privadas.
- **Escrita Segura via Intermediário Mínimo (Serverless / Edge Function / Action Broker):**
  - **Por que NÃO gravar diretamente do app para o GitHub:** incorporar `Personal Access Token (PAT)` ou chave de repositório no APK exporia imediatamente o repositório inteiro a extração por engenharia reversa e manipulação maliciosa.
  - **Fluxo proposto:** o app envia o evento assinado/idempotente (`registerPlayerId` ou `submitReferralEvent`) para um endpoint intermediário mínimo com rate limiting, prova de propriedade (`ownershipProofFingerprint`) e validação de formato; apenas esse intermediário detém o token restrito (scope mínimo) para efetuar o commit/PR atômico no JSON do GitHub, evitando também *race conditions* de escrita concorrente.

## 3. Legado Backend Desacoplado (`backend/`)
Os arquivos em `backend/` (controllers Laravel, rotas `/api/v1`, middlewares e templates Nginx) continuam preservados em disco por regra de preservação de artefatos, porém estão **desacoplados e inativos** frente ao aplicativo Android Local-First.
