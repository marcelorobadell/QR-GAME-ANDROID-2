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


## 14/12/2026 — Revalidação complementar dos mesmos 17 itens

Baseline examinada: `7c21b46044cb6f6e75888c32971e61ba0a7be48f`. Comparação com `2338f2819999391d4eccd54422d54b9165d43fa5`: apenas os dois documentos de continuidade e auditoria foram alterados. Nenhuma correção ou funcionalidade foi implementada nesta rodada. O resultado abaixo prevalece sobre a classificação anterior do item 01.10; os demais itens mantêm o estado registrado.

### Evidências efetivamente verificadas
- [CI 49303197520](https://github.com/dietasmilenares/QR-GAME-ANDROID-2/actions/runs/49303197520), job 151700688281: assembleDebug e testDebugUnitTest concluídos com sucesso; assinatura APK v2 validada no log. CI utilizou chave debug descartável; não instalar por cima de instalação existente sem verificar certificado. Não foi disparada nova execução nesta rodada.
- Artefato Gradle unit-test-reports 16758949251 baixado e HTML index.html inspecionado: **64 testes, 0 falhas, 0 ignorados, 10 suítes**; QrFriendsIntegrationTest: 27/27. O número 61/61 é histórico. Casos cobrem backup, integridade HMAC em condições normais, migrações, autenticação local, rotação com timeout, eventos duplicados, consistência de titularidade, atomicidade e verificação de segredos no código. Isso não comprova todos os cenários adversariais ainda pendentes.
- Artefato app-debug-apk 16759719839 baixado e extraído: APK 23.210.333 bytes, SHA-256 `a374b7473acb0b9265c99c19048473099bfd08a51d2cd4648b54ef53da471bde`. Inspeção do manifesto binário mesclado: minSdk 24, targetSdk 36, debuggable=true (esperado em debug), allowBackup=true; permissões INTERNET, ACCESS_NETWORK_STATE, VIBRATE, CAMERA e permissão interna DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION. Sem USE_BIOMETRIC ou USE_FINGERPRINT. MainActivity exportada; atividades de tooling e outros componentes de bibliotecas presentes; não extrapolar para release. Inspeção limitada de 12 DEX e assets/res/raw: nenhuma ocorrência dos padrões testados de PAT GitHub, chave privada PEM, Google API key ou AWS access key; nenhum arquivo com extensões jks/keystore/pem/p12/pfx ou .env encontrado. Não é garantia de ausência de todos os segredos, nem substitui SBOM/grafo transitivo e auditoria do release.
- Experimentos efetivamente executados no host, sem APK, com dados sintéticos em memória: SQLite 3.46.1 reproduziu perda de registro alheio em índice único global com REPLACE e exclusão de relação compartilhada (01.02); AES-GCM autenticou dois snapshots sintéticos distintos sob a mesma senha sem verificar ledger (01.01); cópia de chave ECDSA P-256 sintética assinou mensagem verificada pela mesma chave pública (01.08). PBKDF2-HMAC-SHA256, mediana de 3 medições no host: 120.000 iterações 25,32 ms; 600.000 iterações 138,39 ms (01.06). Não extrapolar tempos a Android, nem tratar reproduções isoladas como exploração do app. Referência OWASP atual consultada: https://cheatsheetseries.owasp.org/cheatsheets/Password_Storage_Cheat_Sheet.html.
- Ambiente verificado: Java e Python disponíveis; Gradle, SDK Android, ADB, emulator e sdkmanager indisponíveis localmente. Fonte/configuração efetiva do Worker v1.2.0 continua indisponível. Sem execução de chamadas mutantes a produção.

### ACH-01.10 — Permissão biométrica ausente (achado adicional dentro do item original 01.10, sem acrescentar teste)
- Criticidade preliminar: média (disponibilidade da autenticação opcional, não evidência de bypass).
- Localização: `app/src/main/AndroidManifest.xml` linhas 5–8; `BiometricUnlockHelper.kt` linhas 19–27 e 66–82. O código usa BiometricManager e BiometricPrompt.authenticate, mas a permissão USE_BIOMETRIC exigida pelo SDK está ausente tanto no manifesto fonte quanto no APK debug efetivamente compilado. Referência oficial: https://developer.android.com/reference/android/hardware/biometrics/BiometricPrompt.
- Impacto: indisponibilidade ou erro da autenticação biométrica; não há evidência de acesso indevido. O fallback de senha precisa ser preservado.
- Recomendação: declarar a permissão apropriada à API suportada, revisar disponibilidade e fallback; inspecionar manifesto compilado e testar autenticação, cancelamento, falha, bloqueio automático e senha. Riscos de regressão: diferenças de API/hardware, comportamento de sessão e fallback; testar API 24–36 sem quebrar login local.
- Status do item 01.10 passa de VALIDAÇÃO FÍSICA NECESSÁRIA para REPROVADO por inconsistência comprovada. O procedimento físico já registrado permanece obrigatório após correção autorizada e disponibilização de build compatível. Não pedir ao proprietário que repita agora teste já reprovado pela configuração.
- Item 01.13 permanece PENDENTE: APK e manifesto debug parcialmente auditados, sem grafo transitivo resolvido/advisories e sem manifesto release. Item 01.14 permanece PENDENTE: CI e reproduções comprovadas, mas não houve suíte nova adversarial de integração. Item 01.16 permanece PENDENTE: CI validado e resultados documentados, correções ainda não autorizadas.

### Consolidado atualizado
17 itens avaliados; 12 com veredito conclusivo (1 aprovado: 01.15; 11 reprovados: 01.01–01.10 e 01.17); 5 pendentes: 01.11–01.14 e 01.16; 0 classificados exclusivamente como validação física necessária neste momento. O item 01.10 exige reteste físico após correção. São 10 achados técnicos registrados, sendo 4 de prioridade alta e 6 de média (priorização preliminar), sem somar o encerramento reprovado como vulnerabilidade. Não equivalem a 17 testes dinâmicos concluídos. Etapa 01 NÃO HOMOLOGADA, risco residual alto. Aguardar autorização específica de correções; não avançar para etapa 02. Documentação atualizada conforme protocolo, preservando histórico.


## 14/12/2026 — Implementação autorizada das correções em branch isolada

Branch `qa/security-hardening-20261214`, [PR #1](https://github.com/dietasmilenares/QR-GAME-ANDROID-2/pull/1), rascunho; base main `61648a8eae8a071d4a263c7186346ae71f283c65`. Código candidato `c584e11f8d0d0108478adb1b114d5ecd291b295a`. Autorização do proprietário: corrigir os itens reprovados da etapa 01. A main e a infraestrutura de produção não foram alteradas. Sem merge ou publicação. Histórico anterior permanece válido para main.

| Item original | Implementação candidata | Situação |
|---|---|---|
| 01.01 / SEC-001 | Reconciliar totais e cadeia de transições do ledger desde zero, rejeitar duplicidades e verificar correspondência de notas, conversões, anúncios e titularidade de eventos. Recusar antes de alterações no banco; bloquear operações com carteira sem HMAC válido. | Aplicado em branch; requer CI e teste de backup legado. Consistência interna não autentica economicamente um ledger integralmente fabricado em ambiente local. |
| 01.02 / SEC-002 | INSERT ABORT nas coleções restauradas com chaves globais, atualização da conta sem REPLACE, verificações de titularidade e alias, exclusão de indicações por proprietário, rollback transacional; chave portátil instalada depois das operações SQL. | Aplicado em branch; regressão de colisão incluída. |
| 01.03 / SEC-003 | Removida recuperação HMAC por exclusão da chave e fallback SHA sem segredo. Verificação falha de modo fechado, mutações e exportação exigem carteira autenticada. | Aplicado em branch; teste de indisponibilidade do provedor incluído. Carteiras legadas sem HMAC válido exigem recuperação explícita, sem reassinar cegamente. |
| 01.04 / SEC-004 | Exigir authenticated booleano verdadeiro e ID exato, rotated booleano e ID exato; sync exige ID exato. Redirecionamento HTTP automático desativado. | Aplicado em branch; mocks negativos incluídos. |
| 01.05 / SEC-005 | Envelope até 16 MiB, payload até 11 MiB, leitura limitada, salt de 16 bytes, IV de 12 bytes, tag GCM, KDF e SHA validados antes de derivação. | Aplicado em branch; testes negativos incluídos. Limites escolhidos tecnicamente, validar backups grandes legítimos. |
| 01.06 / SEC-006 | 600.000 iterações em novos hashes/backups; aceitar 120.000–600.000 em legado, atualização do hash após autenticação correta, limites de salt/hash. | Aplicado em branch; teste de senha legada incluído; medir em Android API 24–36. |
| 01.07 / SEC-007 | allowBackup=false, exclusão de domínios em backup/transferência, cleartext desabilitado; backup manual permanece. | Aplicado em branch; validar manifesto mesclado e transferência. |
| 01.08 / SEC-008 | Restringir alias à conta; impedir substituição de identidade divergente na instalação que já conhece chave pública; exigir 12 caracteres em backup portátil; aviso explícito sobre cópias e rotação. | Mitigação parcial. Portabilidade homologada foi preservada deliberadamente. Revogação entre instalações e restauração de backup obsoleto em novo dispositivo dependem da validação efetiva do Worker; não é possível impedir cópia da mesma identidade enquanto a portabilidade offline for requisito. |
| 01.09 / SEC-009 | Criptografar chave fiscal AES-GCM em repouso em novos registros e migrar registros legados válidos quando a conta é observada; conferir hash ao revelar; backup manual exporta o conteúdo sob envelope criptografado. | Mitigação parcial. Registro remoto público, retenção/exclusão e revisão do Worker ainda precisam de decisão e validação. Não modificar registros reais. |
| 01.10 | Declarar USE_BIOMETRIC/USE_FINGERPRINT compatível, exigir biometria habilitada e ausência de lockout para callback de sucesso. | Aplicado em branch; reteste físico após build compatível. |
| 01.17 | Homologação final. | Não homologado: depende dos 17 itens. |

Cinco novos métodos de teste em SecurityHardeningTest.kt (HMAC sem fallback; limites KDF/envelope; compatibilidade de senha legada; autenticação remota incompleta/divergente; restauração inconsistente e colisão entre contas com preservação do registro e roundtrip). Ajuste no teste existente da expectativa de 120.000 para 600.000 iterações. Nenhum teste anterior removido. CI do PR solicitado por abertura/atualização, verificar run do SHA candidato; não declarar testes novos aprovados sem logs e relatório do artefato. O 64/64 anterior é da baseline, não deste candidato.

Riscos: rejeição de backups historicamente inconsistentes; desempenho do KDF em Android antigo; perda de capacidade de leitura de chave fiscal se Keystore inacessível; migração deve preservar dados, sem reset/desinstalação; restauração manual permanece. Chave de assinatura/applicationId e economia virtual não alterados. Itens 01.11–01.14 e 01.16 ainda abertos. Sem autorização para tocar produção, alterar Worker ou revogar credenciais de usuários reais. Etapa 01 NÃO HOMOLOGADA. Não avançar para etapa 02.


## 14/12/2026 — Validação automatizada do candidato e autorização de continuidade

Autorização expressa do proprietário: aplicar todas as correções necessárias até preparação para homologação do AAB e envio à Play Store, condicionada à documentação de absolutamente todas as alterações no repositório remoto. Não equivale a autorização para publicar, mudar produção ou revogar identidades reais. Preservar assinatura, dados e funcionalidades.

Candidato `309ea84a1c36e0c2e2dca68eee81247d4e87d400` (branch `qa/security-hardening-20261214`, PR #1). CI [49311619615](https://github.com/dietasmilenares/QR-GAME-ANDROID-2/actions/runs/49311619615) concluído com sucesso; job 151730425270. Relatório HTML original do Gradle baixado (artefato 16764431739): **69 testes, 0 falhas, 0 ignorados, 11 suítes**, incluindo 5/5 de SecurityHardeningTest. APK debug (artefato 16765650393) extraído, tamanho 23.226.949 bytes, SHA-256 `5e387c8e9e4edd0460c9d92b73c9d8cc3a10f9fb644d4f76d11afe5cdfd709cd`. Assinatura v2 validada no CI; certificado SHA-256 `d8c4b031f913a15289ba50223723052ea26a20bbae347792643bd4efa22d65ef`. **Chave debug descartável de CI** (aviso explícito no log): não garante atualização da instalação existente; não recomendar desinstalação nem perda de dados. A assinatura/configuração do código não foi alterada. Main continua em 61648a8. Não houve merge.

Correções 01.01–01.07 e 01.10 compiladas e suíte automatizada verde; não declarar homologação integral dos itens só pelo CI. Reteste físico de biometria, proteção de backup e compatibilidade com dados existentes continuam necessários. 01.08 e 01.09 permanecem parcialmente mitigados; 01.11–01.14 e 01.16 ainda exigem revisão complementar. 01.17 não homologado. Próximo trabalho: tratar pendências de segurança e assinatura compatível, depois demais requisitos de conformidade e release sob autorização registrada. Nenhum AAB release gerado nesta rodada.

## Estado atualizado QA — 14/12/2026
Tabelas anteriores são histórico. Referência e371f69b32ec6835585cae679867207099df88df, run [49334282873](https://github.com/dietasmilenares/QR-GAME-ANDROID-2/actions/runs/49334282873) e job 151811669035 confirmam sucesso suíte, build e assinatura; artefatos 16781081365 e 16778928194. Teste de isolamento de exclusão adicional em SecurityHardeningTest.kt:128. Relatório original posteriormente recuperado: 70/70 aprovados, incluindo seis SecurityHardeningTest; não equivale à homologação dos 17 itens. 01.01–07 corrigidos e CI verde; 01.08/09 mitigação parcial; 01.10 corrigido no manifesto, biometria física sem comprovação; 01.11–14/16 parcialmente abertos; 01.15 aprovado na baseline, analisar impacto; 01.17 não homologado. 02.02 exclusão integral reprovada, não repetir antes de correção remota. [Estado atual e rastreabilidade](20%20-%20ESTADO%20ATUAL%20E%20RASTREABILIDADE.md).

## Relatório original recuperado — 14/12/2026
[Run 49334282873](https://github.com/dietasmilenares/QR-GAME-ANDROID-2/actions/runs/49334282873), código e371f69b32ec6835585cae679867207099df88df, job 151811669035, [artefato 16781081365](https://github.com/dietasmilenares/QR-GAME-ANDROID-2/actions/runs/49334282873/artifacts/16781081365). ZIP original baixado e SHA-256 conferido com digest da API: 59c028bdad1a35a24465b1e4823c2f0018d961abc73650f67ef6341bb8e050e6. Gradle 9.3.1, tarefa :app:testDebugUnitTest. Índice geral e cada uma das 70 linhas individuais verificados: **70 aprovados, 0 falhas, 0 ignorados**, 11 suítes. Nenhum teste novo executado.

| Suíte | Aprovados |
|---|---:|
| AdMobAndRewardsStoreTest | 4 |
| EconomyGamificationAndFriendsTest | 4 |
| EconomyMathTest | 6 |
| ExampleRobolectricTest | 1 |
| ExampleUnitTest | 1 |
| LocalFirstArchitectureTest | 7 |
| NfeQrParserAndFiscalScanTest | 4 |
| QrFriendsIntegrationTest | 27 |
| QrXpAndTechFoundationTest | 5 |
| SecurityHardeningTest | 6 |
| StartupMigrationAndCrashAuditTest | 5 |
| **Total** | **70** |

Os seis casos de SecurityHardeningTest, todos APROVADO — VÁLIDO para o código e371f69 e ambiente CI:
- backupRejectsUnbalancedLedgerAndCrossAccountCollisionWithoutOverwrite
- hmacFailureNeverFallsBackOrDeletesKey
- invalidBackupKdfAndOversizedInputRejected
- legacyPasswordKdfStillVerifies
- localAccountDeletionRemovesOwnedRecordsAndKeysWithoutTouchingOtherAccount
- remoteAuthenticationRequiresExplicitBooleanAndMatchingId

Cobertura adicional verificada no relatório: 27 casos QR Friends abrangem IDs, assinaturas, clock skew, registro, sync, idempotência, rotação, migração, backup legado e portátil, compatibilidade API 24 simulada, UI, busca de segredos, recompensas, falhas de paginação e de transação. Startup cobre inicialização, migração, persistência de cadastro/login/scan/conversão/loja, sessão/autolock e overflow; demais suítes cobrem matemática, cofre, parsing estrutural, configuração econômica e Ads staging. Cada resultado pertence à suíte automatizada; não equivale a teste em dispositivo físico, rede real, SDK Ads real ou Worker implantado. Os 17 itens da revisão de segurança não são os 70 métodos do Gradle. Exclusão local automatizada aprovada não altera reprovação histórica de exclusão integral 02.02. Não repetir suíte pela mudança exclusivamente documental; revalidar somente mediante impacto comprovado ou exigência formal.

## Evidência complementar do Worker — 14/12/2026
ZIP original QR-Game-Cloudflare-Worker-v1.3.0.zip recebido e conferido: worker.js, API.md, ANDROID_INTEGRATION.md, TEST_PLAN.md, REPORT.md. O relatório identifica v1.2.0 como implantada na data da consulta e descreve configuração; fonte v1.3.0 candidata confirma novo endpoint e impedimentos já auditados. Testes T01–T20: NÃO EXECUTADOS (0/20 executados, sem aprovações nem reprovações). Não inclui fonte v1.2.0, arquivo Wrangler ou comprovação atual independente de deploy/REGISTRY_PATH efetivo. Consulta pública GET / indisponível. Não solicitar novamente estes cinco arquivos nem testes repetidos. Naquela etapa faltava a fonte v1.2.0, recebida e confrontada posteriormente conforme registro abaixo. Ver inventário, hashes e análise no documento de auditoria do Worker. Nenhum código ou infraestrutura alterado.

## Fonte v1.2.0 recebida e confrontada — 14/12/2026
O proprietário forneceu o worker.js integral da versão que identifica como implantada (qr-game-api, v1.2.0, schema 2), mais os nomes dos bindings e caminho padrão. Confronto estático concluído; não solicitar novamente os arquivos Worker. REPORT.md e código concordam quanto à versão, escopo e ausência de exclusão remota. Achados W12-01–08 registrados em [auditoria do Worker](publicacao/AUDITORIA-WORKER-1.3.0.md): health em envelope versus raiz no Android, idempotência somente no cadastro e lacunas de cache, replay/rate limit, concorrência, limites de corpo, paginação e privacidade. 01.11 auditado estaticamente com achados abertos; 01.12 parcialmente protegido, não homologado. 02.02 continua reprovado integral; v1.3.0 candidata com 0/20 testes executados. Nenhum novo teste. Configuração efetiva e deployment não verificados independentemente; valores secretos não necessários. A documentação descreve o estado conhecido e as limitações; não equivale a certificação de segurança nem autorização de deploy.
