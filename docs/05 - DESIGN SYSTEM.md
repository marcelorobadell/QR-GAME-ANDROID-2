# 05 — Design System (QR CASH GAME)

## 1. Direção Artística
Fusão entre **fintech de alta relojoaria**, **carteira digital futurista** e **interface de jogo mobile moderna**, evitando templates administrativos genéricos e empilhamentos monótonos de retângulos.

## 2. Paleta de Tokens (`Color.kt` e `Theme.kt`)
Tokens implementados em `QrCashExtendedColors` via `QrCashThemeTokens.colors`, com suporte dinâmico ao tema adquirível `str-1` (**Obsidian Gold** — realça bordas, destaques e botões em dourado quando equipado na `QR Store`):

| Token Semântico | Tema Escuro Premium | Tema Claro Premium |
|---|---|---|
| `voidBackground` | `#080A14` (`ObsidianBlack`) | `#F3F6FD` (`PearlMist`) |
| `deepSurface` | `#10152E` (`MidnightBlue`) | `#FFFFFF` (`PurePearlSurface`) |
| `glassSurface` | `#161D3D` (`DeepSlateGlass`, alpha `0.76f`) | `#E7EEFC` (`SoftIceGlass`, alpha `0.88f`) |
| `cyberPurple` | `#7938F2` (`CyberPurple`) | `#6024D6` (`RoyalPurpleLight`) |
| `electricBlue` | `#4268FF` (`ElectricBlue`) | `#284EE0` (`ElectricBlueLight`) |
| `cyanNeon` | `#00D9FF` (`NeonCyan`) | `#0087A8` (`TealCyanLight`) |
| `emeraldCredit` | `#00E6A0` (`EmeraldGreen`) | `#008F62` (`EmeraldMintLight`) |
| `goldPrimary` | `#FFC857` (`RoyalGold`) | `#B87900` (`SovereignGoldLight`) |
| `goldDeep` | `#D98E14` (`DeepAmberGold`) | `#8C5A00` |
| `hyperPink` | `#EC4899` (`HyperPink`) | `#C22570` (`BerryPinkLight`) |
| `textPrimary` | `#F5F7FF` (`CrystalWhite`) | `#0A0F24` (`DeepNavyText`) |
| `textSecondary` | `#9AA5CE` (`MutedSteel`) | `#4B5578` (`SlateInkSecondary`) |
| `dangerCoral` | `#FF5A79` | `#D1294E` |

## 3. Tipografia Local (`app/src/main/res/font/` e `Type.kt`)
- **Display / Títulos:** `Space Grotesk` (impacto geométrico e numérico).
- **Corpo / UI:** `Plus Jakarta Sans` (legibilidade refinada).
- **Valores / Chaves Fiscais / Códigos / IDs Numéricos:** `JetBrains Mono` (precisão tabular).

## 4. Identidade Gráfica das Três Unidades (`CurrencyVisuals.kt`)
- **`QrCoin3D` (QR-COIN):** Moeda circular 3D metálica dourada com aro serrilhado, brilho especular animado e matriz inspirada em QR Code ao centro.
- **`UsdUnitEmblem` (U$-D):** Cédulas estilizadas em Canvas (verde esmeralda e detalhes metálicos turquesa/dourado), com faixa holográfica de segurança e medalhão central exclusivo da moeda virtual `U$-D` (lê-se *"U cifrão D"*, sem representar dólar americano ou moeda fiduciária).
- **`QrXpCrystal` (QR-XP):** Cristal prismático facetado em azul elétrico e roxo tecnológico com aura controlada.

## 5. Tour Inicial (`SplashOnboardingScreens.kt`)
- **Tela 1:** *"Transforme suas compras em recompensas."*
- **Tela 2:** *"Acumule e conquiste recompensas."* com trio `QrCoin3D`, `UsdUnitEmblem` e `QrXpCrystal` e o texto aprovado da **Anotação 007** para `U$-D`: *"U$-D: a cada 100 mil QR-COINS acumulados, você poderá convertê-los em 1 U$-D. Sua meta inicial é alcançar 500 U$-D."*
- **Tela 3:** *"Sua evolução abre novas possibilidades."* + emblemas Bronze/Diamante/Supreme + descrição com quebra obrigatória imediatamente antes de `"QR Cash Game."`.

## Conferência estática — 14/12/2026
Paleta e tipografia acima confirmadas em Color.kt, Theme.kt e Type.kt; o tema ativo str-1 muda cyanNeon, electricBlue e glassBorder para os acentos dourados conforme o modo. Modos DARK/LIGHT/SYSTEM, transição de cores de 360 ms e raios 12/20/28/36 dp. CurrencyVisuals.kt contém QrCoin3D, UsdUnitEmblem e QrXpCrystal. SplashOnboardingScreens.kt contém os três títulos e a quebra explícita antes de QR Cash Game.; na segunda tela, QR-XP tem a descrição "experiência para níveis, missões e conquistas.". Isso confirma implementação estática, não homologação de todos os tamanhos de tela, contraste real ou TalkBack. Não repetir aprovações de UI já registradas sem impacto. [Estado atual](20%20-%20ESTADO%20ATUAL%20E%20RASTREABILIDADE.md).
