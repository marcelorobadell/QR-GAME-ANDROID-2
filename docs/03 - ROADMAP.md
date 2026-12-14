# 03 — Roadmap de Implementação

> **Reestruturação Local-First + QR Friends (homologação 13/12/2026):** O roadmap reflete o modelo Local-First do aplicativo Android integrado ao Worker oficial `qr-game-api` v1.2.0 para indicações globais, mantendo `backend/` como legado desacoplado em disco.

| Bloco / Fase | Escopo | Status Atual |
|---|---|---|
| **Fase 00–01 & Blocos 01–03** | Identidade visual, Design System, moedas 3D/Canvas, temas, `22` telas originais e Onboarding (`Anotação 007`) | **Concluído** (UI aguarda verificação visual em dispositivo/emulador) |
| **Reestruturação Local-First** | Centralização `EconomyRulesConfig`, remoção de acoplamentos `Retrofit`/`Laravel`/`Outbox`/`DemoRepo` do app, Room v4 (`12` tabelas + `MIGRATION_1_2`, `MIGRATION_2_3` & `MIGRATION_3_4`), Auth Local (`PBKDF2`, Keystore AES/HMAC, brute-force, auto-lock, biometria), Auth Gate estrito (`23` rotas), Backup Criptografado SAF e ID numérico `4–8` dígitos | **Concluído no código e CI**; roteiro QR Friends e backup homologados; demais cenários de UI/segurança ainda a validar |
| **Leitura Fiscal Estrutural** | `Camera2` ao vivo + `NfeQrParser` + unicidade local SHA-256 + contrato `ExternalFiscalLookupGateway` | **Concluído localmente**; ML Kit Barcode & consulta SEFAZ online pendentes |
| **Economia `QR-COIN` & `U$-D`** | Cálculo exato `BigDecimal`/`Long`, conversão `100.000 : 1`, transação atômica Room + assinatura HMAC-SHA256 | **Concluído localmente** (percentual definitivo de cashback pendente em `docs/14`) |
| **Carteira Virtual & `QR Store`** | Carteira interna (`500 U$-D` neutro), compra idempotente em `U$-D` (v1.0) e aplicação real de tema/moldura equipados | **Concluído localmente** (especificação do módulo aos `500 U$-D` pendente em `docs/14`) |
| **QR Friends (`qr-game-api` v1.2.0)** | ID numérica `4–8` dígitos com zeros à esquerda, `QrFriendsCrypto` (ECDSA P-256 `QRGAME-V1`), `QrFriendsApiGateway`, `ConnectivityObserver`, `local_referral_events`, rotação resiliente, paginação segura e recompensa dupla `5 U$-D` (indicador e indicado) | **Integrado; roteiro físico QR Friends 9/9 aprovado**; CI pós-consolidação aprovado |
| **Missões, Níveis e Conquistas** | Progressão reativa via transações locais no Room (`01 Bronze` a `10 Supreme`) | **Concluído localmente** |
| **Google AdMob Modular** | UMP consent, 6 formatos, IDs de teste, cooldown/cota persistidos no Room, recompensa travada em `QR-XP` | **Arquitetura modular concluída**; vinculação de SDKs Maven & IDs de produção pendente |
| **Legado Backend / Painel Web** | Artefatos prévios em `backend/` (Laravel/MySQL/VPS) | **Desacoplado (Legado em disco — não obrigatório no modelo Local-First)** |
| **Fases Finais de Publicação** | Homologação visual em dispositivos, auditoria Google Play & textos jurídicos homologados | **Pendente** |

## Candidato QA (14/12/2026)
Endurecimento Android parcialmente implementado e CI verde. Não reiniciar correções 01.01–07/10 sem novo achado. Segurança final e publicação abertas. Exclusão integral 02.02 reprovada; depende de Worker seguro e integração. Não repetir teste físico antes disso. [Estado atual e rastreabilidade](20%20-%20ESTADO%20ATUAL%20E%20RASTREABILIDADE.md).

## Situação de publicação confirmada pelo proprietário — 14/12/2026
O QR Game deste repositório ainda não foi enviado à Google Play Store e nenhum AAB foi gerado, conforme declaração expressa do proprietário. Classificar geração de AAB, envio, revisão e publicação como NÃO INICIADOS, e declarações definitivas de release como etapa futura, não como evidência histórica perdida. A hipótese de atualização da ficha de outro aplicativo (QR Studio) é apenas condicional e não representa publicação deste projeto. Não solicitar acesso ao Play Console nem gerar AAB exclusivamente para atualizar documentação. A verificação da hospedagem pública da política e do canal de exclusão é independente do envio e permanece sem comprovação. A principal informação técnica externa necessária para completar a reconciliação do estado atual é o código e configuração não secreta do Worker efetivamente implantado, com versão e resultados de testes já existentes. Não confundir documentação atualizada com conclusão das pendências de implementação ou homologação. Nenhuma publicação autorizada.
