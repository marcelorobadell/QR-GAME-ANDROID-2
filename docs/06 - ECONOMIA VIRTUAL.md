# 06 — Economia Virtual e Precisão Matemática (Local-First)

> **Centralização em Código (`0.9.0-local-first`):** Todos os parâmetros econômicos, limites operacionais e catálogos internos residem em uma única fonte versionada dentro do aplicativo Android: `domain/config/EconomyRulesConfig.kt` (`RULE_VERSION = "v1.0"`).

## 1. Fluxo Econômico Obrigatório e Princípio Inegociável
- **Economia Exclusivamente Interna:** `QR-COIN → Conversão interna → U$-D → Carteira virtual → Compras na QR Store`.
- **Exclusão Definitiva de Operações Financeiras Reais:** Não existem nem deverão existir saques financeiros, PIX, transferências bancárias, depósitos, pagamentos a jogadores, equivalência com moedas fiduciárias ou compra de moedas virtuais com dinheiro real. A única atividade financeira real autorizada é a monetização via **Google AdMob** destinada exclusivamente ao proprietário do aplicativo.

## 2. Unidades Independentes e Parâmetros (`EconomyRulesConfig` — `RULE_VERSION = "v1.0"`)

1. **QR-COIN (`qrCoinBalance: Long`, inteiro exato sem casas decimais):**
   - Moeda virtual de acumulação obtida após registro fiscal aceito pela verificação estrutural local; não há confirmação oficial SEFAZ.
   - **Parâmetro provisório preservado (`PROVISIONAL_CASHBACK_BPS = 200L` / `2,00%` — alteração pendente em `docs/14`):**
     - Cálculo exato em `ExactEconomyMath.calculateDemoCashbackQrCoins(purchaseAmountCents, cashbackBps)`:
       `((purchaseAmountCents * 200) / 10.000 [RoundingMode.DOWN]) * 10`, mínimo de `10 QR-COIN` quando ambos os operandos forem positivos (`R$ 100,00` = `2.000 QR-COIN`).
   - Pode ser convertida **exclusivamente** em `U$-D` e não possui equivalência financeira real.

2. **U$-D (`usdUnitMicros: Long`, inteiro em micro-unidades: `1 U$-D = 1.000.000 micros`):**
   - Moeda virtual própria e exclusiva do jogo (lê-se **"U cifrão D"**, jamais dólar americano ou moeda fiduciária).
   - Taxa confirmada de conversão: **`100.000 QR-COIN = 1 U$-D`** (`1 QR-COIN = 10 micros de U$-D`).
   - Indicação confirmada via **QR Friends (`qr-game-api` v1.2.0)**: **`5 U$-D` (`5.000.000` micros) para o indicador (`referrer`) e `5 U$-D` (`5.000.000` micros) para o indicado (`referee`)** (`EconomyRulesConfig.REFERRAL_REFERRER_REWARD_USD_MICROS` e `REFERRAL_REFEREE_REWARD_USD_MICROS`), creditados mediante evento remoto `referral.created` confirmado, sem exigência da 1ª NFC-e, limitados a **uma única recompensa por participante e por indicação**, com auditoria de legados já remunerados em `local_referrals`/`local_ledger` (sem estorno automático) e complemento idempotente para eventos `referee` previamente sincronizados com `0 U$-D`.
   - Marco interno confirmado (`INTERNAL_GOAL_USD_MICROS`): **`500 U$-D`** (`500.000.000 micros`) mantido de forma neutra (benefício final pendente em `docs/14`).
   - **Uso Exclusivo na `QR Store` (v1.0 confirmado):** `str-2` (`1,50 U$-D`), `str-1` (`2,00 U$-D`), `str-3` (`3,00 U$-D`), `str-4` (`4,00 U$-D`), `str-5` (`5,00 U$-D`).

3. **QR-XP (`qrXpBalance: Long`, inteiro exato exclusivo para progressão):**
   - Destinado exclusivamente a **níveis (`01 Bronze` a `10 Supreme`), missões, conquistas, check-in diário e anúncios recompensados**:
     - Escaneamento fiscal: `+45 QR-XP`.
     - Check-in diário: `+120 QR-XP`.
     - Missões elegíveis: `150` a `1.200 QR-XP`.
     - Vídeo recompensado AdMob: `+80 QR-XP` (travado contra `U$-D` em `AdFormatConfig`).
   - **Proibição na Loja:** `QR-XP` nunca pode ser gasto na `QR Store` nem convertido em `U$-D` ou dinheiro real.

## 3. Garantias Transacionais Locais (`LocalEcosystemRepository` + `LocalCryptoVault`)
- Proibido uso de `Float` ou `Double` nos cálculos monetários de saldos, taxas e conversões (Float usado apenas para razão visual de progresso em internalGoalProgressRatio) (`BigDecimal` + `RoundingMode.DOWN`).
- Todas as mutações de saldo (scan, conversão, compra na loja, check-in, missão, recompensa AdMob, indicação) executam dentro de `database.withTransaction` com bloqueio absoluto de saldo negativo, registro obrigatório em `local_ledger` com `idempotencyKey` e recálculo imediato do digest **HMAC-SHA256** (`integrityDigest`) da carteira.
- **Transparência técnica:** por ser processamento local no dispositivo, a integridade criptográfica detecta alterações casuais no SQLite, mas não substitui autoridade server-side caso o aparelho esteja comprometido (root/debug avançado).

## Conferência estática — 14/12/2026
EconomyRulesConfig.kt e EconomyModels.kt confirmam v1.0, 200 bps provisórios, conversão 100.000:1, 5 U$-D para cada participante, marco 500 U$-D, cinco preços de loja, 45/120/80 QR-XP, cinco missões de 150–1.200 QR-XP e dez níveis de Bronze (0 XP) a Supreme (80.000 XP). Conversão calcula coins × 1.000.000 ÷ 100.000 com arredondamento para baixo; cashback retorna zero quando entrada não positiva, mínimo 10 quando ambas positivas. initialRewardOffers é vazio fora de BuildConfig.DEBUG: campanhas e cupons demonstrativos não são benefícios disponíveis em release. AdMob real não integrado. LocalBackupSnapshot.hasConsistentEconomy verifica cadeia e totais do ledger, duplicidade e correspondências no backup; não é prova de origem econômica independente. A confirmação de configuração não equivale a homologação de todos os fluxos. [Estado atual](20%20-%20ESTADO%20ATUAL%20E%20RASTREABILIDADE.md).
