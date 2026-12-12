# 06 — Economia Virtual e Precisão Matemática

> **Nota de Alinhamento Conceitual e Funcional (`0.8.0-alinhamento-economia-interna`):** Documento atualizado conforme o Bloco de Correção definitivo da economia virtual interna do `QR CASH GAME`, mantendo as fórmulas e constantes exatas de `EconomyModels.kt` (`EconomicConstants` e `ExactEconomyMath`).

## 1. Fluxo Econômico Obrigatório e Princípio Inegociável
- **Economia Exclusivamente Interna:** O `QR CASH GAME` opera unicamente com economia virtual interna (`QR-COIN → Conversão interna → U$-D → Carteira virtual → Compras na QR Store`).
- **Exclusão Definitiva de Operações Financeiras Reais:** Não existem nem deverão existir saques financeiros, PIX, transferências bancárias, depósitos, pagamentos a jogadores, equivalência com moedas fiduciárias ou compra de moedas virtuais com dinheiro real. A única atividade financeira real autorizada no ecossistema é a monetização via **Google AdMob** destinada exclusivamente ao proprietário do aplicativo.

## 2. Unidades Independentes e Parâmetros Ativos (`RULE_VERSION = "v1.0"`)

1. **QR-COIN (`qrCoinBalance: Long`, inteiro exato sem casas decimais):**
   - Moeda virtual de acumulação obtida na validação de notas fiscais elegíveis.
   - **Parâmetro de referência provisório (`DEMO_CASHBACK_BPS = 200L`, equivalente a `2,00%` — alteração de percentual pendente em `docs/14`):**
     - Cálculo exato em `ExactEconomyMath.calculateDemoCashbackQrCoins(purchaseAmountCents, cashbackBps)`:
       `((purchaseAmountCents * 200) / 10.000 [RoundingMode.DOWN]) * 10`, com mínimo de `10 QR-COIN` quando ambos os operandos forem positivos.
     - Equivalência prática na simulação: **`20 QR-COIN` por `R$ 1,00` comprado** (ex.: compra de **`R$ 100,00` = `2.000 QR-COIN`**; compra de `R$ 284,90` = `5.690 QR-COIN`).
     - Pode ser convertida **exclusivamente** em `U$-D` e não possui equivalência financeira real.

2. **U$-D (`usdUnitMicros: Long`, inteiro em micro-unidades: `1 U$-D = 1.000.000 micros`):**
   - Moeda virtual própria e exclusiva do jogo (sua leitura correta é **"U cifrão D"**, nunca "U dólar", e não representa dólar americano ou moeda fiduciária).
   - `EconomicConstants.MICROS_PER_USD_UNIT = 1_000_000L` (formatação com 2 casas decimais via `BigDecimal` + `RoundingMode.DOWN`).
   - Taxa confirmada de conversão: **`100.000 QR-COIN = 1 U$-D`** (`1 QR-COIN = 10 micros de U$-D`).
   - Indicação qualificada confirmada: **`5 U$-D`** (`5.000.000 micros`).
   - Marco interno confirmado (`INTERNAL_GOAL_USD_MICROS`): **`500 U$-D`** (`500.000.000 micros`) preservado de forma neutra (sem vínculo com saques ou PIX), com benefício/finalidade final sujeitos à especificação segura em `docs/14`.
   - **Uso Exclusivo na `QR Store`:** `U$-D` é a **única moeda permitida** para aquisição de itens na `QR Store`. Tabela v1.0 confirmada pelo produto para os 5 itens iniciais: `str-2` (`1,50 U$-D`), `str-1` (`2,00 U$-D`), `str-3` (`3,00 U$-D`), `str-4` (`4,00 U$-D`), `str-5` (`5,00 U$-D`).

3. **QR-XP (`qrXpBalance: Long`, inteiro exato exclusivo para progressão):**
   - Pontuação independente destinada estritamente a **experiência, níveis (`01 Bronze` a `10 Supreme`), missões, conquistas, check-in diário e microinterações**.
   - **Fontes implementadas atualmente em `DemoEcosystemRepository` / `QrCashViewModel` / `AdMobSsvController`:**
     - Escaneamento demonstrativo de NFC-e: `+45 QR-XP`.
     - Check-in diário: `+120 QR-XP`.
     - Resgate de missões elegíveis: `rewardXp` variável por missão.
     - Anúncios recompensados via `AdMobCoordinator` / SSV: `+80 QR-XP`.
   - **Proibição na Loja:** `QR-XP` **não** é utilizado como moeda de pagamento na `QR Store` nem convertido em `U$-D` ou dinheiro real.
   - **Feedback unificado de microinterações (Bloco 02):** todo ganho/atualização de `QR-XP` dispara `QrXpMicrointeractionEvent` com `QrXpMicrointeractionPulseBanner`, contagem animada (`AnimatedLongCounter`) e feedback tátil/acústico opcional respeitando preferências de acessibilidade.
   - **Observação sobre Conquistas:** a tela `AchievementsScreen` exibe `rewardXp` e progresso por conquista, sem botão de resgate individual nesta etapa.

## 3. Regras Econômicas Inegociáveis
- Proibido uso de `Float` ou `Double` para saldos, taxas e conversões.
- Todas as operações utilizam `BigDecimal` com arredondamento conservador `RoundingMode.DOWN` ou inteiros em unidades mínimas (`centavos` / `micros`).
- Todo lançamento gera registro no extrato (`LedgerEntry` / `ledger_transactions`) com `idempotency_key` e `ruleVersion`.
- Bloqueio absoluto de saldo negativo e dupla contagem.
- O cliente Android jamais consolida saldo autoritativo do servidor sem resposta assinada e validada pelo backend.
