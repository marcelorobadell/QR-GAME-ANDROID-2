# QR Game Cash — procedimento mínimo de exclusão

Canal proposto: sistemacodigolucrativo@gmail.com, já publicado como contato de privacidade no site institucional Código Lucrativo. Confirmar que o responsável recebe e atende solicitações do QR Game antes de liberar versão. O app abre compositor de e-mail por ação explícita do usuário. Nenhum ID ou segredo é enviado automaticamente.

1. Receber a solicitação privada, identificar o registro e verificar titularidade com método proporcional, sem solicitar senha, chave privada ou arquivo de backup. Não aceitar posse de ID público como prova.
2. Operador autorizado do serviço QR Friends deve revogar o acesso/remover o registro e relações/eventos associados ao titular, com tratamento consistente de dados de terceiros, concorrência, cache, idempotência e cópias públicas. Avaliar histórico Git, clones e caches; informar limitações e retenções justificadas. Não reutilizar automaticamente ID removido se isso permitir apropriação da identidade. Não prometer apagamento de cópias fora do controle do desenvolvedor.
3. Confirmar conclusão ao solicitante, indicar dados retidos e fundamento. Orientar exclusão local e backups externos; não condicionar a solicitação remota a reinstalação do app.
4. Validar com conta sintética em registro isolado e demonstrar revogação/remoção; não testar exclusão em produção com dados reais.

Bloqueio: contrato Worker v1.2.0 não fornece operação de exclusão e código do serviço não acessível nesta sessão. Este procedimento não implementa a exclusão nem prova capacidade operacional. Canal, titularidade, retenção e execução efetiva precisam ser confirmados antes do envio ao Play. Política HTML preparada para hospedagem pública no site institucional, não publicar automaticamente.


## 14/12/2026 — Etapa 02.02: exclusão integral solicitada pelo proprietário
Inspeção do botão Segurança → Excluir conta e dados deste dispositivo: SecurityScreen chama QrCashViewModel.deleteLocalAccount, que chama deleteActiveAccountLocally. A operação apaga as 12 tabelas da conta (conta e 11 grupos associados) e encerra sessão, mas não chama API de exclusão. Corrigido o código local para serializar com syncMutex, excluir também o alias de rotação pendente e limpar estado transitório. Adicionado teste Robolectric em banco em memória, transporte desconectado, com duas contas: verifica remoção de registros/aliases da conta alvo e preservação da outra. CI 49328497742 confirmou sucesso da suíte após alteração; não houve exclusão de dados reais nessa rodada automatizada.

**Decisão:** objetivo é um único botão de exclusão integral, mantendo canal externo exigido pelo Google. O contrato atual do Worker v1.2.0 não expõe exclusão; fonte do Worker não consta nos repositórios Android/json consultados, e não há conexão administrativa Cloudflare disponível. Não inventar endpoint ativo nem alterar registro público diretamente. Próximo passo: disponibilizar código do Worker sem segredos (ou implementar no ambiente autorizado), com operação autenticada de exclusão vinculada ao ID, confirmação de titularidade, remoção/revogação e tratamento de vínculos/eventos, proteção contra replay, concorrência, idempotência e restauração de backup antigo. Testar em registry.test.json isolado, nunca em contas reais. Após confirmação explícita do servidor, apagar localmente e encerrar sessão; em timeout/falha preservar identidade local e oferecer retentativa/canal de solicitação. Backups externos e cópias fora do controle devem ter limitações comunicadas. Não declarar remoção remota ou fechamento de 02.02 até evidência. Main e produção preservadas.


## 14/12/2026 — Recebimento da API de exclusão v1.3.0
Cinco arquivos fornecidos pelo proprietário. Revisão estática identificou impedimentos críticos de falso sucesso em tombstone pending, idempotência pré-autenticação, concorrência/recadastro, referências e compatibilidade Android, titularidade externa e retenção. Consultar auditoria do Worker em docs/publicacao/AUDITORIA-WORKER-1.3.0.md. CI Android 49328497742 aprovado; relatório Cloudflare declara 0/20 testes, candidato não publicado. Não integrar como operação pronta nem liberar produção antes de correções e validação isolada. Nenhum código Android ou Worker alterado nesta rodada.


## 14/12/2026 — Teste físico 02.02: exclusão de conta
Proprietário autorizou explicitamente excluir Conta01 de teste no aplicativo instalado, ciente de que a ação era local e podia perder a chave. Captura às 13:22 mostra retorno à criação de conta e mensagem de exclusão local. Consulta direta antes/depois ao registry.json (main do repositório de dados): SHA de conteúdo idêntico 4df9565f95fc28c25acca8a479c9d555b8348992, cadastro alvo presente, uma indicação realizada, zero recebidas, uma referência referred_by de terceiro. Não reproduzir ID ou chave pública na documentação. Resultado: exclusão local observada na interface; exclusão integral REPROVADA no aplicativo instalado. Não houve operação remota nem alteração no registro pela auditoria. Teste confirma limitação conhecida; não constitui teste do candidato Worker v1.3.0, ainda não implantado segundo relatório recebido. Próximo passo: corrigir/homologar Worker isolado e integrar endpoint ao Android; repetir teste com conta sintética nova após disponibilização autorizada. Conta antiga pode exigir tratamento operacional com titularidade confirmada se a chave foi perdida; não apagar registro manualmente sem autorização e verificação. Main e produção preservadas.

