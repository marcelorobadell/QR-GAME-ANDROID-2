# Backup integral QR Friends — homologado no roteiro funcional de 13/12/2026

- Backup de esquema 2 inclui chave ECDSA recuperável e eventos de indicação no envelope AES-256-GCM/PBKDF2. Senha de pelo menos 12 caracteres para chave recuperável.
- A chave ECDSA nova é gerada por JCA e guardada em arquivo privado noBackupFilesDir, cifrada em AES-GCM por chave não exportável no Android Keystore. A chave antiga continua utilizável; rotacione enquanto ela existir para migrar e depois exporte novo backup.
- Backup anterior sem chave privada não recupera uma chave perdida. Não há alteração no Worker nem no registro público.
- Restaurar arquivo com senha correta valida par ECDSA e chave pública; sincronizar depois confirma autenticação remota. O arquivo é uma credencial de acesso: quem possui arquivo e senha pode copiar a identidade. Rotação revoga backups de chaves antigas; exportar novamente após rotação. Não compartilhar. Sem garantia de uso exclusivo em um aparelho.
- Recuperação e sincronização com recompensa preservada foram aprovadas no teste físico 09 relatado pelo proprietário. Antes de publicar, revisar cenários negativos e matriz de dispositivos, revogação, segurança e conformidade. Uma credencial de recuperação separada, com revogação no servidor, permanece alternativa preferencial para produção.

- Código consolidado em main: `982068b9a685df05fbd6b7ee7eb2ce05a22d558f`; [CI pós-consolidação](https://github.com/dietasmilenares/QR-GAME-ANDROID-2/actions/runs/49158676776) aprovado. [Registro físico](18%20-%20HOMOLOGACAO%20FISICA%202026-12-13.md).
