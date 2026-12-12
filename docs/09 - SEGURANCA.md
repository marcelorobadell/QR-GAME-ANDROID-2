# 09 — Segurança, Cofre Local e LGPD

## 1. Controles Implementados na Arquitetura Local-First (`app/`)
1. **Autenticação Local Obrigatória (`AuthGateScreen` + `AppRouteGatePolicy`):**
   - Todas as rotas principais e secundárias (exceto `splash`, `onboarding`, `auth`, `terms`, `privacy` e `support`) exigem conta local ativa e sessão desbloqueada (`LocalAuthSession.isReadyAndUnlocked`).
   - Navegação direta por deep link ou recomposição para rotas autenticadas redireciona imediatamente para `"auth"`.
2. **Derivação de Senha (`LocalCryptoVault.hashPassword` / `verifyPassword`):**
   - `PBKDF2WithHmacSHA256`, `120.000` iterações, salt aleatório de `16` bytes (`SecureRandom`) por conta e comparação em tempo constante (`MessageDigest.isEqual`).
3. **Android Keystore (`AndroidKeyStoreSecretKeyProvider` & `AndroidKeyStoreEcdsaKeyProvider`):**
   - Chave simétrica `AES-256-GCM` (`qr_cash_local_vault_aes_v1`) para cifragem local de campos sensíveis (`accessKeyEncrypted` nas notas fiscais).
   - Chave `HmacSHA256` (`qr_cash_wallet_integrity_hmac_v1`) para assinatura de integridade dos saldos (`integrityDigest` na tabela `local_wallets`), verificada a cada leitura reativa no `LocalEcosystemRepository`.
   - Par de chaves assimétrico **ECDSA P-256** (`secp256r1` / `SHA256withECDSA`) por conta (`qr_friends_ecdsa_p256_<accountId>`) no `AndroidKeyStore` (hardware-backed quando suportado) para autenticação criptográfica `QRGAME-V1` junto ao `qr-game-api` v1.2.0.
   - A chave pública é exportada no formato **SEC1 não comprimido (`65` bytes `0x04 || X(32) || Y(32)`)** codificado em **Base64URL sem padding (`87` caracteres)**; assinaturas ASN.1 DER são convertidas estritamente para **IEEE P1363 `r || s` (`64` bytes)** em **Base64URL sem padding (`86` caracteres)**.
4. **Proteção Contra Força Bruta & Bloqueio Automático (`LocalAuthStore`):**
   - Após `5` tentativas inválidas de senha (`EconomyRulesConfig.AUTH_MAX_FAILED_ATTEMPTS`), aplica bloqueio temporário de `60s` (`lockoutUntilEpochMs`).
   - Monitoramento de ciclo de vida (`ON_RESUME` / `ON_STOP`) em `MainActivity` aplicando bloqueio automático configurável pelo usuário (`0 = Desativado`, `1 min`, `5 min`, `15 min`).
   - Desbloqueio opcional via `BiometricPrompt` (`BiometricUnlockHelper`) apenas para sessão já existente, nunca substituindo o cadastro por senha.
5. **Backups Criptografados Portáteis (`EncryptedBackupEnvelope`):**
   - Exportação e restauração via Storage Access Framework (`CreateDocument` / `OpenDocument`) com cifragem `AES-256-GCM` derivada via `PBKDF2WithHmacSHA256` da senha escolhida pelo usuário e verificação de `payloadSha256`.
   - Zero permissões amplas de armazenamento.
   - **Não-exportabilidade da chave privada ECDSA:** O backup portátil **nunca** exporta a chave privada do `AndroidKeyStore`. Quando uma conta restaurada em outro dispositivo não possui a chave privada local correspondente ao `remoteKeyId`/`remotePublicKey`, o repositório marca `remoteRegistrationStatus = KEY_LOST`, orienta claramente em `FriendsScreen` / `ProfileSettingsAndInfoScreens` e bloqueia silenciosamente requisições autenticadas que falhariam por assinatura incompatível.
6. **Prevenção de Duplicidade, Payload Mínimo LGPD & Zero Segredos:**
   - Unicidade local no Room por `UNIQUE(accountId, accessKeyHash)` em `local_receipts`, `UNIQUE(accountId, idempotencyKey)` em `local_ledger`/`local_conversions`, `UNIQUE(accountId, adNetworkTxId)` em `local_ad_rewards` e `UNIQUE(accountId, eventId)` em `local_referral_events`.
   - **Payload mínimo LGPD na integração QR Friends:** O app envia à `qr-game-api` apenas `id`, `public_key`, `key_id`, `referred_by` opcional e cabeçalhos `QRGAME-V1` (`X-QR-User-Id`, `X-QR-Key-Id`, `X-QR-Timestamp`, `X-QR-Nonce`, `X-QR-Signature`). Nunca transmite senha, e-mail, displayName, saldo, notas fiscais ou chave privada.
   - Zero PATs do GitHub (`GITHUB_TOKEN`), `SELFTEST_KEY`, `APP_KEY` ou chaves privadas estáticas incorporadas no APK.
7. **Conformidade LGPD & Exclusão Definitiva:**
   - Exclusão imediata e definitiva de todos os dados locais da conta ativa em `SecurityScreen` (`deleteActiveAccountLocally()`) + limpeza de sessão em `LocalAuthStore` e exclusão do alias ECDSA local no `AndroidKeyStore`.

## 2. Limitações Locais Comunicadas com Transparência
- Salvaguardas locais (HMAC, AES-GCM, Room `@Transaction`) oferecem proteção consistente contra erros, falhas de aplicativo e edição casual do SQLite, **mas não equivalem a segurança server-side** contra engenharia reversa ou alteração de memória em dispositivos com *root*.
- A unicidade de notas fiscais e a validação estrutural da NFC-e ocorrem **no dispositivo atual** — sem consulta oficial à SEFAZ e sem bloqueio entre aparelhos diferentes.
- No sistema **QR Friends**, a criação de vínculo e unicidade de IDs é validada criptograficamente pelo Worker `qr-game-api` + registro público no GitHub; porém, **sem o backup portátil criptografado**, a reinstalação ou perda do aparelho apaga carteira/notas locais, e a restauração de backup em novo dispositivo exige atenção quanto ao status `KEY_LOST` da chave ECDSA de dispositivo.
