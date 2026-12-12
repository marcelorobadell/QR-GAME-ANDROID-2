#!/usr/bin/env bash
set -euo pipefail

# QR CASH GAME — Rotina de Backup Criptografado MySQL (VPS Linux)
# Credenciais carregadas exclusivamente de variáveis de ambiente / .env no servidor.

BACKUP_DIR="${BACKUP_DIR:-/var/backups/qr_cash_game}"
DB_HOST="${DB_HOST:-127.0.0.1}"
DB_PORT="${DB_PORT:-3306}"
DB_DATABASE="${DB_DATABASE:?DB_DATABASE obrigatorio}"
DB_USERNAME="${DB_USERNAME:?DB_USERNAME obrigatorio}"
MYSQL_PWD="${DB_PASSWORD:?DB_PASSWORD obrigatorio}"
export MYSQL_PWD

mkdir -p "$BACKUP_DIR"
STAMP="$(date -u +%Y%m%dT%H%M%SZ)"
OUT_FILE="${BACKUP_DIR}/${DB_DATABASE}_${STAMP}.sql.gz"

mysqldump \
  --host="$DB_HOST" \
  --port="$DB_PORT" \
  --user="$DB_USERNAME" \
  --single-transaction \
  --routines \
  --triggers \
  --databases "$DB_DATABASE" | gzip -9 > "$OUT_FILE"

chmod 600 "$OUT_FILE"
find "$BACKUP_DIR" -type f -name "*.sql.gz" -mtime +14 -delete
echo "Backup concluido: $OUT_FILE"
