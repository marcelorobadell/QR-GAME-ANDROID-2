# 04 — Mapeamento Funcional Completo (Local-First)

> **Transparência de Estado (homologação 13/12/2026):** Todas as funcionalidades principais operam localmente no dispositivo por meio do `LocalEcosystemRepository`, `QrCashDatabase` (Room **v4**), `LocalAuthStore` e `LocalCryptoVault`, protegidas por autenticação local obrigatória (`AuthGateScreen`), enquanto o sistema **QR Friends** comunica-se exclusivamente com `qr-game-api` v1.2.0 via `QrFriendsApiGateway` + ECDSA P-256. Não há simulação falsa de SEFAZ: recursos que dependem de serviços externos sem SDK Maven exibem seu estado local de forma explícita.

## Fluxo Inicial e Portão de Autenticação (3 Destinos)
- **Splash (`splash`):** Animação de entrada com `QrCoin3D`, redirecionando para `onboarding`, `auth` ou `home` conforme `onboardingCompleted` e `authSession.isReadyAndUnlocked`.
- **Tour Inicial (`onboarding` — 3 páginas):** Textos e composição visual aprovados nos Blocos 01/03 e **Anotação 007** (`"U$-D: a cada 100 mil QR-COINS acumulados, você poderá convertê-los em 1 U$-D. Sua meta inicial é alcançar 500 U$-D."`).
- **Portão Local (`auth` — `AuthGateScreen`):**
  - Criação de conta local com nome, usuário, senha (`PBKDF2WithHmacSHA256`, mín. `8` caracteres), escolha ou geração da **ID numérica de 4 a 8 dígitos** (preservando zeros à esquerda), botões **Verificar ID** (`/v1/users/check`) e **Validar** indicador (`/v1/referrals/validate`), com envio atômico via `/v1/users/register` ou fila `PENDING` offline.
  - Login com usuário e senha locais, controle de tentativas falhas (`5` tentativas -> bloqueio de `60s`).
  - Tela de sessão bloqueada (`Locked Session`) com senha local e botão opcional de **Biometria** (`BiometricPrompt`).
  - Restauração direta de **Backup Criptografado** via SAF na tela inicial de acesso e aviso transparente de risco de perda de dados ao desinstalar sem backup (incluindo `KEY_LOST` para backup sem chave válida).

## Navegação Principal (5 Destinos — Protegidos por `AppRouteGatePolicy`)
1. **Início (`home`):** Destaque da moeda `QR-COIN`, saldo animado, check-in diário (`+120 QR-XP` com unicidade por dia no Room), progresso para `500 U$-D`, campanhas locais, atividades recentes e atalhos inteligentes.
2. **Atividades (`activities`):** Hub para Missões, Níveis, Conquistas, Indicações (`5 U$-D` para indicador e indicado) e Estatísticas.
3. **Escanear (`scan`):** Preview ao vivo via `Camera2` (`CAMERA` runtime, lanterna e foco contínuo), entrada manual da chave ou URL NFC-e/CF-e, parser `NfeQrParser` (UF IBGE, CNPJ, modelo `65`/`59`, Módulo-11), bloqueio local anti-duplicidade via hash SHA-256 no Room e aviso claro de que a verificação atual é estrutural local (não consulta a SEFAZ ao vivo). Seleção de imagem via Photo Picker zero-permission (`PickVisualMedia`).
4. **Recompensas (`rewards`):** Campanhas locais, consentimento UMP persistido, vídeo recompensado via `AdMobCoordinator` (`+80 QR-XP` com cooldown e teto diário persistidos no Room + deduplicação de `ad_network_tx_id`), slot nativo rotulado `Publicidade` e acesso à `QR Store`.
5. **Carteira (`wallet`):** Saldos locais (`U$-D`, `QR-COIN`, `QR-XP`), selo `wallet_integrity_badge` refletindo a assinatura **HMAC-SHA256**, botão `Regra v1.0`, card `Marco Interno da Carteira` (`500 U$-D` neutro), atalho para `QR Store` e extrato auditável filtrado por unidade. Sem PIX ou saques.

