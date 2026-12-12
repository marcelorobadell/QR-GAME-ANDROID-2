# 14 — Pendências Conhecidas

## Pendências Funcionais, Técnicas e de Infraestrutura
1. **Provisionamento Vivo de VPS e Dependências Externas (Fase 02/03 — Pendente):** URL da API marcada como `Não aplicável nesta etapa` (mantendo placeholder `api.qrcashgame.invalid`). Resta executar `composer install` no servidor Laravel, provisionar VPS Linux + MySQL + domínio HTTPS real e adicionar `WorkManager` ao `build.gradle.kts` quando houver acesso ao repositório Maven/Gradle.
2. **Decodificação ML Kit e Worker SEFAZ ao Vivo (Fase 04 — Pendente):** A câmera ao vivo (`Camera2`), o parser brasileiro (`NfeQrParser` Módulo-11/CNPJ/UF), o controle anti-duplicidade SHA-256 e `ReceiptController`/`SefazAdapterResolver` já estão prontos; resta adicionar ML Kit Barcode Scanning (após acesso Maven) e ativar o worker assíncrono SEFAZ por UF no backend.
3. **Configuração AdMob de Produção, SDK Maven e Nova Regra de Rewarded (Fase 10 — Pendente):**
   - Mantidos **Test Ads** nesta etapa (`AdMob: Configurar posteriormente`). Falta vincular `play-services-ads` / UMP SDK via Maven e configurar chaves de produção (`ADMOB_SSV_SIGNATURE_ENFORCED=true`).
   - **Redefinição Pendente do Rewarded AdMob:** Cooldown (`60s` no código atual) e Limite Diário (`8/dia` no código atual) permanecem não definidos pelo produto. Quanto ao prêmio, permanece travado exclusivamente em `QR-XP` (`+80 QR-XP` / `ADR-005`) até resolução da proposta pendente de `1, 2 ou 3 U$-D` com chance `80% / 10% / 10%` (que exige análise frente ao equilíbrio econômico, à regra anti-aleatoriedade e às políticas Google Play / AdMob).
4. **Novo Percentual de Cashback (`RULE_VERSION` — Pendente):** Marcado pelo produto como *"Alterar — definir depois"*. Permanece o valor provisório de referência de `2%` (`200 bps`) até definição do novo percentual oficial. *(Conversão `100.000 QR-COIN = 1 U$-D` e indicação `5 U$-D` já confirmadas).*
5. **Benefício de `500 U$-D` & Novo Módulo Solicitado ("Banco Virtual Interno + Mini-Jogo de Tabuleiro" — Pendente):**
   - A meta de **`500 U$-D`** foi confirmada, porém o benefício oficial no item `01` ficou em aberto e o item `07` solicitou acesso (botão inicialmente invisível que aparece ao atingir `500 U$-D`) a um sistema bancário virtual interno + mini-jogo inspirado em tabuleiro.
   - **Requisitos pendentes antes de implementar:** (a) definir nome autoral sem uso da marca registrada *"Monopoly"* nem termos de banco/dinheiro real (ex.: *Cofre do Tabuleiro*); (b) definir regras completas sem mecânica de apostas ou jogos de azar; (c) confirmar se os `500 U$-D` apenas liberam o botão ou são consumidos no módulo; e (d) confirmar se `QR-XP` permanece visível na `WalletScreen`.
6. **Verificação em dispositivo físico / Streaming Emulator:** Validar visualmente o Tour Inicial atualizado (Bloco 03 + **Anotação 007** aplicada), animações 3D, `WalletScreen` exclusivamente interna, compras da `QR Store` em `U$-D` (preços v1.0 confirmados), sincronização de carteira, vínculo de código em `FriendsScreen`, TalkBack, escalas de fonte e densidade em telas compactas e tablets.
7. **Robolectric SDK 36 em ambiente offline:** `ExampleRobolectricTest` requer acesso à rede/Maven para baixar `android-all` da SDK 36 (bloqueado no container offline); executar em ambiente com cache Gradle completo ou CI.

## Pendências Documentais Aguardando Autorização
8. **Pendência Documental — QR GAME (Não autorizada nesta etapa):**
   - **01. Regulamento do Programa de Recompensas** (aguardando autorização e dados do controlador: Razão Social, CNPJ e e-mail).
   - **02. Termos de Uso.**
   - **03. Política de Privacidade.**

*(Concluído nesta etapa: confirmação dos preços v1.0 da `QR Store` de `1,50` a `5,00 U$-D` e aplicação da **Anotação 007** do Bloco 01 na Tela 2 do Onboarding.)*
