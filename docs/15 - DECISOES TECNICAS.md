# 15 — Decisões Técnicas (ADRs)

- **ADR-001 (Precisão Econômica):** Toda lógica de saldo e conversão usa `Long` em unidades inteiras (`centavos` / `micros`, com `1 U$-D = 1.000.000 micros`) e `BigDecimal` com `RoundingMode.DOWN`. Ponto flutuante (`Float`/`Double`) é proibido no domínio econômico.
- **ADR-002 (Tipografia Empacotada):** Fontes Google Fonts baixadas localmente em `app/src/main/res/font/` via `font-util` para evitar falhas de Downloadable Fonts offline/em container.
- **ADR-003 (Isolamento Demonstrativo Limpo):** Na etapa atual, os dados demonstrativos residem exclusivamente em `DemoEcosystemRepository` + cache local Room, sem misturar endpoints reais inativos e sem exibir faixa visual de aviso demonstrativo na interface durante a validação visual.
- **ADR-004 (Photo Picker Zero-Permission):** Seleção de imagem de comprovante usa `ActivityResultContracts.PickVisualMedia` conforme diretrizes Google Play, sem `READ_EXTERNAL_STORAGE` ou `READ_MEDIA_IMAGES`.
- **ADR-005 (AdMob e Regra U$-D):** Anúncios recompensados restritos exclusivamente a `QR-XP` para mitigação de risco regulatório e conformidade Google Play / AdMob.
- **ADR-006 (Motor Unificado de Microinterações QR-XP — Bloco 02):** Eventos de ganho/consumo de `QR-XP` convergem em `QrXpMicrointeractionEvent` com `QrXpMicrointeractionPulseBanner`, contadores animados e feedback tátil/acústico opcional respeitando as preferências de acessibilidade do usuário.
- **ADR-007 (Fundação Offline-First e Idempotência — Fase 02):** Cache local em `QrCashDatabase` (Room) aliado a `sync_outbox` e `SecurityAndIdempotencyInterceptor` (`X-Idempotency-Key` UUID) para preparar sincronização segura e tolerante a retentativas quando o backend Laravel estiver ativo.
