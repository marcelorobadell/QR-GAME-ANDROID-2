# 17 — Build Debug no GitHub Actions

## Diagnóstico (2026-12-12)

Execução [49020507934](https://github.com/dietasmilenares/QR-GAME-ANDROID-2/actions/runs/49020507934), commit 0e47ec86ae334920ed5b9747cb07388ad05daec0: testes unitários/Robolectric aprovados; `:app:validateSigningDebug` falhou por ausência de `debug.keystore` na raiz. O arquivo está excluído pelo .gitignore. O Gradle existente exige a chave com alias androiddebugkey e senhas android. Não alterar assinatura Release, applicationId, configurações Gradle de assinatura ou funcionalidade do aplicativo.

## Configuração única necessária

1. Obter o arquivo **original** `debug.keystore` do ambiente Google AI Studio que assina os APKs já instalados. Não criar uma chave nova para atualizar instalações existentes.
2. Em um ambiente confiável, validar o alias e conferir o certificado:

   ```bash
   keytool -list -v -keystore debug.keystore -storepass android -alias androiddebugkey
   ```

   Comparar SHA-256 do certificado com `apksigner verify --print-certs app-debug.apk` de um APK anterior. Se forem diferentes, não usar a chave para atualizações dessas instalações.
3. Codificar o arquivo em Base64 em ambiente local seguro, sem compartilhar em chat nem gravar no Git:

   ```bash
   base64 < debug.keystore | tr -d '\n'
   ```

4. Em GitHub → Settings → Secrets and variables → Actions → New repository secret, criar `DEBUG_KEYSTORE_BASE64` e inserir o Base64. Não publicar o valor em documentação, código ou logs. Guardar a chave original em backup seguro.
5. Executar manualmente o workflow **QR Cash Game Android CI** (Actions → Run workflow, main).

O workflow executa os testes, restaura a chave a partir do segredo, verifica o alias, gera o APK, valida sua assinatura com apksigner e publica o artefato app-debug-apk. O SHA-256 do certificado impresso pelo apksigner permite confirmar compatibilidade com o APK anterior. A chave restaurada é apagada ao final, inclusive em falha. PRs de forks executam testes, mas não acessam o segredo nem geram APK assinado. Ausência do segredo interrompe o build assinado com erro explicativo; não há fallback para chave aleatória. O relatório de testes permanece disponível.

## Estado

Correção do workflow implementada. Cadastro do segredo original e execução bem-sucedida ainda precisam ser confirmados. O conector utilizado para alterar o repositório não possui permissão/função para cadastrar o segredo. Não houve alteração na assinatura de release ou nas regras do QR Friends. Não considerar a compilação aprovada até confirmação do run e existência do artefato.
