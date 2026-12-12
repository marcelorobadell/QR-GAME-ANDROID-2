# 17 — Build Debug no GitHub Actions

## Diagnóstico

A execução 49020507934 falhou em `:app:validateSigningDebug` por falta de `debug.keystore`. Testes automatizados aprovados. Em 2026-12-12, a pedido do proprietário para obter o APK de homologação sem configuração manual, o workflow passou a preparar uma chave Debug automaticamente.

## Fluxo automático

- Se o segredo opcional DEBUG_KEYSTORE_BASE64 existir, restaura a chave original e verifica o alias.
- Sem o segredo, gera uma chave JKS RSA 2048 exclusivamente de teste, descartável por execução, alias androiddebugkey e senhas Debug padrão; não publica, armazena em cache ou envia a chave privada em artefatos.
- Compila o APK, verifica a assinatura com apksigner e publica app-debug-apk. Executa a suíte integral de testes e publica os relatórios mesmo se a etapa de build falhar.
- O APK pode estar disponível antes de os testes concluírem; a aprovação final exige workflow bem-sucedido.
- Apaga a chave restaurada/gerada no final. PRs de forks não acessam segredos nem geram APK assinado, mas executam testes.
- Não altera Gradle, assinatura Release, applicationId, funcionalidades do QR Friends, dados ou configurações de produção.

## Compatibilidade de instalação

APK assinado com chave descartável é exclusivamente para homologação. Não atualiza APK de certificado diferente, inclusive o AI Studio ou outro run com chave descartável. Preferir instalação limpa em dispositivo/perfil de teste sem dados importantes. Não desinstalar uma conta QR Friends existente apenas para trocar a assinatura: desinstalação pode eliminar definitivamente sua chave privada Android Keystore e o acesso remoto. Backup local não recupera a chave privada.

## Chave persistente (opcional)

Para atualizações entre builds com a mesma assinatura, cadastrar no GitHub Settings → Secrets and variables → Actions o segredo DEBUG_KEYSTORE_BASE64 contendo a chave original do AI Studio em Base64, obtida em ambiente confiável. Comparar o certificado com `apksigner verify --print-certs app-debug.apk`. Não enviar a chave por chat nem fazer commit dela. Se não existir uma chave original disponível, uma chave de teste persistente separada poderá ser configurada para instalações futuras. Não é requisito para gerar APK de homologação limpo.

## Estado

Mudança de CI aplicada; confirmar a execução e existência do artefato antes de considerar o build aprovado.
