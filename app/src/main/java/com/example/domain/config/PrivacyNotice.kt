package com.example.domain.config

/** Texto alinhado ao inventário de dados, revisável após integração real de publicidade. */
object PrivacyNotice {
  const val CONTACT_EMAIL = "sistemacodigolucrativo@gmail.com"
  const val DELETION_EMAIL_URI = "mailto:sistemacodigolucrativo@gmail.com?subject=QR%20Game%20Cash%20-%20Solicitacao%20de%20exclusao%20de%20conta"
  val body = """O QR Cash Game (QR Game Cash) é um jogo de economia virtual. QR Coin, U${'$'}-D e QR-XP não são dinheiro real, não são transferíveis entre jogadores e não podem ser sacados.

Dados locais: usuário, nome de exibição, hash de senha, carteira, notas fiscais, histórico, preferências e progresso são mantidos no dispositivo. Chaves fiscais são protegidas pelo cofre local; backups externos são criptografados e escolhidos pelo usuário. A câmera e o seletor de imagens servem à leitura fiscal. A validação é estrutural, não uma confirmação da SEFAZ.

QR Friends: para registrar e sincronizar a conta, são enviados ID numérico, chave pública ECDSA, ID do indicador quando informado e dados técnicos de autenticação. IDs, chaves públicas, relações de indicação e datas integram um registro público no GitHub. Não informe CPF, telefone ou outros dados pessoais como ID. Senha, chave privada, notas e saldos não são enviados a esse registro. A conexão usa HTTPS; o serviço Cloudflare/GitHub pode tratar IP e registros técnicos de conexão e segurança.

Publicidade: o aplicativo integra o Google Mobile Ads e a Plataforma de Mensagens aos Usuários (UMP). Quando a publicidade está habilitada, o Google pode tratar IP/localização aproximada, identificadores de publicidade e do dispositivo, interações com o aplicativo e anúncios e diagnósticos para publicidade, mensuração e prevenção de fraude. O SDK UMP apresenta as escolhas aplicáveis; quando a UMP exigir uma opção de revisão, gerencie-as em Configurações → Privacidade dos anúncios. A publicidade não é condição para utilizar as demais funcionalidades; assistir a anúncios recompensados é opcional e concede somente QR-XP, sem valor monetário ou transferência. Não fornecemos dados fiscais, saldos ou IDs QR Friends como parâmetros de segmentação. Consulte a política do Google: https://policies.google.com/privacy.

Retenção e exclusão: os dados locais ficam até exclusão da conta ou limpeza do armazenamento. Backups externos precisam ser apagados separadamente. O registro QR Friends é mantido enquanto necessário ao serviço de identidade/indicações; solicitações de exclusão remota serão analisadas pelo responsável, com verificação proporcional da titularidade, remoção dos dados associados e informação sobre retenções legais/segurança e limitações de cópias públicas. Excluir somente o armazenamento local não exclui o registro remoto. Para excluir a conta integralmente, use Segurança → Excluir conta e dados locais e remotos. A limpeza local ocorre após confirmação do servidor. Se a operação não estiver disponível ou a chave tiver sido perdida, utilize o contato de privacidade. Registros de revogação podem ser retidos para evitar reutilização indevida de IDs; históricos Git e cópias externas anteriores podem conservar dados. Não envie senhas, chaves privadas, backups ou documentos fiscais por e-mail.

Contato de privacidade: sistemacodigolucrativo@gmail.com. Direitos de acesso, correção e exclusão podem ser solicitados por esse canal. Nenhum sistema é absolutamente seguro. Atualização: 14/12/2026."""
}
