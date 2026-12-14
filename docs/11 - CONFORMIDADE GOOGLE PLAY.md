# 11 — Conformidade Google Play

## Critérios Verificados no Código Atual (`0.9.0-local-first`)
- **Permissões no `AndroidManifest.xml`:** Declara exclusivamente `VIBRATE` (normal) e `CAMERA` (solicitada em runtime no fluxo do scanner, com `android.hardware.camera.any` `required="false"`). Não declara `READ_EXTERNAL_STORAGE`, `READ_MEDIA_IMAGES` nem `READ_MEDIA_VIDEO`.
- **Seleção de Mídia & Backup Zero-Permission:** `ScanScreen` utiliza `ActivityResultContracts.PickVisualMedia` (Android Photo Picker); a exportação e restauração de backup criptografado em `ProfileScreen` / `AuthGateScreen` usam Storage Access Framework (`CreateDocument` / `OpenDocument`), sem permissões amplas de armazenamento.
- **Metadados Limpos (`strings.xml` e `metadata.json`):** `app_name = "QR Cash Game"` (12 caracteres, sem emojis, sem caixa alta abusiva e sem termos promocionais proibidos).
- **Posicionamento Transparente:** Aplicativo Local-First exclusivamente de gamificação com economia virtual interna — sem mecânicas de azar/cassino, sem promessas de ganhos financeiros, sem saques em dinheiro real/PIX e sem representação enganosa de `U$-D` como moeda oficial ou dólar americano.
- **Economia Virtual Interna & AdMob:** A `QR Store` utiliza exclusivamente saldo virtual interno `U$-D` (sem compra de moedas virtuais com dinheiro real), tendo o Google AdMob como única monetização financeira real autorizada para o proprietário do app.
- **Zero Segredos & Integridade:** Nenhum token GitHub/PAT ou chave privada incorporado no código Android; proibição estrita de Dynamic Code Loading (`.dex`, `.jar`, `.so`).


## 14/12/2026 — Etapa 02: conformidade mínima para envio ao Google Play

