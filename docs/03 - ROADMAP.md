# 03 — Roadmap de Implementação

> **Reestruturação Local-First (`0.9.0-local-first`):** O roadmap foi realinhado para refletir o modelo predominante local do aplicativo Android, mantendo como legado desacoplado as etapas baseadas em VPS/Laravel/Painel Web.

| Bloco / Fase | Escopo | Status Atual |
|---|---|---|
| **Fase 00–01 & Blocos 01–03** | Identidade visual, Design System, moedas 3D/Canvas, temas, `22` telas originais e Onboarding (`Anotação 007`) | **Concluído** (UI aguarda verificação visual em dispositivo/emulador) |
| **Reestruturação Local-First** | Centralização `EconomyRulesConfig`, remoção de acoplamentos `Retrofit`/`Laravel`/`Outbox`/`DemoRepo` do app, Room v2 (`11` tabelas + `MIGRATION_1_2`), Auth Local (`PBKDF2`, Keystore AES/HMAC, brute-force, auto-lock, biometria), Auth Gate estrito (`23` rotas), Backup Criptografado SAF e ID numérico `4–8` dígitos | **Concluído em código e testes JVM** (UI aguarda validação em aparelho/emulador) |
| **Leitura Fiscal Estrutural** | `Camera2` ao vivo + `NfeQrParser` + unicidade local SHA-256 + contrato `ExternalFiscalLookupGateway` | **Concluído localmente**; ML Kit Barcode & consulta SEFAZ online pendentes |
| **Economia `QR-COIN` & `U$-D`** | Cálculo exato `BigDecimal`/`Long`, conversão `100.000 : 1`, transação atômica Room + assinatura HMAC-SHA256 | **Concluído localmente** (percentual definitivo de cashback pendente em `docs/14`) |
| **Carteira Virtual & `QR Store`** | Carteira interna (`500 U$-D` neutro), compra idempotente em `U$-D` (v1.0) e aplicação real de tema/moldura equipados | **Concluído localmente** (especificação do módulo aos `500 U$-D` pendente em `docs/14`) |
| **QR Friends (Local + Contrato Externo)** | ID numérica `4–8` dígitos com zeros à esquerda, bloqueio de autoindicação/duplicidade local e contrato `PendingApprovalReferralGateway` | **Local concluído**; registro externo global (GitHub JSON + broker mínimo) aguarda aprovação em `docs/14` |
| **Missões, Níveis e Conquistas** | Progressão reativa via transações locais no Room (`01 Bronze` a `10 Supreme`) | **Concluído localmente** |
| **Google AdMob Modular** | UMP consent, 6 formatos, IDs de teste, cooldown/cota persistidos no Room, recompensa travada em `QR-XP` | **Arquitetura modular concluída**; vinculação de SDKs Maven & IDs de produção pendente |
| **Legado Backend / Painel Web** | Artefatos prévios em `backend/` (Laravel/MySQL/VPS) | **Desacoplado (Legado em disco — não obrigatório no modelo Local-First)** |
| **Fases Finais de Publicação** | Homologação visual em dispositivos, auditoria Google Play & textos jurídicos homologados | **Pendente** |
