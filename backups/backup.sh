#!/bin/bash
# ============================================================
# 智慧大棚系统 — MySQL 全量定时备份脚本 (支持 GPG AES256 加密)
# ============================================================
set -euo pipefail

BACKUP_DIR="${BACKUP_DIR:-/backups/data}"
RETENTION_DAYS="${RETENTION_DAYS:-30}"
ENCRYPTION_KEY="${BACKUP_ENCRYPTION_KEY:-}"
TIMESTAMP=$(date +%Y%m%d_%H%M%S)
TEMP_DIR=$(mktemp -d)
trap 'rm -rf "$TEMP_DIR"' EXIT

MYSQL_HOST="${MYSQL_HOST:-mysql}"
MYSQL_PORT="${MYSQL_PORT:-3306}"
MYSQL_USER="${MYSQL_USER:-root}"
MYSQL_PASSWORD="${MYSQL_ROOT_PASSWORD:-}"
MYSQL_DB="${MYSQL_DATABASE:-greenhouse_db}"

mkdir -p "$BACKUP_DIR"

log_info()  { echo "[$(date +%H:%M:%S)] INFO  $*"; }
log_warn()  { echo "[$(date +%H:%M:%S)] WARN  $*"; }
log_error() { echo "[$(date +%H:%M:%S)] ERROR $*"; }

encrypt_and_checksum() {
    local plain_file="$1"
    local enc_file="${plain_file}.gpg"
    local checksum_file="${enc_file}.sha256"

    if [ -n "$ENCRYPTION_KEY" ]; then
        gpg --batch --yes --passphrase "$ENCRYPTION_KEY" \
            --symmetric --cipher-algo AES256 \
            -o "$enc_file" "$plain_file"
        rm -f "$plain_file"
        sha256sum "$enc_file" > "$checksum_file"
        log_info "已加密生成备份: $(du -h "$enc_file" | cut -f1)"
    else
        log_warn "BACKUP_ENCRYPTION_KEY 未设置，备份文件未加密"
        sha256sum "$plain_file" > "${plain_file}.sha256"
        log_info "已生成备份: $(du -h "$plain_file" | cut -f1)"
    fi
}

backup_mysql() {
    local plain_file="${TEMP_DIR}/mysql_${MYSQL_DB}_${TIMESTAMP}.sql.gz"
    log_info "备份 MySQL: ${MYSQL_DB} @ ${MYSQL_HOST} ..."
    if mysqldump \
        -h"$MYSQL_HOST" -P"$MYSQL_PORT" \
        -u"$MYSQL_USER" -p"$MYSQL_PASSWORD" \
        --single-transaction --routines --triggers \
        "$MYSQL_DB" | gzip > "$plain_file"; then
        encrypt_and_checksum "$plain_file"
        mv "$TEMP_DIR"/* "$BACKUP_DIR/" 2>/dev/null || true
        log_info "MySQL 备份完成"
    else
        log_error "MySQL 备份失败"
        return 1
    fi
}

cleanup_old_backups() {
    log_info "清理 ${RETENTION_DAYS} 天前的历史备份..."
    find "$BACKUP_DIR" -name "*.sql.gz*" -mtime "+${RETENTION_DAYS}" -delete 2>/dev/null || true
    find "$BACKUP_DIR" -name "*.gpg*" -mtime "+${RETENTION_DAYS}" -delete 2>/dev/null || true
}

backup_mysql
cleanup_old_backups
