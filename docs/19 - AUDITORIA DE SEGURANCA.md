# 19 — Auditoria de segurança pré-publicação (14/12/2026)

## Estado e escopo
Baseline auditada: main, commit `233f8c9b79441277d26610400802bb1feda4ab3c` (código funcional homologado no commit `afe637e5a173e282beb4fd5748a2da74f0ed9fdc`). CI [49218348510](https://github.com/dietasmilenares/QR-GAME-ANDROID-2/actions/runs/49218348510) concluído com sucesso. Roteiro funcional QR Friends 9/9 aprovado pelo proprietário; Anotações 001 e 002 aprovadas nos cenários relatados. Esta é uma primeira rodada de análise estática, não aprovação final de segurança. Não houve correção de código, novo teste adversarial de integração comprovado por CI ou alteração de produção nesta rodada.

## Achados registrados

| ID | Prioridade preliminar | Evidência no código / risco | Próxima ação |
|---|---|---|---|
| SEC-001 | Alta | LocalEcosystemRepository.kt, importEncryptedBackup: importa saldos do snapshot e recalcula o HMAC. AES-GCM garante integridade criptográfica sob a senha, não autenticidade dos dados perante quem a conhece. | Validar consistência de saldos, eventos e ledger; explicitar que economia local não tem garantia antifraude server-side. |
| SEC-002 | Alta | LocalEcosystemRepository.kt, importEncryptedBackup e clearAccountTables; QrCashDaos.kt, insertAll com REPLACE e exclusão de indicações por owner/guest; chaves primárias/índices globais podem afetar registros de outras contas. | Testes de isolamento multi-conta, rejeição de colisões e rollback; não substituir dados alheios. |
| SEC-003 | Alta | LocalCryptoVault.kt, computeWalletIntegrityDigest: em falha do HMAC, remove chave e tenta novamente; fallback SHA-256 sem chave. | Falhar de forma segura, tratar indisponibilidade de Keystore sem revalidar saldo indevidamente; testar migração sem perder dados. |
| SEC-004 | Alta | QrFriendsApiGateway.kt, verifyAuth: HTTP 2xx + ok=true pode resultar Verified sem confirmação explícita de authenticated=true e sem correspondência obrigatória do ID. rotateKey também merece validação estrita do ID. | Validar resposta conforme contrato e adicionar mocks de respostas incompletas, divergentes e ambíguas. Preservar ambas as chaves até confirmação real. |
| SEC-005 | Média | LocalCryptoVault.kt, decryptBackupJson; AuthGateScreen e ProfileSettingsAndInfoScreens: leitura integral do arquivo e iterações KDF provenientes do envelope sem limites explícitos. | Limitar entrada, validar envelope, algoritmo, salt, IV, ciphertext e faixa de iterações antes de derivar chave; tratar falhas. |
| SEC-006 | Média | LocalCryptoVault.kt: PBKDF2-HMAC-SHA256 com 120.000 iterações. | Revisar parâmetros e desempenho em API 24+, considerar 600.000 conforme referência OWASP, versionar e preservar login/backups existentes. |
| SEC-007 | Média | AndroidManifest.xml: allowBackup=true; backup_rules.xml e data_extraction_rules.xml excluem sessão, mas não todo banco local. | Revisar Auto Backup/device transfer e compatibilidade com backup manual; impedir exportação automática de dados sem proteção apropriada. |
| SEC-008 | Média | PortableEcdsaKeyProvider e backup esquema 2: arquivo e senha permitem copiar identidade a outra instalação. | Avaliar política de múltiplas instalações, revogação, recuperação, backups obsoletos; não quebrar backup homologado. |
| SEC-009 | Média | QrCashEntities.kt, LocalReceiptEntity.accessKey e LocalEcosystemRepository.kt: chave fiscal armazenada diretamente; registro GitHub público contém IDs, chaves públicas, datas e relações. | Revisar proteção de dados fiscais, minimização, exclusão local versus remota e documentação de privacidade. |

## Cobertura dos dez blocos
Autenticação/sessões, identidade criptográfica, backup, economia, API, armazenamento local e privacidade: análise preliminar com pontos a revisar. Worker, segurança do APK e dependências/permissões: cobertura parcial. Ainda avaliar biometria e sessão, transporte HTTPS e redirects, proteção contra replay e fraude de múltiplos cadastros, revisão de permissões e componentes do manifesto mesclado, dependências transitivas, assinatura e configurações release. Não inferir testes adicionais a partir do CI existente.

## Backend e testes
- Contrato remoto: https://github.com/dietasmilenares/json/blob/main/qr-game/API.md.
- O relatório remoto selftest-report.json informa 30/30 testes em Worker v1.1.1, ambiente isolado; não constitui evidência integral da versão v1.2.0 implantada.
- Código implantado do Worker, configuração de segredos, controles efetivos de replay/rate limit e auditoria de dependências ainda não inspecionados integralmente.
- O registro público foi consultado sem alterações; não registrar IDs ou credenciais de teste neste documento.
- Na conversa foram relatadas verificações isoladas AES-GCM e SQLite, sem artefato de execução anexado ao repositório; reproduzir com testes de integração e evidência rastreável antes de encerrar achados.

## Critérios e próximos passos
Priorizar SEC-001 a SEC-004, revalidar os demais achados, implementar correções por autorização e adicionar testes negativos/regressão. Preservar arquitetura Local-First (Room sobre SQLite no aparelho também em release), economia estritamente virtual, compatibilidade de backups, applicationId e assinatura. Não modificar servidor, registros remotos ou publicar sem autorização. Não considerar segurança ou release aprovados até conclusão da auditoria, revisão de Google Play/AdMob e validação do AAB. Nenhuma alteração de código nesta atualização documental.


## 14/12/2026 — Execução do checklist mestre, etapa 01 (rodada de verificação)

Baseline inspecionada: `2338f2819999391d4eccd54422d54b9165d43fa5` em main, código executável inalterado desde afe637e5. Autorização do proprietário: executar os 17 itens originais sem corrigir código e registrar resultados na documentação técnica. Sem publicação, escrita em registros remotos ou alterações no Worker. A etapa continua aberta.

Evidência CI: [run 49294260388](https://github.com/dietasmilenares/QR-GAME-ANDROID-2/actions/runs/49294260388), job 151669363774, conclusão success; logs confirmam assembleDebug, apksigner (v2), testDebugUnitTest e BUILD SUCCESSFUL. Artefatos app-debug-apk 16753944687 e unit-test-reports 16754522208 disponíveis na consulta. O log registra chave debug descartável de CI: não garante atualização sobre uma instalação com certificado diferente. O número 61/61 é histórico, não foi recontado neste run. Não houve disparo de workflow novo nesta rodada de análise. Sem SDK/emulador/Gradle/ADB locais disponíveis. Experimentos Python isolados em memória (SQLite e primitivas criptográficas) são reproduções de mecanismos, não execução do APK nem testes ponta a ponta. Nenhuma credencial ou dado real foi utilizado.

| Nº | Item original | Status | Evidência / observação |
|---|---|---|---|
| 01.01 | SEC-001 — Corrigir a validação da integridade dos saldos restaurados por backup. | REPROVADO | LocalEcosystemRepository.kt 2438–2550: saldos do snapshot recebem HMAC novo; não há reconstrução do ledger antes do crédito. Experimento AES-GCM isolado confirma que a autenticação do envelope não garante legitimidade econômica. |
| 01.02 | SEC-002 — Garantir o isolamento dos registros entre contas. | REPROVADO | QrCashDaos.kt: REPLACE e deleteRelatedToAccount; QrCashEntities.kt: índices únicos globais; repositório 2669–2746. SQLite em memória reproduziu remoção de registro de outra conta por colisão e exclusão de indicação relacionada. |
| 01.03 | SEC-003 — Corrigir o fallback inseguro do HMAC. | REPROVADO | LocalCryptoVault.kt 177–232: recriação de chave em falha e fallback SHA-256 não autenticado. |
| 01.04 | SEC-004 — Reforçar a validação da autenticação remota. | REPROVADO | QrFriendsApiGateway.kt 600–687: verifyAuth não exige authenticated=true nem ID explícito correspondente; rotateKey também não exige ID correspondente. Evidência estática, sem resposta forjada em produção. |
| 01.05 | SEC-005 — Limitar tamanho, formato e parâmetros criptográficos dos arquivos de backup. | REPROVADO | LocalCryptoVault.kt 291–335, AuthGateScreen.kt 120–123, ProfileSettingsAndInfoScreens.kt 164–167: readText integral e iterações KDF do envelope sem limite explícito. |
| 01.06 | SEC-006 — Revisar os parâmetros PBKDF2 e preservar a compatibilidade. | REPROVADO | LocalCryptoVault.kt 345: 120.000 iterações; referência OWASP recomenda 600.000 para PBKDF2-HMAC-SHA256 (https://cheatsheetseries.owasp.org/cheatsheets/Password_Storage_Cheat_Sheet.html). Experimento isolado no host: 24,8 ms vs 122,3 ms (uma medição cada; não representa Android). Não demonstra quebra de senha; política de endurecimento não atendida. |
| 01.07 | SEC-007 — Revisar e proteger o backup automático do Android. | REPROVADO | Manifesto allowBackup=true, regras XML excluem sessão mas não banco; risco de transferência sem envelope manual protegido. |
| 01.08 | SEC-008 — Avaliar replicação, recuperação e revogação da identidade criptográfica. | REPROVADO | PortableEcdsaKeyProvider.kt 54–124 e snapshot v2: portabilidade permite cópia da identidade; experimento ECDSA com chave sintética duplicada confirmou identidade de assinatura. Não é falha do AES-GCM; risco de desenho não tratado para release. |
| 01.09 | SEC-009 — Reforçar a proteção e privacidade dos dados. | REPROVADO | QrCashEntities.kt 69–74 guarda accessKey diretamente; schema público qr-game/schema.json contém IDs, chaves públicas e vínculos. Proteção/minimização e exclusão não encerradas; não se afirma vazamento efetivo. |
| 01.10 | Auditar autenticação local, biometria e gerenciamento de sessões. | VALIDAÇÃO FÍSICA NECESSÁRIA | LocalAuthStore.kt, QrCashViewModel.kt, BiometricUnlockHelper.kt, MainActivity.kt inspecionados. Hardware biométrico, cancelamento e bloqueio após retorno ao app precisam de comprovação física; confirmar permissões no manifesto mesclado. |
| 01.11 | Auditar o Cloudflare Worker v1.2.0. | PENDENTE | API.md e selftest-report.json consultados; 30/30 referem-se ao v1.1.1 isolado, não ao código implantado v1.2.0. Fonte/configuração do Worker não disponível nesta sessão. |
| 01.12 | Auditar comunicação HTTPS, proteção contra replay e cadastros abusivos. | PENDENTE | QrFriendsApiGateway.kt 45–78 exige HTTPS e define timeouts; redirects não explicitamente desativados. QRGAME-V1 e contrato consultados; replay/rate limit em v1.2.0 e vínculo de cabeçalhos ainda não demonstrados. |
| 01.13 | Auditar dependências, permissões e exposição de informações sensíveis. | PENDENTE | Gradle, catálogo, manifesto e workflow revisados; faltam grafo transitivo resolvido, análise de advisories, manifesto mesclado e inspeção de artefato. Release sem minificação; não implica vulnerabilidade por si só. |
| 01.14 | Executar testes específicos de segurança e regressão. | PENDENTE | CI da baseline passou; experimentos isolados executados, faltam testes adversariais de integração Android e Worker e regressão após correções. |
| 01.15 | Validar a preservação das funcionalidades anteriormente homologadas. | APROVADO | Comparação afe637e5..2338f281: somente documentação; CI atual verde e homologação histórica QR Friends 9/9. Aprovação limitada à preservação da baseline, sem alegação de novo teste físico. |
| 01.16 | Validar GitHub Actions e documentar as correções. | PENDENTE | CI validado nos logs; esta rodada registra achados, não correções, ainda não autorizadas. Encerrar após correções e CI correspondente. |
| 01.17 | Homologar e encerrar a etapa de segurança. | REPROVADO | Critério de encerramento não atendido; nove achados abertos, testes complementares pendentes. |

Consolidado: 17 itens avaliados, 11 com veredito conclusivo nesta rodada (1 aprovado e 10 reprovados, incluindo a decisão de não homologar); 5 pendentes e 1 com validação física necessária. Não equivale a 17 testes dinâmicos executados. Risco residual alto para publicação; sem evidência de exploração efetiva. A classificação média/alta de SEC-001–009 mantém a priorização preliminar do registro anterior.

### Recomendações e riscos de regressão (sem autorização de implementação)

- SEC-001 (alta): reconciliar saldos/eventos/ledger e limites, rejeitar inconsistências; não prometer antifraude absoluto em economia Local-First. Risco: incompatibilidade com backups antigos, ajustes de saldo ou migrações.
- SEC-002 (alta): verificar titularidade e colisões, usar restrições por conta e rollback, testar relações compartilhadas; risco: perda de vínculos legítimos e migração de índices.
- SEC-003 (alta): falhar de forma segura quando Keystore indisponível; recuperação/migração autenticada explícita. Risco: bloquear carteiras legítimas legadas.
- SEC-004 (alta): validar resposta explícita, ID esperado e confirmação da nova chave antes de apagar a antiga; testes mocks negativos. Risco: incompatibilidade com respostas legadas, rotação pendente.
- SEC-005 (média): limitar bytes, KDF, salt/IV/ciphertext e validar envelope antes de processar; risco: rejeitar backups legítimos grandes/antigos.
- SEC-006 (média): versionar KDF, migrar gradualmente preservando verificação legada; medir API 24–36. Risco: latência de login/restauração e incompatibilidade.
- SEC-007 (média): excluir dados sensíveis de Auto Backup/device transfer ou desativá-lo conforme decisão; preservar SAF manual. Risco: perda de recuperação automática previamente esperada.
- SEC-008 (média): definir política de múltiplas instalações, revogação e credencial de recuperação separada, testar backup obsoleto; risco: quebra de portabilidade homologada.
- SEC-009 (média): minimizar/proteger chaves fiscais, revisar exposição pública e ciclo de exclusão; risco: duplicidade fiscal, incompatibilidade com registro remoto e migrações.
- Cobertura complementar: redirects, vínculo de autenticação e idempotência, fraude multi-conta, dependências transitivas e release. Não tratar ausência de evidência como segurança comprovada.

### Próximo teste físico, item 01.10

Em dispositivo Android com biometria cadastrada e instalação existente de teste, sem criar registro remoto, configurar bloqueio automático de 1 minuto, habilitar biometria e autenticar com senha. Colocar app em segundo plano por mais de 1 minuto, voltar e confirmar tela bloqueada sem acesso a conteúdo protegido; cancelar biometria e confirmar que permanece bloqueado; tentar biometria válida e confirmar desbloqueio somente após êxito; bloquear novamente, usar senha incorreta até limite de 5 tentativas e verificar bloqueio de 60 segundos e recuperação após prazo com senha correta. Não enviar senhas/biometria. Não desinstalar, restaurar backup ou rotacionar chave. Aprovação exige todos os resultados previstos; se biometria indisponível, registrar hardware/API e manter parte física pendente. Nenhum outro teste físico será solicitado antes do retorno deste.

**Etapa 01 NÃO HOMOLOGADA.** Aguardar resultado físico 01.10 e autorização específica para correções; não avançar para etapa 02. Registro documental autorizado expressamente pelo proprietário no protocolo de execução de 14/12/2026.
