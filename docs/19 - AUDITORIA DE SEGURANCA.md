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
