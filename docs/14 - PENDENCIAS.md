# 14 — Pendências Conhecidas (Pós-Reestruturação Local-First)

## 1. Aprovação Arquitetural Solicitada — Sistema Externo de Indicações (`QR Friends`)
- **Situação Atual:** O sistema de IDs numéricas (`4` a `8` dígitos preservando zeros à esquerda) e o bloqueio de autoindicação já funcionam localmente no Room por meio do contrato `PendingApprovalReferralGateway`.
- **Proposta Aguardando Aprovação (sem execução automática):**
  - Repositório/endpoint **JSON público somente leitura no GitHub** contendo apenas IDs públicas (`version`, `users[]`, `referrals[]`), estritamente sem senhas, hashes, e-mails, saldos ou dados fiscais.
  - **Intermediário mínimo de escrita (serverless/action broker)** para validar provas de propriedade, aplicar rate limiting e atualizar o JSON evitando tokens/PATs embutidos no APK e evitando *race conditions* de commits simultâneos.

## 2. Dependências Externas Opcionais / Maven Online
- **Google AdMob & UMP SDK:** Vincular `com.google.android.gms:play-services-ads` e `com.google.android.ump:user-messaging-platform` em `AdMobSdkBridge` quando houver acesso ao repositório Maven e definir IDs de produção (mantidos **Test Ads** nesta fase).
- **ML Kit Barcode Scanning:** Plugável no `CameraScannerPreview` (`ScanScreen`) em build com acesso Maven para decodificação automática de QR Code por frame da câmera/galeria.
- **Consultas Fiscais Externas (SEFAZ):** Integrar provedor/adaptador oficial por UF no contrato `ExternalFiscalLookupGateway` caso o produto decida ativar validação fiscal remota além da verificação estrutural local.

## 3. Decisões de Produto Pendentes
- **Novo Percentual de Cashback (`EconomyRulesConfig`):** Permanece o valor provisório de referência de `2%` (`200 bps`) até definição oficial. *(Conversão `100.000 QR-COIN = 1 U$-D` e indicação `5 U$-D` mantidas).*
- **Nova Regra do Rewarded AdMob:** Cooldown (`60s`) e limite diário (`8/dia`) definitivos permanecem pendentes; prêmio segue travado em `+80 QR-XP` até resolução segura sobre a hipótese pendente de `1/2/3 U$-D` com chance `80% / 10% / 10%` frente às políticas AdMob/Play e anti-aleatoriedade.
- **Módulo Desbloqueado aos `500 U$-D`:** Meta `500 U$-D` confirmada de forma neutra; aguardando nome autoral sem marca de terceiros (*"Monopoly"*), regras sem azar/apostas e definição se o saldo é apenas pré-requisito ou consumido.

## 4. Pendências de Validação e Documentação Jurídica
- **Verificação Visual em Dispositivo / Streaming Emulator:** Testar visualmente Auth Gate, cadastro/login, biometria, exportação/restauração SAF de backup, `Camera2`, `QR Store` (equipar Obsidian Gold), gráficos reais em `StatsScreen` e TalkBack.
- **Robolectric SDK 36:** `ExampleRobolectricTest` requer acesso Maven/rede para baixar o jar `android-all` da SDK 36 (bloqueado no container offline).
- **Pendência Documental — QR GAME (Não autorizada nesta etapa):** Textos finais homologados de **Regulamento**, **Termos de Uso** e **Política de Privacidade** com dados oficiais do controlador (Razão Social, CNPJ, e-mail).
