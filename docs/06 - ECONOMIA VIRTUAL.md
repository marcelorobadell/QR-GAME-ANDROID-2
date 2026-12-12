# 06 — Economia Virtual e Precisão Matemática

> **Nota de Auditoria (Bloco 03 — Anotação 004):** Documento corrigido para refletir exatamente as constantes e fórmulas implementadas em `EconomyModels.kt` (`EconomicConstants` e `ExactEconomyMath`), sem alterar nenhuma regra de negócio do código.

## 1. Unidades Independentes e Parâmetros Ativos (`RULE_VERSION = "v1.0"`)

1. **QR-COIN (`qrCoinBalance: Long`, inteiro exato sem casas decimais):**
   - Ganho por validação de notas fiscais elegíveis.
   - **Parâmetro de referência implementado (`DEMO_CASHBACK_BPS = 200L`, equivalente a `2,00%`):**
     - Cálculo exato em `ExactEconomyMath.calculateDemoCashbackQrCoins(purchaseAmountCents, cashbackBps)`:
       `((purchaseAmountCents * 200) / 10.000 [RoundingMode.DOWN]) * 10`, com mínimo de `10 QR-COIN` quando ambos os operandos forem positivos.
     - Equivalência prática na simulação: **`20 QR-COIN` por `R$ 1,00` comprado** (ou `10 QR-COIN` para cada `R$ 0,01` da base de 2% — ex.: compra de **`R$ 100,00` = `2.000 QR-COIN`**; compra de `R$ 284,90` = `5.690 QR-COIN`).
     - Parâmetro configurável e versionável em `economic_rule_versions` (`version_tag = "v1.0"`).

2. **U$-D (`usdUnitMicros: Long`, inteiro em micro-unidades: `1 U$-D = 1.000.000 micros`):**
   - `EconomicConstants.MICROS_PER_USD_UNIT = 1_000_000L` (formatação com 2 casas decimais via `BigDecimal` + `RoundingMode.DOWN`).
   - Taxa inicial de conversão: **`100.000 QR-COIN = 1 U$-D`** (`1 QR-COIN = 10 micros de U$-D`).
   - Indicação qualificada inicial: **`5 U$-D`** (`5.000.000 micros`).
   - Meta inicial de desbloqueio de resgate: **`500 U$-D`** (`500.000.000 micros`).
   - **Aviso:** A equivalência de `1 U$-D` em dinheiro real **não** está definida nesta etapa (`1 U$-D != R$ 1,00` e `!= US$ 1,00`).

3. **QR-XP (`qrXpBalance: Long`, inteiro exato não conversível em dinheiro):**
   - Sistema independente de pontuação de progressão, microinterações e personalização interna.
   - **Fontes implementadas atualmente em `DemoEcosystemRepository` / `QrCashViewModel`:**
     - Escaneamento demonstrativo de NFC-e: `+45 QR-XP`.
     - Check-in diário: `+120 QR-XP`.
     - Resgate de missões elegíveis: `rewardXp` variável por missão.
     - Slot demonstrativo de anúncio recompensado: `+80 QR-XP`.
   - **Consumo implementado:** desbloqueio de itens cosméticos/funcionais internos na `QR Store` (lançamento `DEBIT` no extrato).
   - **Feedback unificado de microinterações (Bloco 02):** todo ganho/débito de `QR-XP` dispara `QrXpMicrointeractionEvent` com `QrXpMicrointeractionPulseBanner`, contagem animada (`AnimatedLongCounter`) e feedback tátil/acústico opcional respeitando preferências de acessibilidade.
   - **Observação sobre Conquistas:** a tela `AchievementsScreen` exibe `rewardXp` e progresso por conquista, mas não possui botão de resgate individual nesta etapa.

## 2. Regras Econômicas Inegociáveis
- Proibido uso de `Float` ou `Double` para saldos, taxas e conversões.
- Todas as operações utilizam `BigDecimal` com arredondamento conservador `RoundingMode.DOWN` ou inteiros em unidades mínimas (`centavos` / `micros`).
- Todo lançamento gera registro no extrato (`LedgerEntry` / `ledger_transactions`) com `idempotency_key` e `ruleVersion`.
- Bloqueio absoluto de saldo negativo e dupla contagem.
- O cliente Android jamais consolida saldo financeiro real sem validação e resposta assinada do backend.
