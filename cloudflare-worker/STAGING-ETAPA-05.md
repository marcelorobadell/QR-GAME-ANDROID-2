# Etapa 05 — Preparação de staging (14/12/2026)

Estado: **EM ANDAMENTO; configuração proposta versionada, recursos reais não provisionados.** Autorização do proprietário restrita à etapa 05; não executar deploy do candidato nem chamar API mutante até etapa correspondente autorizada.

## Evidências e decisão técnica
Candidato v1.3.2, blob 7d0bab49294b8b0af9272e2d5c1e92ebe293552a, SHA-256 4cd64a5407d32b813b16d9dfb69feb34c354d41a1a3b6f093b5ae99016274548. Run 49359114795: 37/37 aprovados em simulação; 12 aprovações históricas preservadas. O arquivo existente dietasmilenares/json:main/qr-game/registry.test.json foi consultado sem alteração: blob 6b49f138dc6249aea4a334808c287d2098479995, schema 2, 9 usuários, 1 indicação, sem array deleted_users. Não presumir que os usuários são sintéticos. Não copiar, excluir ou alterar. Um token de Contents com escrita no repositório compartilhado não garante isolamento por caminho. Portanto a proposta é separar os dados num repositório privado exclusivo, evitando exposição de dados e permissões sobre o registro real. Consulta ao nome proposto retornou 404 (inexistente ou sem acesso); não declarar que foi criado.

## Configuração preparada
- Worker: qr-game-api-staging; classe RegistryState; binding RG_STATE dedicado. Não referenciar script/namespace de produção.
- Repositório proposto: dietasmilenares/qr-game-staging-data (privado), branch main, caminho qr-game/registry.test.json.
- Template inicial: staging/registry.seed.json, vazio, schema 2. Transferir ao repositório novo somente após verificar que está privado, vazio ou sem arquivo conflitante. Nenhum registro real será copiado. Contas sintéticas serão cadastradas no estágio de testes autorizado.
- wrangler.staging.toml: configuração declarada, sem secrets, com migração SQLite de classe nova, baseada nas orientações oficiais Cloudflare. Data de compatibilidade proposta 2026-12-14; validar com Wrangler antes de implantação. Não usar este arquivo em produção. Se o Worker/namespace já existir, parar e inspecionar migrações e isolamento antes de reutilizar.
- GITHUB_TOKEN: fine-grained PAT dedicado, somente repositório de staging, Contents read/write, Metadata read automático, expiração limitada; nenhum acesso de escrita a dietasmilenares/json ou repositório Android. Não enviar token ao ChatGPT, versionar ou expor em logs.
- TOMBSTONE_PEPPER: secret exclusivo de staging, aleatório com pelo menos 32 bytes de entropia, estável durante homologação. Não reutilizar segredo real.
- Sem rotas customizadas ou vínculos com produção. A URL workers.dev será validada na etapa 06/07, não presumida ativa.

## Ordem operacional
1. Proprietário cria repositório privado proposto, inicializado com README na main; concede acesso ao GitHub App já conectado se necessário. Ferramentas atuais permitem escrever arquivos em repositório existente, mas não criar repositório ou gerenciar secrets.
2. ChatGPT verifica visibilidade/branch/ausência de conflito e inicializa exclusivamente o JSON sintético vazio; confirma SHA e estado. Preserva repositório antigo.
3. Proprietário cria token fine-grained e armazena diretamente como secret de staging quando infraestrutura permitir, sem compartilhar valor.
4. Agente Cloudflare faz inventário administrativo e prepara recursos/configurações isoladas possíveis sem deploy: nome disponível, conta correta, ausência de associação à produção, estratégia do namespace novo SQLite, secrets e permissões. Se a criação do namespace/Worker depender da implantação, registrar a dependência e reservar para etapa 06; não implantar código nesta etapa.
5. ChatGPT verifica evidências administrativas sanitizadas e checklist do portão: repo privado, JSON válido, credencial exclusiva, alvo separado, DO/namespace separado ou criação prevista na migração inicial da etapa 06, configuração sem segredos, nenhum deployment de produção. Não considerar recurso efetivo comprovado apenas pelo TOML.

## Referências oficiais
- https://developers.cloudflare.com/workers/wrangler/configuration/
- https://developers.cloudflare.com/durable-objects/reference/durable-objects-migrations/
- https://developers.cloudflare.com/changelog/post/2026-07-09-restrict-new-kv-backed-namespaces/
- https://docs.github.com/en/authentication/keeping-your-account-and-data-secure/managing-your-personal-access-tokens
- https://docs.github.com/en/rest/authentication/permissions-required-for-fine-grained-personal-access-tokens

## Próximo passo
Aguardar criação do repositório privado e autorização/acesso de conexão, depois inicializar o registro vazio. Nenhum código Worker ou Android, registro existente, workflow, Cloudflare ou produção alterado nesta preparação. Nenhum teste repetido. Não iniciar etapa 06.

## Etapa 05 — repositório isolado inicializado (14/12/2026)
Proprietário confirmou criação de `dietasmilenares/qr-game-staging-data`. Consulta autenticada GitHub confirmou visibilidade privada, branch padrão main, permissão de escrita e repositório inicialmente vazio (404 com mensagem explícita de repositório vazio). A inicialização foi realizada pelo ChatGPT exclusivamente no novo repositório, sem necessidade de README prévio: commit `d5ddc884f2200b9b000d235b68820353483f5ecf`, arquivo [qr-game/registry.test.json](https://github.com/dietasmilenares/qr-game-staging-data/blob/main/qr-game/registry.test.json), blob Git `a38c006edd5dda8018946b8ac630f79809bca439`, idêntico ao modelo versionado staging/registry.seed.json. Releitura remota confirmou schema 2, zero usuários, zero indicações e zero tombstones. Registro antigo compartilhado não alterado; nenhum dado real copiado. Próximo passo: proprietário cria fine-grained PAT exclusivo desse repositório, Contents read/write, Metadata read, expiração limitada, sem compartilhar valor; depois configuração administrativa isolada do Cloudflare. Não houve deploy, alteração de código ou teste funcional. Etapa 05 em andamento; etapa 06 ainda não autorizada.


## Atualização vigente: execução real concluída
A arquitetura efetiva é Preview homologacao, não Worker separado. Consulte [resultado etapas 05–07](RESULTADO-HOMOLOGACAO-ETAPAS-05-07.md). O TOML histórico não deve ser executado. 33/33 testes reais aprovados no ambiente isolado; produção preservada. Próximo ponto: etapa 08 Android.
