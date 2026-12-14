# Atividades 10.02 e 10.03 — ID global e internet obrigatória

14/12/2026. Execução conjunta autorizada pelo proprietário. Repositório marcelorobadell/QR-GAME-ANDROID-2; QA qa/security-hardening-20261214. Escopo exclusivo de homologação; sem merge, publicação ou alteração de produção.

## 10.02 — Autoridade do backend e teste real de concorrência
Código Worker v1.3.2 preservado (blob 7d0bab49294b8b0af9272e2d5c1e92ebe293552a). Duas chaves P-256 independentes geradas em execução efêmera do Browser Run, duas requisições assinadas concorrentes (Promise.allSettled) para a mesma ID fictícia 86052451, com idempotência e nonces independentes. Antes de escrever, health 200 confirmou API v1.3.2, caminho qr-game/registry.test.json, 1 usuário ativo e 5 revogações. Apenas Preview homologacao recebeu as requisições; dados residuais anteriores preservados.

| Verificação | Resultado | Request ID |
|---|---|---|
| Cadastro vencedor | HTTP 201 | ef0212f8-4d00-45d2-8a65-aea80e0e7344 |
| Cadastro concorrente | HTTP 409 ID_ALREADY_REGISTERED | b00c60ed-c4ea-46c6-9b50-52d23349b30c |
| Autenticação vencedor | HTTP 200, authenticated=true | 07d79b6d-b351-4795-b4ba-c728ba9eec2b |
| Autenticação perdedor | HTTP 401 INVALID_SIGNATURE | 62f56a5f-21c4-4a1e-b98c-ad7438177805 |
| Exclusão do vencedor | HTTP 200, completed=true | a7be2906-9870-490a-a7c2-eef89e1df4d2 |

Releitura real do GitHub: blob 71e8a54af361698f00594ffaeb4939a8308511f8, 1 usuário residual (final 32), 2 indicações anonimizadas e 6 revogações (uma nova pelo teste concorrente), ausência da ID fictícia de concorrência entre os usuários ativos. Health final HTTP 200 com os mesmos totais. Produção f7bbeed6-a86b-490c-98dd-5026fcba2fe6 e Preview 1ecccd1c-8ecf-4bda-a1fc-f31793328bd8 inalterados; namespaces isolados. Resultado prova unicidade e titularidade naquele cenário concorrente, não carga ampla nem teste físico entre instalações.

## 10.02 — Correção candidata Android
Commit funcional `484a872728dda15844716b71582f673190e5af10`.
- Consulta de disponibilidade exige resposta booleana e correspondência explícita da ID; validação do indicador exige identidade correspondente. Mensagem de duplicidade local neutralizada para não sugerir unicidade por aparelho.
- Cadastro requer pré-validação remota; indisponibilidade não cria conta local. Identidade provisória persistida antes da mutação remota para retentativa segura; sessão só liberada após status REGISTERED. Respostas incompletas, divergentes ou chave pública retornada incompatível não confirmam cadastro. Perda de resposta conserva chave e idempotência; login com senha correta retoma tentativa sem contabilizar falha de rede como senha inválida.
- Conflito confirmado não libera conta concorrente. Verificação transitória de titularidade mantém estado pendente. Sessões legadas sem confirmação recebem tela restrita de recuperação (confirmar registro, sair ou orientação de suporte), sem acesso normal à economia. Dados/chaves existentes não são descartados. Compatibilidade e recuperação de legados/backups e fluxo de suporte precisam ser validados antes de distribuição (10.04/10.07/10.08); não declarar resolvida a conta residual do teste 15.
- Regra estrita é padrão do repositório; somente fixtures históricos isolados de persistência/economia local usam opt-out explícito, preservando seus objetivos sem representar política de uso do app. Nenhum opt-out configurado no AppContainer.

