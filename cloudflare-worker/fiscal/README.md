# Conferência fiscal em homologação

A câmera e a importação leem o QR no aparelho. A chave identifica a nota. O total digitado ou presente no QR é declarado e não autoriza crédito. Ao enviar, o Android persiste o pedido e usa o serviço autenticado do QR Friends. Uma nova leitura seguida de envio consulta o mesmo pedido. Se o serviço estiver indisponível, o saldo permanece inalterado.

## Preparação do serviço

No ambiente de staging, vincule uma base D1 privada com o nome FISCAL_DB, aplique fiscal/schema.sql nessa base e publique o Worker dessa branch em staging. Mantenha a vinculação em todas as configurações de implantação posteriores, inclusive para processar exclusões. A chave fiscal e o valor declarado nunca devem ser adicionados ao registro público do GitHub.

## Revisão pelo operador autorizado

Na base privada, consulte os pedidos pendentes. Abra o portal oficial da UF/modelo, digite a chave e confira a correspondência, a situação autorizada, os eventos de cancelamento e o valor total. Para MG, consulte https://portalsped.fazenda.mg.gov.br/spedmg/nfce/Perguntas-Frequentes/respostas_i/index.html. Não copie o valor declarado para a aprovação. Se faltarem dados oficiais, mantenha a solicitação pendente. Para chaves disputadas, verifique o solicitante antes de atribuir o crédito.

Após conferência, execute a instrução parametrizada abaixo com os dados do pedido e o total oficial em centavos, usando acesso administrativo. Uma linha alterada confirma a aprovação. Zero linhas exige reconsultar o pedido. Conflito no índice único indica que a chave já recebeu aprovação.

```sql
UPDATE fiscal_claims SET confirmed_cents = ?
 WHERE claim_id = ? AND owner_hash = ? AND access_key = ?
   AND confirmed_cents IS NULL;
```

O aplicativo consulta o resultado ao reenviar a nota e registra o crédito na carteira em uma transação. O índice único protege as aprovações novas na mesma base, inclusive após exclusão da conta. Créditos históricos de versões anteriores não foram importados. A carteira continua no aparelho. Não há OCR nem consulta fiscal automática nessa versão.

## Verificação

Execute `python3 cloudflare-worker/fiscal/test_schema.py` para testar aprovações concorrentes, valor divergente, retenção e imutabilidade em SQLite. Teste em staging o ciclo completo de pendência, aprovação pelo total oficial e nova leitura em duas contas antes de liberar.

### Foto, prazo e notificações — 19/12/2026

O OCR latino é embarcado. A foto temporária é lida no aparelho. O aplicativo identifica a mesma chave pela impressão ou pelo QR, extrai um total rotulado e agenda a primeira consulta após 60 a 300 segundos. A entrega efetiva depende do Android, da rede e da aprovação pelo operador. O histórico exibe a pendência. Uma reapresentação no mesmo aparelho recebe aviso de recusa separado, preservando o pedido original. A base D1 arbitra conflitos entre instalações.

Em staging, aplicar novamente schema.sql e configurar o agendamento do Worker a cada minuto (`[triggers]` com `crons = ["* * * * *"]`). Definir o segredo FCM_SERVICE_ACCOUNT no Worker com a conta de serviço autorizada a enviar pelo Firebase Cloud Messaging HTTP v1. Configurar FIREBASE_ANDROID_STAGING no GitHub com o conteúdo do google-services.json para o applicationId de QA. O envio transporta apenas o identificador aleatório do pedido. O Android reconcilia o resultado pelo endpoint autenticado antes de notificar. Sem Firebase a tarefa persistente consulta o mesmo endpoint e gera notificação no aparelho. Não há liberação de saldo pelo temporizador.
