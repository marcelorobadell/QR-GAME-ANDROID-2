# Etapa 08 — integração Android com v1.3.2 (candidato 14/12/2026)

Autorizada pelo proprietário. Candidato preparado na branch qa/security-hardening-20261214, sem merge nem deploy de produção. Ver [evidência das etapas 05–07](../cloudflare-worker/RESULTADO-HOMOLOGACAO-ETAPAS-05-07.md). 

## Alterações
- Gateway: POST /v1/users/delete com ID e chave pública vigente, assinatura P-256 dos bytes enviados, Idempotency-Key estável por conta, nonce novo em cada tentativa. Somente HTTP 2xx, ok/deleted/completed booleanos verdadeiros e ID idêntico autorizam limpeza. Timeout/erro/retorno incompleto preservam chave e dados. Trata ID revogada e eventos anonimizados de indicação sem conceder recompensa nem bloquear cursor. 
- Repository: exige health v1.3.2 funcional, preserva Room v4, persiste DELETION_PENDING/DELETION_CONFIRMED na coluna existente. Após confirmação persistida, limpa chaves/dados locais; retentativa local possível após reinício. Bloqueia novo registro/rotação e backup da conta durante exclusão. Chave ausente, rotação pendente ou titularidade não comprovada: encaminhamento a suporte; não apagar localmente como falso sucesso.
- Interface: botão único de exclusão integral, canal externo preservado, confirmação explicita irrevogabilidade e limitações de backups externos.
- Build de QA: `./gradlew :app:assembleDebug :app:testDebugUnitTest -PqrFriendsStaging=true`. Apenas debug com flag explícita usa URL de homologação, banco/prefs/sessão/arquivo ECDSA separados e aliases de chave isolados. Transferência de backups bloqueada somente nessa build; usar identidades fictícias e perfil/dispositivo de teste. Não alterar applicationId/assinatura. Release mantém URL de produção e não deve ser distribuído enquanto backend não homologado para produção. 

## Portão
Código candidato não equivale a compilação ou homologação. Conferir CI, testes unitários de exclusão, assinatura APK e fluxo físico com contas fictícias novas, incluindo perda de resposta e retentativa. Produção não será acessada para testes. Auditoria e validação física geral continuam pendentes. O histórico Git de registros de teste preserva commits anteriores; a ausência de IDs refere-se ao JSON atual. Sem AAB/publicação.

## Regressões adicionadas
QrFriendsDeletionIntegrationTest: confirmação estrita e identidade/assinatura/nonce, proteção contra chave ausente, anonimização e cursor, health contra registro incorreto, perda de resposta e retentativa após recriar repositório com preservação de segunda conta. Testes escritos; execução ainda não comprovada. Chaves AES/HMAC locais também usam namespace separado na build QA. 

## Evidências de implementação e CI — 14/12/2026
- Commit funcional: `5f8aef71fde8e4b22ef4a9e31f44d0d435ed6021`.
- Testes e isolamento complementar: `72b7f98e3af66dc891dedb98336e94a1d6cc8599` (4 métodos de regressão novos; não executados até esta consulta).
- Workflow ajustado somente na branch QA: `d5b6ec1ea465f1b81613c61b8674d3d0dc28ee55`; push na QA ou PR a partir da QA gera build com `ORG_GRADLE_PROJECT_qrFriendsStaging=true`, artefato `app-debug-staging-apk` e testes Robolectric. Preservados applicationId, signingConfigs e main.
- [PR #1](https://github.com/marcelorobadell/QR-GAME-ANDROID-2/pull/1) criado em rascunho, sem merge, para revisão/CI.
- Bloqueio observado: API do GitHub retorna 404 na consulta a `actions/workflows/android-ci.yml`; listagem de runs vazia inclusive após push e abertura do PR. Não é possível concluir que o workflow iniciou ou que compilou. Conferir/ativar Actions no repositório independente e executar workflow na branch QA. Nenhum APK novo entregue.
- Etapa 08 **em andamento**; 7/10 etapas concluídas. Portão: CI verde, novo APK com certificado verificado, sem segredos e com destino de homologação. Não usar build de produção para testes, não publicar, não fazer merge. 
