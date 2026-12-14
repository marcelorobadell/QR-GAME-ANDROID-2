# 09 — Segurança, Cofre Local e LGPD

## 1. Controles Implementados na Arquitetura Local-First (`app/`)
1. **Autenticação Local Obrigatória (`AuthGateScreen` + `AppRouteGatePolicy`):**
   - Todas as rotas principais e secundárias (exceto `splash`, `onboarding`, `auth`, `terms`, `privacy` e `support`) exigem conta local ativa e sessão desbloqueada (`LocalAuthSession.isReadyAndUnlocked`).
   - Navegação direta por deep link ou recomposição para rotas autenticadas redireciona imediatamente para `"auth"`.
2. **Derivação de Senha (`LocalCryptoVault.hashPassword` / `verifyPassword`):**
   - `PBKDF2WithHmacSHA256`, `600.000` iterações para novos hashes/backups (legado `120.000`–`600.000`), salt aleatório de `16` bytes (`SecureRandom`) por conta e comparação em tempo constante (`MessageDigest.isEqual`).
3. **Android Keystore (`AndroidKeyStoreSecretKeyProvider`, `PortableEcdsaKeyProvider` & provedor ECDSA legado):**
   - Chave simétrica `AES-256-GCM` (`qr_cash_local_vault_aes_v1`) para cifragem local de campos sensíveis (`accessKeyEncrypted` nas notas fiscais).
   - Chave `HmacSHA256` (`qr_cash_wallet_integrity_hmac_v1`) para assinatura de integridade dos saldos (`integrityDigest` na tabela `local_wallets`), verificada a cada leitura reativa no `LocalEcosystemRepository`.
   - Par ECDSA P-256 por conta gerado por JCA no provedor portátil, armazenado em `noBackupFilesDir` com AES-GCM e chave de envelopamento não exportável no Android Keystore. Provedor legado ECDSA permanece utilizável até rotação autenticada. Não atribuir ao material ECDSA portátil a garantia de não exportabilidade de hardware.
   - A chave pública é exportada no formato **SEC1 não comprimido (`65` bytes `0x04 || X(32) || Y(32)`)** codificado em **Base64URL sem padding (`87` caracteres)**; assinaturas ASN.1 DER são convertidas estritamente para **IEEE P1363 `r || s` (`64` bytes)** em **Base64URL sem padding (`86` caracteres)**.
   - **Rotação Resiliente de Chave (`rotateRemoteKey`):** Antes de disparar `POST /v1/auth/rotate-key`, o app persiste no Room (`local_accounts` v4) os metadados da chave pendente (`pendingRotationKeyAlias`, `pendingRotationPublicKeyBase64`, `pendingRotationIdempotencyKey`). Em falhas de rede ou respostas inconclusivas, **ambas as chaves são preservadas** e reconciliadas automaticamente via `POST /v1/auth/verify` ao reabrir o app ou recuperar rede; a chave antiga só é removida do provedor local depois da confirmação remota e persistência local concluída.
4. **Proteção Contra Força Bruta & Bloqueio Automático (`LocalAuthStore`):**
   - Após `5` tentativas inválidas de senha (`EconomyRulesConfig.AUTH_MAX_FAILED_ATTEMPTS`), aplica bloqueio temporário de `60s` (`lockoutUntilEpochMs`).
   - Monitoramento de ciclo de vida (`ON_RESUME` / `ON_STOP`) em `MainActivity` aplicando bloqueio automático configurável pelo usuário (`0 = Desativado`, `1 min`, `5 min`, `15 min`).
   - Desbloqueio opcional via `BiometricPrompt` (`BiometricUnlockHelper`) apenas para sessão já existente, nunca substituindo o cadastro por senha.
5. **Backups Criptografados Portáteis (`EncryptedBackupEnvelope`):**
   - Exportação e restauração via Storage Access Framework (`CreateDocument` / `OpenDocument`) com cifragem `AES-256-GCM` derivada via `PBKDF2WithHmacSHA256` da senha escolhida pelo usuário e verificação de `payloadSha256`.
   - Zero permissões amplas de armazenamento.
   - **Recuperação de identidade:** snapshot esquema 2 inclui chave portátil e eventos de indicação dentro do envelope cifrado; senha mínima de 12 caracteres para backup integral. A importação valida o par e a chave pública correspondente, rejeita conflito de identidade ou rotação pendente. Backup legado sem chave válida resulta em `KEY_LOST` quando não existe chave local correspondente.
6. **Prevenção de Duplicidade, Integridade de Eventos & Payload Mínimo LGPD:**
   - Unicidade local no Room por `UNIQUE(accountId, accessKeyHash)` em `local_receipts`, `UNIQUE(accountId, idempotencyKey)` em `local_ledger`/`local_conversions`, `UNIQUE(accountId, adNetworkTxId)` em `local_ad_rewards` e `UNIQUE(accountId, eventId)` em `local_referral_events`.
   - **Validação Estrita de Eventos `referral.created`:** Rejeita sem creditar nem marcar como processados eventos sem `event_id`, sem `role` explícito (`"referrer"` | `"referee"`), com tipo inválido, autoindicação ou titularidade incompatível com a conta autenticada; o crédito, registro em `local_ledger`, recomputação do HMAC da carteira e persistência do evento executam em uma única `@Transaction` atômica (rollback integral em caso de falha SQLite).
   - **Payload mínimo LGPD na integração QR Friends:** O app envia à `qr-game-api` apenas `id`, `public_key`, `referred_by` opcional e cabeçalhos `QRGAME-V1` (`X-QR-Id`, `X-QR-Timestamp`, `X-QR-Nonce`, `X-QR-Signature`). Nunca transmite senha, e-mail, displayName, saldo, notas fiscais ou chave privada.
   - Zero PATs do GitHub (`GITHUB_TOKEN`), `SELFTEST_KEY`, `APP_KEY` ou chaves privadas estáticas incorporadas no APK.
