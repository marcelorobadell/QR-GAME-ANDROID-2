# 14 — Pendências Conhecidas (atualizado 13/12/2026)

## 1. QR Friends (`qr-game-api` v1.2.0) — Itens Resolvidos e Limitações Conhecidas
- **Implementado e Encerrado no Código (`0.9.3-qr-friends`):**
  - Regras econômicas definitivas aprovadas e aplicadas: **`5 U$-D` (`5_000_000L` micros) para o indicador (`referrer`) e `5 U$-D` (`5_000_000L` micros) para o indicado (`referee`)** diretamente no evento remoto confirmado `referral.created`, sem exigência de 1ª NFC-e, centralizados em `EconomyRulesConfig`, com proteção contra duplicidade de legados e complemento idempotente de eventos `referee` previamente sincronizados com `0 U$-D`.
  - Integração completa com `https://qr-game-api.dietasmilenares.workers.dev` via `QrFriendsApiGateway` + `QrFriendsCrypto` (ECDSA P-256 SEC1 87 chars + IEEE P1363 64 bytes + assinatura canônica `QRGAME-V1`).
  - Rotação de chave resiliente em `LocalEcosystemRepository.rotateRemoteKey()` com persistência prévia da operação e `Idempotency-Key` no Room v4 (`MIGRATION_3_4`), preservação simultânea das chaves antiga e nova durante estados inconclusivos, verificação remota via `POST /v1/auth/verify`, recuperação automática na inicialização/sincronização e exclusão da chave antiga somente após confirmação remota e commit local.
  - Validação estrita do healthcheck diretamente na raiz do JSON (`status`, `api_version`, `schema_version`, `github.reachable`, `storage.durable_object`, `registry.path`), validação estrita de integridade/titularidade dos eventos `referral.created` em `@Transaction` atômica e bloqueio de marcação falsa de `SYNCED` na paginação.
- **Limitação Conhecida da API de Paginação (`since`-only):**
  - O contrato atual de `POST /v1/referrals/sync` na `qr-game-api` v1.2.0 aceita apenas `since` (timestamp) e `limit`, sem cursor composto opaco `(created_at, event_id)`. Caso uma conta receba mais de `limit` eventos (`100`) exatamente no mesmo instante (`cursor == since` com `has_more = true`), a API não avança apenas com `since`. O aplicativo protege a conta interrompendo o loop com status `ERROR` explícito (`cursor não avançou`), nunca marca `SYNCED` e preserva os eventos já processados de forma idempotente; a resolução definitiva para empates massivos superiores a uma página completa dependeria de evolução futura do backend caso seja necessária.
- **Homologação do roteiro QR Friends:** 9/9 aprovados conforme relato do proprietário em 13/12/2026, incluindo correção e reteste do backup integral. CI main aprovado. Ver [registro](18%20-%20HOMOLOGACAO%20FISICA%202026-12-13.md).
- **Anotação 001 implementada (14/12/2026):** Rotacionar Chave transferido para Configurações → Segurança, com confirmação, orientação de novo backup e estado da chave. Revalidação física da interface aprovada pelo proprietário e CI aprovado em 14/12/2026. Anotação 001 encerrada; revisão de segurança pré-release permanece pendente. Anotação 002 (backup integral) concluída no cenário homologado.
- **Segurança pré-release:** backup e senha permitem cópia da identidade, sem exclusividade por dispositivo; revisar recuperação/revogação, backups obsoletos, atomicidade, restauração e privacidade. Chaves antigas perdidas continuam irrecuperáveis.

## 2. Dependências Externas Opcionais / Maven Online
- **Google AdMob & UMP SDK:** Vincular `com.google.android.gms:play-services-ads` e `com.google.android.ump:user-messaging-platform` em `AdMobSdkBridge` quando definir IDs de produção (mantidos **Test Ads** nesta fase).
- **ML Kit Barcode Scanning:** Plugável no `CameraScannerPreview` (`ScanScreen`) para decodificação automática de QR Code por frame da câmera/galeria.
- **Consultas Fiscais Externas (SEFAZ):** Integrar provedor/adaptador oficial por UF no contrato `ExternalFiscalLookupGateway` caso o produto decida ativar validação fiscal remota além da verificação estrutural local.