## 10.03 — Correção candidata Android
- ConnectivityObserver exige NET_CAPABILITY_INTERNET e NET_CAPABILITY_VALIDATED, reavalia rede padrão em callbacks, retorno ao primeiro plano e tentativa manual.
- QrCashAppRoot não compõe navegação/funcionalidades normais enquanto offline; tela exclusiva: "Você está sem internet", orientação de conexão e botão "Tentar novamente". Sessão/ViewModel e dados permanecem preservados; operações já iniciadas mantêm suas salvaguardas de confirmação/idempotência. Não confundir internet validada pelo Android com disponibilidade do backend.
- Cadastro/login também conferem conectividade antes da operação. Restrição de rede não altera economia virtual nem remove proteções contra perda de resposta. Testes físicos 09/10 da rodada anterior continuam dispensados; validação específica do novo requisito 10.03 é necessária.

## Validação e portões
Novo OnlineRegistrationPolicyTest: cinco métodos (política/tela offline e botão, pré-validação indisponível sem criação, perda de resposta/retentativa com mesmo corpo e chave, resposta incompleta/divergente, conflito e verificação transitória). Fixtures históricos deliberadamente locais marcados como tais; sem suprimir asserts. Execução CI do commit funcional: 49408025380 (in_progress); 49408012995 (in_progress). [Execução principal](https://github.com/marcelorobadell/QR-GAME-ANDROID-2/actions/runs/49408012995). **Não declarar compilação, CI, APK atualizado ou homologação física aprovados antes de evidência.**

Pendente: conferir CI e resultado de regressões; gerar/validar APK QA e realizar teste físico de duas instalações independentes no mesmo ambiente (sem desinstalar app atual, respeitar certificado) e gate sem internet na abertura, perda durante uso e reconexão. Verificar compatibilidade de legados/restauração/reconciliação em escopo apropriado. A validação de 10.02/10.03 é complementar e não reabre testes já aprovados sem impacto justificado. Não alterar backend de produção, main, assinatura release, credenciais, nem limpar conta residual por edição manual do JSON. Estado: 10.02 e 10.03 em andamento, candidato implementado e teste de concorrência real aprovado; portões Android/validação física ainda abertos. 1/12 atividades concluídas integralmente. Próxima: conferir CI antes de prosseguir, conforme orientação do proprietário.


## Atualização CI — 14/12/2026
Primeira execução 49408012995, job 152075343959: assembleDebug, assinatura e upload APK aprovados; suíte 79 executados, 78 aprovados, 1 falha (StartupMigrationAndCrashAuditTest, cold launch, ComposeTimeoutException na linha 283). O cenário histórico de onboarding não configurava explicitamente conectividade validada no Robolectric, pré-condição da nova política. Segunda execução 49408025380 também concluiu failure. Correção exclusivamente na fixture de teste, commit 746d80611a138758c173b0c361ef7d2ca542111f: configura capacidades INTERNET e VALIDATED na rede simulada e aciona retry se necessário, preservando asserts do onboarding/auth; sem relaxar o gate do aplicativo. Nova execução [49408998910](https://github.com/marcelorobadell/QR-GAME-ANDROID-2/actions/runs/49408998910) localizada na fila. Não declarar falha corrigida definitivamente até CI verde. APK da primeira execução não liberado para homologação física. 10.02/10.03 continuam em andamento.


## Resultado final CI — 14/12/2026
Run 49408998910/job 152078824852 concluído success no SHA 746d80611a138758c173b0c361ef7d2ca542111f; compilação, assinatura, testes unit/Robolectric e uploads aprovados. APK 16818200128, relatório 16817236903. Certificado SHA-256 2622c860cf193f7e45299a3834295d3a170750480b3f8af0c55506dc00540730. Não recontado XML nesta rodada. Não presumir compatibilidade de atualização com APK anterior de certificado diferente. A validação física complementar permanece aberta e será integrada ao lote 10.07–10.09. [Auditoria 10.04–10.06](25%20-%20ETAPA%2010.04%20A%2010.06%20-%20AUDITORIA%20E%20PENDENCIAS.md).