Escopo acordado: versão funcional e conforme, sem repetir homologações anteriores; aplicar correções necessárias e documentar todas as alterações. Sem publicação/merge nem alteração de produção. Base inspecionada `1437b65ae9bf410d19b0cd5857ec73aeb9f5f2f0` (PR #1).

| Item | Resultado | Evidência/pendência |
|---|---|---|
| 02.01 Privacidade e Segurança dos Dados | PENDENTE | A tela privacy em MainActivity era rascunho e omitia QR Friends. Corrigida a descrição do fluxo atual, preservando indicação de rascunho. Inventário abaixo. Política pública definitiva e canal de privacidade precisam de contato oficial, URL pública e declaração atualizada após AdMob. |
| 02.02 Exclusão de conta/dados | PENDENTE | SecurityScreen -> deleteLocalAccount -> deleteActiveAccountLocally apaga tabelas locais; API atual não documenta endpoint de exclusão. Registros públicos, cache e histórico do GitHub exigem tratamento real. Corrigidas mensagens para não prometer exclusão remota. Google aceita solicitação via página web e canal de atendimento, sem automatização integral. Não eliminar contas reais nem publicar canal não operacional. |
| 02.03 Permissões, segurança, dependências, Android/16 KB | PARCIAL | targetSdk 36, minSdk 24; manifesto fonte: INTERNET, ACCESS_NETWORK_STATE, VIBRATE, CAMERA, USE_BIOMETRIC, USE_FINGERPRINT max 27, allowBackup=false, cleartext=false. Sem armazenamento amplo. CI 49313246447 success. Inspeção do APK entregue do run 49311619615 (SHA256 5e387c8e9e4edd0460c9d92b73c9d8cc3a10f9fb644d4f76d11afe5cdfd709cd): oito arquivos .so (graphics.path/datastore_shared_counter, arm64-v8a/armeabi-v7a/x86/x86_64), todos PT_LOAD p_align=16384 e ZIP não comprimido com offset alinhado 16384. Aprovação do alinhamento deste APK, não do futuro AAB. Faltam Lint, dependências resolvidas/advisories e release após SDKs definitivos. |
| 02.04 Economia virtual/transparência | PARCIAL | CurrencyUnit e EconomyRulesConfig mantêm QR-XP, QR-COIN, U$-D internos, sem resgate em dinheiro. StagingAdMobSdkBridge não é integração real. Simulação NFC-e e botão de exemplo limitados ao debug; campo de valor sem preenchimento fictício em release. Leitura automática ainda não implementada; não anunciar como pronta. Revisar ofertas demonstrativas e benefícios na entrega real. |
| 02.05 Declarações Play | PENDENTE | roteiro preparado; painel privado não acessível, não declarar envio/aprovação. Nome final e categoria devem corresponder à ficha efetiva; versão atual applicationId com.aistudio.qrcashgame.xkqzpm/versionCode 1. Se atualização da ficha QR Studio, confirmar pacote original, chave de upload e versionCode superior ao publicado; não alterar identificador/assinatura sem validação. |

### Inventário mínimo de dados para revisão do formulário (não é declaração submetida)
- Local: usuário/nome, hash/salt da senha, chaves privadas protegidas, notas fiscais e valores, carteira, histórico, preferências e progresso. Não atribuir coleta remota desses campos ao QR Friends sem evidência. Backups externos sob responsabilidade do usuário, criptografados.
- Remoto QR Friends: ID de conta numérica, chave pública, indicador/vínculos, datas e eventos; autenticação assinada e HTTPS; registro GitHub público. Considerar identificadores de usuário e interações/relacionamentos conforme taxonomia oficial; não marcar ausência de coleta. Revisar logs, IP e retenção do Cloudflare (fonte/console não disponível). Transparência explícita da exposição pública, finalidade de identidade e recompensa, prazo/critério de retenção, exclusão/revogação. Não enviar senhas nem chaves privadas em solicitações.
- AdMob: SDK real ainda ausente. Antes de release consultar a divulgação da versão SDK integrada (identificadores do dispositivo/conta, localização aproximada, interações e diagnósticos conforme configuração), finalidade, compartilhamento, consentimento e retenção. Não presumir coleta de SDK ainda ausente nem omitir após integração.
- Política pública final deve nomear app/desenvolvedor, contato de privacidade verificável, dados/uso/compartilhamento, segurança, retenção e exclusão; URL acessível, sem login, sem depender de PDF. Não publicar rascunho interno.

### Caminho mínimo 02.02
Canal de solicitação externo funcional (página pública com contato ou formulário) e link descobrível dentro do app. Fluxo operacional: verificar titularidade por meio proporcional e seguro, revogar/remover conta e dados associados no serviço e repositório, tratar dados de terceiros e cópias/cache/histórico públicos, informar retenções justificadas e prazo, confirmar conclusão ao titular. Não exigir reinstalação do app. Validar com registro isolado autorizado, sem tocar produção. O contrato Worker atual só oferece health/check/register/validate/sync/verify/rotate-key; não inventar endpoint.

### Roteiro de declarações 02.05 (conferir após integração)
- Classificação indicativa (questionário IARC real), público-alvo efetivo e conteúdo infantil; não inferir faixa etária por conta de outro app.
- Presença de anúncios: sim para build final monetizado. Acesso para revisão: instruções de cadastro/login, QR Friends e funcionalidades bloqueadas; disponibilizar acesso legítimo ao revisor quando necessário. Não incluir credenciais na documentação pública.
- Metadados: jogo de economia virtual, sem promessa de dinheiro real, sem validação fiscal oficial ou cupons inexistentes. Capturas correspondentes ao build final.
- Segurança dos Dados, URL política e exclusão, formulários aplicáveis; revisão do pacote, versionCode, assinatura e requisitos de teste da conta na etapa de release.
- Não afirmar conformidade integral nem aprovação Google.

### Fontes oficiais consultadas em 14/12/2026
- Dados e privacidade: https://support.google.com/googleplay/android-developer/answer/10144311
- Exclusão: https://support.google.com/googleplay/android-developer/answer/13327111
- Segurança dos Dados: https://support.google.com/googleplay/android-developer/answer/10787469
- Target API: https://support.google.com/googleplay/android-developer/answer/11926878
- 16 KB: https://developer.android.com/guide/practices/page-sizes
- Metadados: https://support.google.com/googleplay/android-developer/answer/9898842
- Preparar revisão: https://support.google.com/googleplay/android-developer/answer/9859455
- AdMob dados: https://developers.google.com/admob/android/privacy/play-data-disclosure
- Rewarded: https://support.google.com/admob/answer/7313578

**Alterações desta rodada:** MainActivity (transparência de termos/privacidade), ProfileSettingsAndInfoScreens e QrCashViewModel (exclusão local explicitamente limitada), ScanScreen (controles de exemplo debug-only). Correções de redação não implementam exclusão remota. CI do novo commit a conferir. Nenhuma alteração em produção.

## 14/12/2026 — Correções mínimas adicionais (etapa 02)
- Política dentro do app atualizada em PrivacyNotice, incluindo exposição pública do QR Friends, finalidade, dados locais/remotos, publicidade condicional, retenção e direitos. Aviso antes do cadastro. Contato de privacidade reutilizado do site institucional público (https://sistemacodigolucrativo.github.io/privacidade/agente-de-vida/); confirmar atendimento para QR Game e responsável legal. Política HTML em docs/publicacao/qr-game-privacy.html pronta para disponibilização pública; não confundir arquivo na branch privada com URL pública ativa.
- Segurança oferece solicitação de exclusão de conta QR Friends por e-mail com fallback manual e sem transmissão automática de identificadores. Procedimento operacional em docs/publicacao/EXCLUSAO-DE-CONTA.md; remoção/revogação remota ainda não implementada/comprovada. Não manipular registro real. Política e canal devem ser conferidos na versão final após integração AdMob/UMP.
- Scanner sem crédito por valor fictício quando valor ausente/inválido: exige valor positivo extraído ou informado. Teste adversarial inclui ausência de valor sem nota gravada. Ofertas demonstrativas e promessas não implementadas limitadas a debug; QR Store preservada. A decodificação câmera/galeria permanece pendente 01.03.
- **Bloqueio de atualização de ficha existente:** QR Studio no repo sistemacodigolucrativo/QR-Studio/PRIVACY_POLICY.md identifica pacote br.com.sistemacodigolucrativo.qrstudio; QR Game candidato usa com.aistudio.qrcashgame.xkqzpm. Se a ficha Play Console é a do QR Studio, confirmar o applicationId efetivamente publicado, certificado de upload e versão. Pacotes distintos não são atualização do mesmo app; não alterar applicationId, versionCode ou assinatura sem verificação. Pode exigir nova ficha ou migração autorizada de projeto.
- Fontes: https://support.google.com/googleplay/android-developer/answer/10144311 e https://support.google.com/googleplay/android-developer/answer/13327111 (política, exclusão interna/externa), https://developers.google.com/admob/android/privacy/play-data-disclosure (revisão após SDK).
- Situação: 02.01/02.02 parcialmente implementados, publicação da política e operação remota pendentes; 02.03 CI/release/Lint; 02.04 correções locais implementadas, validar CI; 02.05 painel e pacote pendentes. Nenhuma publicação ou alteração em produção; manter histórico.

- Revisão da implementação: corrigido escape do símbolo monetário virtual no texto Kotlin PrivacyNotice, mantendo o conteúdo idêntico à política HTML. Revalidar CI do novo commit.


## 14/12/2026 — Central pública de políticas de privacidade
O proprietário criou o repositório público `sistemacodigolucrativo/politicas_de_privacidade`. README inicial no commit `155cec47084b2a3ec2dd446230fc33409eecff3f`; política QR Game Cash copiada integralmente de docs/publicacao/qr-game-privacy.html para [qr-game-cash/index.html](https://github.com/sistemacodigolucrativo/politicas_de_privacidade/blob/main/qr-game-cash/index.html), commit `cda204ede60fb3a270a20f444ec63217dac2bb81`. Leitura posterior confirmou conteúdo idêntico e visibilidade pública. GitHub Pages ainda desativado; habilitar deploy da branch main / (root) e verificar URL HTTPS antes de cadastrar no Play Console. URL pretendida, ainda não validada: https://sistemacodigolucrativo.github.io/politicas_de_privacidade/qr-game-cash/. Não declarar exclusão remota operacional nem conformidade final até validar atendimento/remoção e atualizar política após SDK AdMob. Nenhum código ou registro de produção alterado.


## 14/12/2026 — Preparação do HTML estático da política pública
No repositório público de políticas, commit `b4470807be56d74d4881fbc112b4df616f21cdc4`: index.html na raiz, .nojekyll e melhoria de legibilidade/navegação no qr-game-cash/index.html, preservando conteúdo da política e contato de exclusão. O proprietário informou ativação do Pages; API consultada ainda retorna has_pages=false e consulta externa anterior não conseguiu abrir a URL. HTML preparado, publicação HTTPS ainda não comprovada. Verificar Settings > Pages (main / root) e URL https://sistemacodigolucrativo.github.io/politicas_de_privacidade/qr-game-cash/ antes de declarar disponibilização. RAW HTML não substitui verificação de apresentação legível. Nenhuma alteração de código Android ou dados remotos nesta operação.


## 14/12/2026 — Etapa 02.02: exclusão integral solicitada pelo proprietário
Inspeção do botão Segurança → Excluir conta e dados deste dispositivo: SecurityScreen chama QrCashViewModel.deleteLocalAccount, que chama deleteActiveAccountLocally. A operação apaga as 12 tabelas da conta (conta e 11 grupos associados) e encerra sessão, mas não chama API de exclusão. Corrigido o código local para serializar com syncMutex, excluir também o alias de rotação pendente e limpar estado transitório. Adicionado teste Robolectric em banco em memória, transporte desconectado, com duas contas: verifica remoção de registros/aliases da conta alvo e preservação da outra. CI ainda precisa confirmar resultado; não houve exclusão de dados reais.

**Decisão:** objetivo é um único botão de exclusão integral, mantendo canal externo exigido pelo Google. O contrato atual do Worker v1.2.0 não expõe exclusão; fonte do Worker não consta nos repositórios Android/json consultados, e não há conexão administrativa Cloudflare disponível. Não inventar endpoint ativo nem alterar registro público diretamente. Próximo passo: disponibilizar código do Worker sem segredos (ou implementar no ambiente autorizado), com operação autenticada de exclusão vinculada ao ID, confirmação de titularidade, remoção/revogação e tratamento de vínculos/eventos, proteção contra replay, concorrência, idempotência e restauração de backup antigo. Testar em registry.test.json isolado, nunca em contas reais. Após confirmação explícita do servidor, apagar localmente e encerrar sessão; em timeout/falha preservar identidade local e oferecer retentativa/canal de solicitação. Backups externos e cópias fora do controle devem ter limitações comunicadas. Não declarar remoção remota ou fechamento de 02.02 até evidência. Main e produção preservadas.


## 14/12/2026 — Recebimento da API de exclusão v1.3.0
Cinco arquivos fornecidos pelo proprietário. Revisão estática identificou impedimentos críticos de falso sucesso em tombstone pending, idempotência pré-autenticação, concorrência/recadastro, referências e compatibilidade Android, titularidade externa e retenção. Consultar auditoria do Worker em docs/publicacao/AUDITORIA-WORKER-1.3.0.md. CI Android 49328497742 aprovado; relatório Cloudflare declara 0/20 testes, candidato não publicado. Não integrar como operação pronta nem liberar produção antes de correções e validação isolada. Nenhum código Android ou Worker alterado nesta rodada.


## 14/12/2026 — Teste físico 02.02: exclusão de conta
Proprietário autorizou explicitamente excluir Conta01 de teste no aplicativo instalado, ciente de que a ação era local e podia perder a chave. Captura às 13:22 mostra retorno à criação de conta e mensagem de exclusão local. Consulta direta antes/depois ao registry.json (main do repositório de dados): SHA de conteúdo idêntico 4df9565f95fc28c25acca8a479c9d555b8348992, cadastro alvo presente, uma indicação realizada, zero recebidas, uma referência referred_by de terceiro. Não reproduzir ID ou chave pública na documentação. Resultado: exclusão local observada na interface; exclusão integral REPROVADA no aplicativo instalado. Não houve operação remota nem alteração no registro pela auditoria. Teste confirma limitação conhecida; não constitui teste do candidato Worker v1.3.0, ainda não implantado segundo relatório recebido. Próximo passo: corrigir/homologar Worker isolado e integrar endpoint ao Android; repetir teste com conta sintética nova após disponibilização autorizada. Conta antiga pode exigir tratamento operacional com titularidade confirmada se a chave foi perdida; não apagar registro manualmente sem autorização e verificação. Main e produção preservadas.

## Síntese vigente QA
02.01 parcial: aviso implementado, política pública/canal/declaração a comprovar. 02.02 REPROVADO integral, local observado; não repetir agora. 02.03 parcial: manifesto fonte corrigido; 16 KB aprovado apenas no APK anterior identificado, não AAB. 02.04 parcial: transparência corrigida, CI verde; fiscal/loja não homologados. 02.05 painel e pacote/assinatura/versionCode a comprovar. [Estado atual e rastreabilidade](20%20-%20ESTADO%20ATUAL%20E%20RASTREABILIDADE.md).

## Reconciliação de evidências — 14/12/2026
CI original e371f69: 70/70 aprovados, incluindo exclusão local isolada; não encerra exclusão integral 02.02. Consulta atual ao repositório público sistemacodigolucrativo/politicas_de_privacidade retorna has_pages=false e consulta externa à URL pretendida não conseguiu acessá-la. Hospedagem e atendimento externo continuam sem comprovação. Não houve acesso administrativo ao Play Console ou Cloudflare nesta sessão; status da ficha, pacote efetivamente publicado, upload/release e deploy do Worker não confirmados. Preservar todos os resultados históricos. Não houve nova publicação, deploy, teste ou alteração operacional.
