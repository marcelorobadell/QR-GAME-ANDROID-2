# 00 — Visão Geral do Produto

## Identidade
- **Nome:** QR CASH GAME
- **Slogan:** Escaneie. Acumule. Evolua.
- **Posicionamento:** Aplicativo Android **Local-First** de gamificação com economia virtual exclusivamente interna baseado na leitura de notas fiscais de supermercados e estabelecimentos comerciais elegíveis.
- **Modelo Operacional (`0.9.0-local-first`):** O aplicativo executa sua economia, autenticação local, carteira, loja, missões, níveis e conquistas diretamente no dispositivo via Room + DataStore + Android Keystore, sem depender de VPS dedicada, backend Laravel, MySQL remoto ou painel administrativo web.
- **Limites Conceituais Inegociáveis:** Não é cassino, casa de apostas, jogo de azar, instituição financeira ou sistema de recrutamento multinível. **Não existe e não deverá existir** dinheiro real na economia do jogo, conversão de moedas virtuais em dinheiro real, equivalência fiduciária, PIX, saques financeiros, transferências bancárias, depósitos, pagamentos a jogadores ou compra de moedas virtuais com dinheiro real. A **única atividade financeira real autorizada** é a monetização do aplicativo via **Google AdMob** destinada ao proprietário do aplicativo.

## Proposta de Valor e Fluxo Econômico Obrigatório
`QR-COIN → Conversão interna → U$-D → Carteira virtual → Compras e personalizações na QR Store`

1. **QR-COIN (Moeda Virtual de Acumulação):** Créditos virtuais internos proporcionais a compras válidas sob regra vigente (`EconomyRulesConfig.RULE_VERSION = "v1.0"`). Parâmetro inicial provisório: **2%** (`200 bps`), resultando em `20 QR-COIN` por `R$ 1,00` comprado (`10 QR-COIN` por `R$ 0,01` da base de 2%; ex.: `R$ 100,00` = `2.000 QR-COIN`). Pode ser convertida **exclusivamente** em `U$-D` e não possui equivalência financeira real.
2. **U$-D (Moeda Virtual Exclusiva do Jogo — lê-se "U cifrão D"):** Moeda virtual própria e exclusiva do ecossistema (jamais representa dólar americano ou moeda fiduciária). É creditada na carteira local após conversão de `QR-COIN` (`100.000 QR-COIN = 1 U$-D`), indicações confirmadas via QR Friends (`5 U$-D` para indicador e `5 U$-D` para indicado mediante evento remoto `referral.created`, sem exigir 1ª NFC-e) e campanhas internas autorizadas, sendo a **única moeda aceita para compras na `QR Store`**. O marco interno de `500 U$-D` permanece preservado de forma neutra, aguardando definição final de benefício pela gestão do produto.
3. **QR-XP (Pontuação de Experiência e Progressão):** Experiência estritamente voltada a níveis (`01 Bronze` a `10 Supreme`), missões, conquistas, check-in diário, microinterações e anúncios recompensados (`AdMob`). **Não** é utilizada como moeda de pagamento na `QR Store` nem convertida em `U$-D` ou dinheiro.

## Público-Alvo e Transparência Local
Consumidores cotidianos no Brasil que desejam registrar compras fiscais localmente, acumular unidades virtuais internas e evoluir de nível com privacidade no próprio aparelho, contando com **Backup Criptografado** portátil e aviso transparente de que a desinstalação sem backup acarreta perda definitiva dos dados locais.
