# 11 — Conformidade Google Play

## Critérios Verificados no Código Atual
- **Permissões no `AndroidManifest.xml`:** Atualmente declara exclusivamente `<uses-permission android:name="android.permission.VIBRATE" />` (permissão normal de instalação para feedback tátil). Não declara `READ_EXTERNAL_STORAGE`, `READ_MEDIA_IMAGES` nem `READ_MEDIA_VIDEO`.
- **Seleção de Mídia Zero-Permission:** `ScanScreen` utiliza `ActivityResultContracts.PickVisualMedia` (Android Photo Picker). A permissão `CAMERA` e o uso de `INTERNET` somente serão adicionados quando o scanner real CameraX/ML Kit e a comunicação ativa com a API forem habilitados (Fases 02 infra / 04).
- **Metadados Limpos (`strings.xml`):** `app_name = "QR Cash Game"` (12 caracteres, sem emojis, sem caixa alta abusiva e sem termos promocionais proibidos).
- **Posicionamento Transparente:** Comunicação explícita de plataforma de recompensas gamificada — sem mecânicas de azar/cassino, sem promessas de ganho garantido e sem representação enganosa de `U$-D` como moeda oficial.
- **Google Play Billing (Futuro):** Itens pagos futuros na `QR Store` deverão observar as políticas de faturamento do Google Play quando aplicáveis.
- **Integridade do Sistema:** Proibição estrita de Dynamic Code Loading (`.dex`, `.jar`, `.so`).
