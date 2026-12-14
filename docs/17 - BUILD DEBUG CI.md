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

APK assinado com chave descartável é exclusivamente para homologação. Não atualiza APK de certificado diferente, inclusive o AI Studio ou outro run com chave descartável. Preferir instalação limpa em dispositivo/perfil de teste sem dados importantes. Não desinstalar uma conta QR Friends existente apenas para trocar a assinatura: desinstalação pode eliminar definitivamente sua chave privada Android Keystore e o acesso remoto. Backups antigos sem chave não recuperam identidade perdida; desde o commit 982068b, backups integrais com chave portátil podem recuperar a identidade no cenário homologado. Gerar backup atual antes de remover dados.

## Chave persistente (opcional)

Para atualizações entre builds com a mesma assinatura, cadastrar no GitHub Settings → Secrets and variables → Actions o segredo DEBUG_KEYSTORE_BASE64 contendo a chave original do AI Studio em Base64, obtida em ambiente confiável. Comparar o certificado com `apksigner verify --print-certs app-debug.apk`. Não enviar a chave por chat nem fazer commit dela. Se não existir uma chave original disponível, uma chave de teste persistente separada poderá ser configurada para instalações futuras. Não é requisito para gerar APK de homologação limpo.

## Estado

Mudança de CI aplicada; confirmar a execução e existência do artefato antes de considerar o build aprovado.

## Consolidação 13/12/2026

- Commit de código: `982068b9a685df05fbd6b7ee7eb2ce05a22d558f` em main (fast-forward a partir de develop).
- [Run 49122347198](https://github.com/dietasmilenares/QR-GAME-ANDROID-2/actions/runs/49122347198) e [run 49158676776](https://github.com/dietasmilenares/QR-GAME-ANDROID-2/actions/runs/49158676776): sucesso confirmado; assembleDebug, assinatura, upload APK e suíte de testes aprovados. Artefato main APK: [16694548829](https://github.com/dietasmilenares/QR-GAME-ANDROID-2/actions/runs/49158676776/artifacts/16694548829).
- APK debug não equivale a AAB release; assinatura de produção não foi gerada nem verificada nesta etapa.

## Anotação 001 — 14/12/2026

Commit de código `afe637e5a173e282beb4fd5748a2da74f0ed9fdc`; [CI 49211875682](https://github.com/dietasmilenares/QR-GAME-ANDROID-2/actions/runs/49211875682) concluído com sucesso (APK debug, verificação de assinatura e testes unitários/Robolectric); aprovação física da nova localização relatada pelo proprietário em 14/12/2026. [Artefato APK debug 16717331817](https://github.com/dietasmilenares/QR-GAME-ANDROID-2/actions/runs/49211875682/artifacts/16717331817). Sem AAB release ou publicação nesta etapa.

## Evidência atual
[49334282873](https://github.com/dietasmilenares/QR-GAME-ANDROID-2/actions/runs/49334282873), commit e371f69b32ec6835585cae679867207099df88df, job 151811669035: assembleDebug, apksigner, upload, testDebugUnitTest e relatório success; logs BUILD SUCCESSFUL. Artefatos APK 16778928194 e relatório 16781081365 não expirados na consulta. Certificado SHA-256 8e086f76fe2ed3a39b27e57273a5e9f5ab53d4204dcfdf697a5d5093607744d2, chave descartável confirmada em log; não garante update. Contagem individual atual não extraída; 69/69 é histórico 49311619615. Não reexecutar apenas para recuperar números. [Estado atual e rastreabilidade](20%20-%20ESTADO%20ATUAL%20E%20RASTREABILIDADE.md).
