# 14 — Pendências Conhecidas (`0.9.2-qr-friends`)

## 1. QR Friends (`qr-game-api` v1.2.0) — Itens Resolvidos & Homologação Física Pendente
- **Implementado no Código (`0.9.2-qr-friends`):**
  - Integração definitiva com `https://qr-game-api.dietasmilenares.workers.dev` via `QrFriendsApiGateway` + `QrFriendsCrypto` (ECDSA P-256 SEC1 87 chars + IEEE P1363 64 bytes + assinatura canônica `QRGAME-V1`).
  - Substituição integral de `PendingApprovalReferralGateway`, remoção das mensagens obsoletas ("aguarda aprovação") e atualização da UI (`AuthGateScreen`, `FriendsScreen`, `ActivitiesScreen`).
  - Migração Room `v2 -> v3` não destrutiva (`MIGRATION_2_3`), idempotência persistente por `(accountId, event_id)` em `local_referral_events`, fila/estado `PENDING` com recuperação via `ConnectivityObserver` e suporte a rotação de chave (`/v1/auth/rotate-key`).
  - Caminho único autoritativo de crédito (`+5 U$-D`) via `referral.created` com `role = "referrer"` (eliminada a antiga qualificação dupla por escaneamento NFC-e em `LocalEcosystemRepository`).
- **Limitação / Homologação Física Entre Dois Aparelhos (Pendente):**
  - Este ambiente de build não possui emulador nem `adb`, e testes automatizados não enviam registros falsos para produção. Restam validar manualmente em **dois dispositivos Android físicos** conectados à internet os fluxos reais com `qr-game-api`: consulta `/v1/users/check`, cadastro de A e B com `referred_by`, sincronização de A (`+5 U$-D`), re-sync sem duplicação, cadastro offline + reconexão e rotação de chave ECDSA.

## 2. Dependências Externas Opcionais / Maven Online
- **Google AdMob & UMP SDK:** Vincular `com.google.android.gms:play-services-ads` e `com.google.android.ump:user-messaging-platform` em `AdMobSdkBridge` quando definir IDs de produção (mantidos **Test Ads** nesta fase).
- **ML Kit Barcode Scanning:** Plugável no `CameraScannerPreview` (`ScanScreen`) para decodificação automática de QR Code por frame da câmera/galeria.
- **Consultas Fiscais Externas (SEFAZ):** Integrar provedor/adaptador oficial por UF no contrato `ExternalFiscalLookupGateway` caso o produto decida ativar validação fiscal remota além da verificação estrutural local.

## 3. Decisões de Produto & Divergências Econômicas Pendentes
- **Divergência Econômica QR Friends (Seção 15 — Decisão do Proprietário Pendente):**
  1. *Momento do crédito vs. regra fiscal legada:* O código Android anterior condicionava a qualificação da indicação à **1ª NFC-e válida**, enquanto a API `qr-game-api` v1.2.0 registra a indicação atomicamente no cadastro (`POST /v1/users/register`) e não possui endpoint de qualificação por NFC-e. Para evitar dois mecanismos concorrentes sem presumir validação fiscal no cadastro, o gatilho legado por NFC-e foi removido e o crédito ocorre no evento `referral.created`. A eventual alteração definitiva do momento do crédito (ex.: futura API de qualificação fiscal) depende de decisão do proprietário.
  2. *Valor individual de indicador e indicado:* O fluxo aprovado prevê recompensa para indicador (`referrer`) e indicado (`referee`), porém `EconomyRulesConfig.REFERRAL_REWARD_USD_MICROS = 5_000_000L` (`5 U$-D`) não especifica um valor separado para o indicado. Para não alterar regras econômicas silenciosamente, apenas o indicador recebe `+5 U$-D` no momento, aguardando confirmação do valor individual para indicador e indicado.
- **Novo Percentual de Cashback (`EconomyRulesConfig`):** Permanece o valor provisório de referência de `2%` (`200 bps`) até definição oficial. *(Conversão `100.000 QR-COIN = 1 U$-D` e indicação `5 U$-D` mantidas).*
- **Nova Regra do Rewarded AdMob:** Cooldown (`60s`) e limite diário (`8/dia`) definitivos permanecem pendentes; prêmio segue travado em `+80 QR-XP` até resolução segura sobre a hipótese pendente de `1/2/3 U$-D` com chance `80% / 10% / 10%` frente às políticas AdMob/Play e anti-aleatoriedade.
- **Módulo Desbloqueado aos `500 U$-D`:** Meta `500 U$-D` confirmada de forma neutra; aguardando nome autoral sem marca de terceiros (*"Monopoly"*), regras sem azar/apostas e definição se o saldo é apenas pré-requisito ou consumido.

## 4. Pendências de Validação e Documentação Jurídica
- **Homologação Física / Emulador Android 7.0–13+:** Validar manualmente instalação limpa, atualização sobre versão anterior (`v2 -> v3`), biometria nativa, SAF (`CreateDocument`/`OpenDocument`), `Camera2`, `QR Store`, TalkBack e fluxo QR Friends entre 2 aparelhos. Em caso de falha física, capturar:
  `adb logcat -c && adb logcat -v time AndroidRuntime:E SQLiteLog:E ActivityManager:W QrCash*:V *:S`
- **Pendência Documental — QR GAME (Não autorizada nesta etapa):** Textos finais homologados de **Regulamento**, **Termos de Uso** e **Política de Privacidade** com dados oficiais do controlador (Razão Social, CNPJ, e-mail), incluindo menção ao envio apenas de ID numérica, chave pública ECDSA e `referred_by` opcional ao serviço QR Friends.