## Continuidade
REPROVADO integral; local observado e teste de isolamento presente. Não solicitar nova exclusão no APK atual. Revalidação exige Worker seguro comprovado isoladamente, integração Android e conta sintética nova. [Estado atual](../20%20-%20ESTADO%20ATUAL%20E%20RASTREABILIDADE.md).


## Atualização vigente — atividade 10.04 (14/12/2026)
Worker v1.3.2 possui endpoint autenticado /v1/users/delete aprovado em staging em cenários anteriores; Android exige confirmação remota estrita antes da limpeza local. Teste físico 15 mantém conta fictícia residual ativa; não se sabe se chave ou dados locais foram perdidos. Não presumir causa, não reexecutar exclusão sem identidade válida, não editar registro diretamente. Procedimento de recuperação, titularidade e suporte descrito em [auditoria 10.04–10.06](../25%20-%20ETAPA%2010.04%20A%2010.06%20-%20AUDITORIA%20E%20PENDENCIAS.md). 02.02 ainda não comprovado integralmente para produção; health produção 503, staging 200. Canal externo operacional e política final ainda a confirmar. Histórico anterior preservado.


## Procedimento operacional vigente proposto para liberação v1.3.3
- Em homologação, a exclusão assinada, confirmação remota estrita, revogação, preservação de valores e anonimização local foram aprovadas. Produção v1.2.0 não oferece o endpoint novo; não anunciar disponibilidade antes do deploy e verificação.
- Receber solicitações no contato privado indicado; registrar número interno de atendimento, data, ambiente e apenas dados necessários. Responder ao titular, confirmar método de titularidade proporcional. Nunca coletar chave privada, senha ou backup. Não aceitar ID isolada como prova.
- Com chave válida, orientar a exclusão autenticada pelo app, verificar confirmação, remoção e revogação sem expor IDs/chaves/logs. Em falha, preservar chave e estado pendente, retentar pelo mecanismo idempotente. Sem chave válida, encaminhar ao responsável para verificação humana e procedimento administrativo seguro aprovado; não editar JSON nem simular assinatura. Sem mecanismo autorizado, informar impedimento sem alegar exclusão concluída.
- Limitar retenção às finalidades de segurança, integridade de recompensas e obrigações aplicáveis; restringir acesso a registros de revogação e logs; revisar periodicamente necessidade. Definição dos prazos específicos, responsável e atendimento real dependem do controlador. Histórico Git, backups externos e cópias públicas não são apagados automaticamente.
- A política HTML do candidato foi alinhada ao fluxo condicional; a página externa não foi publicada/alterada nesta rodada. API GitHub do repositório de políticas retornou has_pages=false e arquivo público ainda anterior. Confirmar hospedagem HTTPS e atendimento antes de envio à loja.


## Canal externo de exclusão — decisão do proprietário (14/12/2026)

Adotar o e-mail de suporte do desenvolvedor como canal oficial de solicitações de exclusão de conta/dados e privacidade, sem novo sistema ou formulário. Reaproveitar seção pública existente, conforme orientação Google Play https://support.google.com/googleplay/android-developer/answer/13327111?hl=pt-BR.

Dados definidos para preenchimento posterior no Play Console:
- E-mail de suporte do aplicativo: sistemacodigolucrativo@gmail.com
- URL da política de privacidade: https://sistemacodigolucrativo.github.io/politicas_de_privacidade/qr-game-cash/
- URL de solicitação de exclusão de conta: https://sistemacodigolucrativo.github.io/politicas_de_privacidade/qr-game-cash/#exclusao

A seção id="exclusao" e link mailto com assunto de solicitação foram conferidos no HTML público versionado, blob 32083f5efbcee6a0505251cdc7b02cfa24a860b3. Implantação Pages previamente comprovada e disponibilidade da página confirmada pelo proprietário. Canal externo disponibilizado e definido, sem necessidade de nova implementação. A operação de atendimento por e-mail exige monitoramento e verificação proporcional da titularidade, sem solicitar senha, chave privada ou backup, e efetivação da exclusão de dados associados. A mera disponibilização do e-mail não comprova atendimento nem exclusão remota; não classificar a exclusão em produção como concluída. Campos do Play Console preparados, não preenchidos nem submetidos, pois não há acesso direto ao painel nesta sessão. Nenhuma alteração no código, na infraestrutura ou nos registros de usuários. Próximo ponto: confirmar disponibilidade do mecanismo de exclusão em produção sem repetir a homologação já aprovada em staging; qualquer deploy exige autorização específica. Assinatura/AAB ao final.