## 3. Decisões de Produto Pendentes (Fora do Escopo QR Friends)
- **Novo Percentual de Cashback (`EconomyRulesConfig`):** Permanece o valor provisório de referência de `2%` (`200 bps`) até definição oficial. *(Conversão `100.000 QR-COIN = 1 U$-D` e indicação QR Friends `5 U$-D` para indicador e indicado já confirmadas).*
- **Nova Regra do Rewarded AdMob:** Cooldown (`60s`) e limite diário (`8/dia`) definitivos permanecem pendentes; prêmio segue travado em `+80 QR-XP` até resolução segura sobre a hipótese pendente de `1/2/3 U$-D` com chance `80% / 10% / 10%` frente às políticas AdMob/Play e anti-aleatoriedade.
- **Módulo Desbloqueado aos `500 U$-D`:** Meta `500 U$-D` confirmada de forma neutra; aguardando nome autoral sem marca de terceiros (*"Monopoly"*), regras sem azar/apostas e definição se o saldo é apenas pré-requisito ou consumido.

## 4. Pendências de Validação e Documentação Jurídica
- **Validação complementar em dispositivos:** validar matriz API 24–36, atualização sobre versão anterior com mesma assinatura, biometria, Camera2, QR Store, TalkBack, cadastro novo offline/reconexão e cenários negativos de backup. O roteiro QR Friends de nove testes não substitui esta revisão ampla. Em caso de falha física, capturar:
  `adb logcat -c && adb logcat -v time AndroidRuntime:E SQLiteLog:E ActivityManager:W QrCash*:V *:S`
- **Pendência Documental — QR GAME (Não autorizada nesta etapa):** Textos finais homologados de **Regulamento**, **Termos de Uso** e **Política de Privacidade** com dados oficiais do controlador (Razão Social, CNPJ, e-mail), incluindo menção ao envio apenas de ID numérica, chave pública ECDSA e `referred_by` opcional ao serviço QR Friends.

## 5. Preparação para publicação (pendente)

- Revisão final de segurança, privacidade, Google Play e AdMob/UMP; confirmar implementação dos SDKs e regras efetivas no código, sem pressupor ativação.
- Revisar configuração release, assinatura e gerar AAB assinado após autorização. Proprietário confirmou em 14/12/2026: nenhum AAB gerado e nenhum envio à Play Store. Etapa de publicação não iniciada.
- A aprovação funcional relatada não representa aprovação oficial do Google Play nem validação de todos os módulos.

## 6. Auditoria de segurança — 14/12/2026

Primeira rodada registrada em [19 — Auditoria de Segurança](19%20-%20AUDITORIA%20DE%20SEGURANCA.md). Na QA, SEC-001–007 e ACH-01.10 têm correções implementadas e CI verde; reprovação da main preservada como histórico. SEC-008/009 parcialmente mitigados. Não recomendar reimplementação sem novo achado. Worker, validações específicas, dependências e AAB pendentes. Não confundir CI verde ou homologação funcional com encerramento de segurança.

## Pendências vigentes QA
- 02.02 exclusão integral reprovada; Worker candidato v1.3.0 com impedimentos e 0/20 testes declarados. Corrigir/homologar isoladamente mediante autorização, integrar Android, só então validar conta sintética.
- 01.08/09 portabilidade/revogação e retenção; 01.11/12 Worker/replay/rate limit; 01.13 dependências/advisories/Lint/release; 01.14/16 cobertura/evidência residual; 01.17 não homologado.
- Validação física pontual de biometria/inatividade, proteção/compatibilidade de backup, câmera/galeria/duplicidade e fluxo fiscal/loja. Não repetir instalação, navegação e restauração aprovadas por relato sem justificativa.
- Política/canal, controlador, declarações Play, assinatura e AAB a comprovar; SDK Ads/UMP e leitura automática fiscal não implementados. [Estado atual e rastreabilidade](20%20-%20ESTADO%20ATUAL%20E%20RASTREABILIDADE.md).

