# 11 — Conformidade Google Play

## Critérios Verificados no Código Atual (`0.9.0-local-first`)
- **Permissões no `AndroidManifest.xml`:** Declara exclusivamente `VIBRATE` (normal) e `CAMERA` (solicitada em runtime no fluxo do scanner, com `android.hardware.camera.any` `required="false"`). Não declara `READ_EXTERNAL_STORAGE`, `READ_MEDIA_IMAGES` nem `READ_MEDIA_VIDEO`.
- **Seleção de Mídia & Backup Zero-Permission:** `ScanScreen` utiliza `ActivityResultContracts.PickVisualMedia` (Android Photo Picker); a exportação e restauração de backup criptografado em `ProfileScreen` / `AuthGateScreen` usam Storage Access Framework (`CreateDocument` / `OpenDocument`), sem permissões amplas de armazenamento.
- **Metadados Limpos (`strings.xml` e `metadata.json`):** `app_name = "QR Cash Game"` (12 caracteres, sem emojis, sem caixa alta abusiva e sem termos promocionais proibidos).
- **Posicionamento Transparente:** Aplicativo Local-First exclusivamente de gamificação com economia virtual interna — sem mecânicas de azar/cassino, sem promessas de ganhos financeiros, sem saques em dinheiro real/PIX e sem representação enganosa de `U$-D` como moeda oficial ou dólar americano.
- **Economia Virtual Interna & AdMob:** A `QR Store` utiliza exclusivamente saldo virtual interno `U$-D` (sem compra de moedas virtuais com dinheiro real), tendo o Google AdMob como única monetização financeira real autorizada para o proprietário do app.
- **Zero Segredos & Integridade:** Nenhum token GitHub/PAT ou chave privada incorporado no código Android; proibição estrita de Dynamic Code Loading (`.dex`, `.jar`, `.so`).