7. **Conformidade LGPD & Exclusão Definitiva:**
   - Exclusão imediata e definitiva de todos os dados locais da conta ativa em `SecurityScreen` (`deleteActiveAccountLocally()`) + limpeza de sessão em `LocalAuthStore` e exclusão dos aliases ECDSA locais pelo provedor (não equivale a remoção do registro remoto).

## 2. Limitações Locais Comunicadas com Transparência
- Salvaguardas locais (HMAC, AES-GCM, Room `@Transaction`) oferecem proteção consistente contra erros, falhas de aplicativo e edição casual do SQLite, **mas não equivalem a segurança server-side** contra engenharia reversa ou alteração de memória em dispositivos com *root*.
- A unicidade de notas fiscais e a validação estrutural da NFC-e ocorrem **no dispositivo atual** — sem consulta oficial à SEFAZ e sem bloqueio entre aparelhos diferentes.
- No sistema **QR Friends**, a criação de vínculo e unicidade de IDs é validada criptograficamente pelo Worker `qr-game-api` + registro público no GitHub; porém, **sem o backup portátil criptografado**, a reinstalação ou perda do aparelho apaga carteira/notas locais, e backups antigos sem chave privada não recuperam uma identidade perdida.

## 3. Riscos residuais e revisão pré-publicação

- Arquivo de backup e senha juntos constituem credencial copiável. Não há exclusividade por dispositivo nem revogação automática após restauração. Rotacionar a chave invalida backups anteriores para autenticação; exportar novamente.
- Homologação de 13/12/2026 comprova recuperação e ausência de crédito duplicado no cenário relatado, não resistência a adulteração deliberada, cópias simultâneas, rollback de backup ou perda de chave em todas as versões Android.
- Revisar atomicidade entre cofre e Room, conflitos de importação, confirmação remota da chave, KDF, limites de entrada, backup antigo, senha incorreta, privacidade do registro público, exclusão de dados e política de recuperação antes da liberação. Não armazenar credenciais de teste ou chaves privadas nesta documentação.

## 4. Localização da rotação (Anotação 001, 14/12/2026)

A ação manual está em Configurações → Segurança, com confirmação explícita e orientação para exportar novo backup após sucesso. QR Friends conserva apenas ações de registro/sincronização e informações de estado. A lógica de rotação e seu feedback permanecem no mesmo ViewModel/repositório; não houve mudança no Worker.

Commit de código `afe637e5a173e282beb4fd5748a2da74f0ed9fdc`; [CI 49211875682](https://github.com/dietasmilenares/QR-GAME-ANDROID-2/actions/runs/49211875682) concluído com sucesso (APK debug, verificação de assinatura e testes unitários/Robolectric); aprovação física da nova localização relatada pelo proprietário em 14/12/2026. A aprovação refere-se à interface solicitada, não substitui revisão de segurança ou testes adicionais de recuperação e revogação.

## 5. Auditoria pré-publicação (14/12/2026)

A análise estática identificou limitações adicionais nos controles descritos acima, especialmente fallback sem chave do HMAC, confiança no conteúdo do backup, isolamento multi-conta e validação de respostas de autenticação. Consultar [19 — Auditoria de Segurança](19%20-%20AUDITORIA%20DE%20SEGURANCA.md) como registro atual de achados abertos. Não presumir que os controles documentados já mitigam esses riscos.

## Estado vigente QA
Achados anteriores são históricos. LocalCryptoVault remove fallback HMAC e limita KDF/envelope (16 MiB; payload 11 MiB); LocalBackupSnapshot.hasConsistentEconomy e importação validam consistência e isolamento. Manifesto allowBackup=false, cleartext=false, USE_BIOMETRIC e USE_FINGERPRINT maxSdk 27. Gateway exige booleanos e ID exato. Chave fiscal cifrada em repouso; portabilidade/revogação e privacidade remota parcialmente mitigadas. Exclusão integral reprovada. CI verde não comprova segurança integral. [Estado atual e rastreabilidade](20%20-%20ESTADO%20ATUAL%20E%20RASTREABILIDADE.md).

## Fonte v1.2.0 recebida e confrontada — 14/12/2026
O proprietário forneceu o worker.js integral da versão que identifica como implantada (qr-game-api, v1.2.0, schema 2), mais os nomes dos bindings e caminho padrão. Confronto estático concluído; não solicitar novamente os arquivos Worker. REPORT.md e código concordam quanto à versão, escopo e ausência de exclusão remota. Achados W12-01–08 registrados em [auditoria do Worker](publicacao/AUDITORIA-WORKER-1.3.0.md): health em envelope versus raiz no Android, idempotência somente no cadastro e lacunas de cache, replay/rate limit, concorrência, limites de corpo, paginação e privacidade. 01.11 auditado estaticamente com achados abertos; 01.12 parcialmente protegido, não homologado. 02.02 continua reprovado integral; v1.3.0 candidata com 0/20 testes executados. Nenhum novo teste. Configuração efetiva e deployment não verificados independentemente; valores secretos não necessários. A documentação descreve o estado conhecido e as limitações; não equivale a certificação de segurança nem autorização de deploy.