## Situação de publicação confirmada pelo proprietário — 14/12/2026
O QR Game deste repositório ainda não foi enviado à Google Play Store e nenhum AAB foi gerado, conforme declaração expressa do proprietário. Classificar geração de AAB, envio, revisão e publicação como NÃO INICIADOS, e declarações definitivas de release como etapa futura, não como evidência histórica perdida. A hipótese de atualização da ficha de outro aplicativo (QR Studio) é apenas condicional e não representa publicação deste projeto. Não solicitar acesso ao Play Console nem gerar AAB exclusivamente para atualizar documentação. A verificação da hospedagem pública da política e do canal de exclusão é independente do envio e permanece sem comprovação. Naquela etapa faltava o código do Worker implantado; fonte e informações de configuração fornecidas posteriormente pelo proprietário, conforme registro de reconciliação abaixo. Não confundir documentação atualizada com conclusão das pendências de implementação ou homologação. Nenhuma publicação autorizada.

## Evidência complementar do Worker — 14/12/2026
ZIP original QR-Game-Cloudflare-Worker-v1.3.0.zip recebido e conferido: worker.js, API.md, ANDROID_INTEGRATION.md, TEST_PLAN.md, REPORT.md. O relatório identifica v1.2.0 como implantada na data da consulta e descreve configuração; fonte v1.3.0 candidata confirma novo endpoint e impedimentos já auditados. Testes T01–T20: NÃO EXECUTADOS (0/20 executados, sem aprovações nem reprovações). Não inclui fonte v1.2.0, arquivo Wrangler ou comprovação atual independente de deploy/REGISTRY_PATH efetivo. Consulta pública GET / indisponível. Não solicitar novamente estes cinco arquivos nem testes repetidos. Naquela etapa faltava a fonte v1.2.0, recebida e confrontada posteriormente conforme registro abaixo. Ver inventário, hashes e análise no documento de auditoria do Worker. Nenhum código ou infraestrutura alterado.

## Fonte v1.2.0 recebida e confrontada — 14/12/2026
O proprietário forneceu o worker.js integral da versão que identifica como implantada (qr-game-api, v1.2.0, schema 2), mais os nomes dos bindings e caminho padrão. Confronto estático concluído; não solicitar novamente os arquivos Worker. REPORT.md e código concordam quanto à versão, escopo e ausência de exclusão remota. Achados W12-01–08 registrados em [auditoria do Worker](publicacao/AUDITORIA-WORKER-1.3.0.md): health em envelope versus raiz no Android, idempotência somente no cadastro e lacunas de cache, replay/rate limit, concorrência, limites de corpo, paginação e privacidade. 01.11 auditado estaticamente com achados abertos; 01.12 parcialmente protegido, não homologado. 02.02 continua reprovado integral; v1.3.0 candidata com 0/20 testes executados. Nenhum novo teste. Configuração efetiva e deployment não verificados independentemente; valores secretos não necessários. A documentação descreve o estado conhecido e as limitações; não equivale a certificação de segurança nem autorização de deploy.

Priorizar W12-01–08 na próxima etapa autorizada de segurança/contrato; nenhuma correção automática decorrente desta atualização. Não pedir nova entrega de arquivos Worker; validação operacional somente quando necessária ao desenvolvimento/homologação.


## Continuidade vigente — Etapa 10, atividade 10.01 concluída (14/12/2026)
Repositório ativo marcelorobadell/QR-GAME-ANDROID-2, branch qa/security-hardening-20261214. [10.01 — Consolidação](23%20-%20ETAPA%2010.01%20-%20CONSOLIDACAO.md): resultados físicos 13 aprovados no escopo (com ressalvas), 2 dispensados e 1 parcial/pendente (teste 15). 37/37 simulações Worker v1.3.2, 33/33 API real, 74/74 Android preservados; não reexecutados nesta atividade. E10-001–008 classificados com evidências e destinos. A primeira conta fictícia residual e a causa da falha de autenticação/exclusão não estão resolvidas. Requisito de ID global e internet obrigatória, anonimização local, credenciais e demais critérios pré-release continuam abertos. As seções anteriores são históricas e não representam estado vigente quando divergirem desta consolidação. [Plano de liberação](22%20-%20ETAPA%2010%20-%20PLANO%20DE%20LIBERACAO.md): 1/12. Próxima atividade 10.02 mediante orientação do proprietário. Sem alterações funcionais, produção, merge ou publicação.
