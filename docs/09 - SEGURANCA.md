# 09 — Segurança, Cofre Local e LGPD

## 1. Controles Implementados na Arquitetura Local-First (`app/`)
1. **Autenticação Local Obrigatória (`AuthGateScreen` + `AppRouteGatePolicy`):**
   - Todas as rotas principais e secundárias (exceto `splash`, `onboarding`, `auth`, `terms`, `privacy` e `support`) exigem conta local ativa e sessão desbloqueada (`LocalAuthSession.isReadyAndUnlocked`).
   - Navegação direta por deep link ou recomposição para rotas autenticadas redireciona imediatamente para `"auth"`.
2. **Derivação de Senha (`LocalCryptoVault.hashPassword` / `verifyPassword`):**
   - `PBKDF2WithHmacSHA256`, `120.000` iterações, salt aleatório de `16` bytes (`SecureRandom`) por conta e comparação em tempo constante (`MessageDigest.isEqual`).
3. **Android Keystore (`AndroidKeyStoreSecretKeyProvider`):**
   - Chave simétrica `AES-256-GCM` (`qr_cash_local_vault_aes_v1`) para cifragem local de campos sensíveis (`accessKeyEncrypted` nas notas fiscais).
   - Chave `HmacSHA256` (`qr_cash_wallet_integrity_hmac_v1`) para assinatura de integridade dos saldos (`integrityDigest` na tabela `local_wallets`), verificada a cada leitura reativa no `LocalEcosystemRepository`.
4. **Proteção Contra Força Bruta & Bloqueio Automático (`LocalAuthStore`):**
   - Após `5` tentativas inválidas de senha (`EconomyRulesConfig.AUTH_MAX_FAILED_ATTEMPTS`), aplica bloqueio temporário de `60s` (`lockoutUntilEpochMs`).
   - Monitoramento de ciclo de vida (`ON_RESUME` / `ON_STOP`) em `MainActivity` aplicando bloqueio automático configurável pelo usuário (`0 = Desativado`, `1 min`, `5 min`, `15 min`).
   - Desbloqueio opcional via `BiometricPrompt` (`BiometricUnlockHelper`) apenas para sessão já existente, nunca substituindo o cadastro por senha.
5. **Backups Criptografados Portáteis (`EncryptedBackupEnvelope`):**
   - Exportação e importação via Storage Access Framework (`CreateDocument` / `OpenDocument`) com cifragem `AES-256-GCM` derivada via `PBKDF2WithHmacSHA256` da senha escolhida pelo usuário e verificação de `payloadSha256`.
   - Zero permissões amplas de armazenamento.
6. **Prevenção de Duplicidade & Zero Segredos:**
   - Unicidade local no Room por `UNIQUE(accountId, accessKeyHash)` em `local_receipts`, `UNIQUE(accountId, idempotencyKey)` em `local_ledger`/`local_conversions`, e `UNIQUE(accountId, adNetworkTxId)` em `local_ad_rewards`.
   - Zero PATs do GitHub, tokens de servidor ou chaves privadas incorporadas no APK.
7. **Conformidade LGPD & Exclusão Definitiva:**
   - Exclusão imediata e definitiva de todos os dados locais da conta ativa em `SecurityScreen` (`deleteActiveAccountLocally()`) + limpeza de sessão em `LocalAuthStore`.

## 2. Limitações Locais Comunicadas com Transparência
- Salvaguardas locais (HMAC, AES-GCM, Room `@Transaction`) oferecem proteção consistente contra erros, falhas de aplicativo e edição casual do SQLite, **mas não equivalem a segurança server-side** contra engenharia reversa ou alteração de memória em dispositivos com *root*.
- A unicidade de notas fiscais e a validação estrutural da NFC-e ocorrem **no dispositivo atual** — sem consulta oficial à SEFAZ e sem bloqueio entre aparelhos diferentes enquanto integrações externas não forem habilitadas.
- Se o usuário desinstalar o app ou perder o aparelho **sem** exportar um Backup Criptografado, os dados locais não poderão ser recuperados.