## Navegação Secundária (15 Rotas)
- **Perfil (`profile`):** Dados da conta (`@handle`, `ID` numérica de 4–8 dígitos), selo de integridade HMAC, edição local de perfil, ações **Exportar Backup** (gera envelope AES-256-GCM com chave ECDSA recuperável e eventos de indicação quando disponíveis, via `CreateDocument`), **Restaurar** (`OpenDocument`), **Bloquear** sessão e **Sair**.
- **Configurações (`settings`):** Tema (`Escuro`, `Claro`, `Sistema`), chips de **Bloqueio Automático** (`Desativado`, `1 min`, `5 min`, `15 min`), switch de **Biometria Opcional**, redução de movimento, vibração e efeitos sonoros.
- **Notificações (`notifications`):** Alertas locais gerados por compras, conversões, indicações QR Friends, loja e conta, com marcação de leitura no Room.
- **Histórico Fiscal (`history`):** Linha do tempo das notas registradas no Room com pesquisa e filtros por status.
- **Conversão (`exchange`):** Simulador e conversor atômico `QR-COIN -> U$-D` (`100.000 : 1`, `RoundingMode.DOWN`) com animação progressiva.
- **Indicações (`friends`):** Exibição da ID numérica (preservando zeros à esquerda), QR Code em Canvas, cópia de link, regra clara (`5 U$-D` para indicador e indicado mediante evento confirmado), banner de rotação de chave pendente quando aplicável, card de status remoto QR Friends (`NOT_REGISTERED`, `PENDING`, `REGISTERED`, `CONFLICT_LEGACY`, `KEY_LOST`), ações **Registrar no QR Friends**, **Sincronizar Agora** (`/v1/referrals/sync`) e vínculo pré-registro.
- **Missões (`missions`):** Progresso reativo persistido no Room e resgate idempotente de `QR-XP`.
- **Níveis (`levels`):** Trilha `01 Bronze` a `10 Supreme` com cálculo em `EconomyRulesConfig`.
- **Conquistas (`achievements`):** Galeria em 9 categorias atualizada reativamente a cada operação no Room.
- **Loja Interna (`store`):** Catálogo v1.0 em `U$-D` (`1,50` a `5,00 U$-D`), compra atômica debitando apenas `U$-D` (sem tocar `QR-XP`) e botão `Aplicar`/`Aplicado` para equipar tema (`str-1` Obsidian Gold altera a paleta global do app em tempo real) e molduras/emblemas/efeitos.
- **Estatísticas (`stats`):** Gráfico em Canvas calculado diretamente sobre os lançamentos reais de `QR-COIN` das últimas notas validadas no Room (sem dados fictícios estáticos).
- **Segurança (`security`):** Diagnóstico do cofre local (sessão, auto-lock, integridade HMAC-SHA256, `RULE_VERSION`, limitações locais transparentes) e **Excluir Conta Local Definitivamente (LGPD)** com confirmação. Inclui **Rotacionar Chave** (`/v1/auth/rotate-key`) com explicação contextual, confirmação, estado de recuperação e aviso de novo backup.
- **Suporte (`support`), Termos (`terms`) e Privacidade (`privacy`):** Conteúdo adaptado ao modelo Local-First; textos jurídicos definitivos seguem pendentes de homologação em `docs/14`.

**Anotação 001:** ação de rotação transferida para Configurações → Segurança; nova interface aprovada pelo proprietário em 14/12/2026; CI aprovado. Após rotação gerar novo backup.

## Candidato QA (14/12/2026)
ScanScreen.kt: exemplos e valor fictício condicionados a BuildConfig.DEBUG; validação estrutural, não consulta SEFAZ nem prova autenticidade fiscal. SecurityScreen/ViewModel/repositório: exclusão somente local, solicitação remota por e-mail; exclusão integral automática inexistente. PrivacyNotice.kt descreve limites. AdMobCoordinator usa bridge staging, não SDK real. [Estado atual e rastreabilidade](20%20-%20ESTADO%20ATUAL%20E%20RASTREABILIDADE.md).
