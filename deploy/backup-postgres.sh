#!/usr/bin/env bash
# =============================================================================
# Finora Automated PostgreSQL Backup Script (SRS §13 / NFR-04)
# =============================================================================
# Creates a gzipped, timestamped pg_dump snapshot from the running
# finora-postgres-prod container and prunes backups older than RETENTION_DAYS.
#
# Usage:
#   ./deploy/backup-postgres.sh
#
# Suggested daily cron (02:00 UTC):
#   0 2 * * * /path/to/finora/deploy/backup-postgres.sh >> /var/log/finora-backup.log 2>&1
#
# Restore example:
#   gunzip -c ./backups/finora_YYYYMMDD_HHMMSSZ.sql.gz \
#     | docker exec -i finora-postgres-prod psql -U finora -d finora
# =============================================================================

set -euo pipefail

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
PROJECT_ROOT="$(cd "${SCRIPT_DIR}/.." && pwd)"

ENV_FILE="${ENV_FILE:-${PROJECT_ROOT}/.env.prod}"
if [[ -f "${ENV_FILE}" ]]; then
  set -a
  # shellcheck disable=SC1090
  source "${ENV_FILE}"
  set +a
fi

CONTAINER_NAME="${CONTAINER_NAME:-finora-postgres-prod}"
POSTGRES_DB="${POSTGRES_DB:-finora}"
POSTGRES_USER="${POSTGRES_USER:-finora}"
BACKUP_DIR="${BACKUP_DIR:-${PROJECT_ROOT}/backups}"
RETENTION_DAYS="${RETENTION_DAYS:-14}"

mkdir -p "${BACKUP_DIR}"

TIMESTAMP="$(date -u +%Y%m%d_%H%M%SZ)"
BACKUP_FILE="${BACKUP_DIR}/${POSTGRES_DB}_${TIMESTAMP}.sql.gz"

echo "[$(date -u +%FT%TZ)] Starting PostgreSQL backup for database '${POSTGRES_DB}'..."

docker exec "${CONTAINER_NAME}" \
  pg_dump --clean --if-exists --no-owner -U "${POSTGRES_USER}" "${POSTGRES_DB}" \
  | gzip -9 > "${BACKUP_FILE}"

# Verify non-empty gzip archive
if [[ ! -s "${BACKUP_FILE}" ]]; then
  echo "[$(date -u +%FT%TZ)] ERROR: Backup file is empty: ${BACKUP_FILE}" >&2
  rm -f "${BACKUP_FILE}"
  exit 1
fi
gzip -t "${BACKUP_FILE}"

SIZE_HUMAN="$(du -h "${BACKUP_FILE}" | awk '{print $1}')"
echo "[$(date -u +%FT%TZ)] Backup complete: ${BACKUP_FILE} (${SIZE_HUMAN})"

echo "[$(date -u +%FT%TZ)] Pruning backups older than ${RETENTION_DAYS} days..."
find "${BACKUP_DIR}" -type f -name "${POSTGRES_DB}_*.sql.gz" -mtime "+${RETENTION_DAYS}" -delete

echo "[$(date -u +%FT%TZ)] Done."
