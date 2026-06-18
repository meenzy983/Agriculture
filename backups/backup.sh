#!/bin/bash
# ============================================================
# 智慧大棚系统 — 数据库全量备份脚本 (加密版)
# 通过网络直连 MySQL + PostgreSQL/TimescaleDB + MaxKB PostgreSQL
# 备份文件使用 GPG AES256 加密，生成 SHA256 校验和
# ============================================================
set -euo pipefail

BACKUP_DIR="${BACKUP_DIR:-/backups/data}"
RETENTION_DAYS="${RETENTION_DAYS:-30}"
ENCRYPTION_KEY="${BACKUP_ENCRYPTION_KEY:-}"
TIMESTAMP=$(date +%Y%m%d_%H%M%S)
TEMP_DIR=$(mktemp -d)
trap 'rm -rf "$TEMP_DIR"' EXIT

# ---- 数据库连接配置（由 docker-compose 环境变量注入） ----
MYSQL_HOST="${MYSQL_HOST:-mysql}"
MYSQL_PORT="${MYSQL_PORT:-3306}"
MYSQL_USER="${MYSQL_USER:-root}"
MYSQL_PASSWORD="${MYSQL_ROOT_PASSWORD:-}"
MYSQL_DB="${MYSQL_DATABASE:-greenhouse_db}"

TSDB_HOST="${TSDB_HOST:-timescaledb}"
TSDB_PORT="${TSDB_PORT:-5432}"
TSDB_USER="${TSDB_USER:-greenhouse}"
TSDB_PASSWORD="${TSDB_PASSWORD:-}"

MAXKB_HOST="${MAXKB_HOST:-maxkb-db}"
MAXKB_PORT="${MAXKB_PORT:-5432}"
MAXKB_USER="${MAXKB_USER:-maxkb}"
MAXKB_PASSWORD="${MAXKB_DB_PASSWORD:-}"

mkdir -p "$BACKUP_DIR"

# ---- 颜色 ----
GREEN='\033[0;32m'
RED='\033[0;31m'
YELLOW='\033[1;33m'
NC='\033[0m'

log_info()  { echo -e "${GREEN}[$(date +%H:%M:%S)]${NC} $*"; }
log_warn() { echo -e "${YELLOW}[$(date +%H:%M:%S)]${NC} $*"; }
log_error(){ echo -e "${RED}[$(date +%H:%M:%S)] ERROR${NC} $*"; }

# ---- 加密并生成校验和 ----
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
        log_info "已加密: $(du -h "$enc_file" | cut -f1)"
    else
        log_warn "BACKUP_ENCRYPTION_KEY 未设置，备份文件未加密"
        sha256sum "$plain_file" > "${plain_file}.sha256"
        log_info "已生成: $(du -h "$plain_file" | cut -f1)"
    fi
}

# ---- 1. MySQL 备份 (greenhouse_db) ----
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

# ---- 2. TimescaleDB 备份 ----
backup_timescaledb() {
    export PGPASSWORD="$TSDB_PASSWORD"
    local DBS=("greenhouse_ts")
    for DB in "${DBS[@]}"; do
        local plain_file="${TEMP_DIR}/tsdb_${DB}_${TIMESTAMP}.sql.gz"
        log_info "备份 TimescaleDB: ${DB} @ ${TSDB_HOST} ..."
        if pg_dump \
            -h "$TSDB_HOST" -p "$TSDB_PORT" \
            -U "$TSDB_USER" -d "$DB" \
            --no-owner --no-acl | gzip > "$plain_file" 2>/dev/null; then
            encrypt_and_checksum "$plain_file"
        else
            log_warn "TimescaleDB ${DB} 跳过（数据库可能尚不存在）"
        fi
    done
    mv "$TEMP_DIR"/* "$BACKUP_DIR/" 2>/dev/null || true
}

# ---- 3. MaxKB PostgreSQL 备份 ----
backup_maxkb() {
    export PGPASSWORD="$MAXKB_PASSWORD"
    local plain_file="${TEMP_DIR}/maxkb_${TIMESTAMP}.sql.gz"
    log_info "备份 MaxKB PostgreSQL: maxkb @ ${MAXKB_HOST} ..."
    if pg_dump \
        -h "$MAXKB_HOST" -p "$MAXKB_PORT" \
        -U "$MAXKB_USER" -d maxkb \
        --no-owner --no-acl | gzip > "$plain_file" 2>/dev/null; then
        encrypt_and_checksum "$plain_file"
        mv "$TEMP_DIR"/* "$BACKUP_DIR/" 2>/dev/null || true
    else
        log_error "MaxKB 备份失败"
    fi
}

# ---- 4. 清理过期备份 ----
cleanup_old_backups() {
    log_info "清理 ${RETENTION_DAYS} 天前的备份..."
    find "$BACKUP_DIR" -name "*.sql.gz*" -mtime "+${RETENTION_DAYS}" -delete 2>/dev/null || true
    find "$BACKUP_DIR" -name "*.gpg*" -mtime "+${RETENTION_DAYS}" -delete 2>/dev/null || true
    local count=$(find "$BACKUP_DIR" -name "*.sql.gz*" -o -name "*.gpg*" 2>/dev/null | wc -l)
    local size=$(du -sh "$BACKUP_DIR" 2>/dev/null | cut -f1)
    log_info "当前保留 ${count} 个备份文件，占用 ${size}"
}

# ---- Main ----
log_info "============================================"
log_info "  智慧大棚数据库备份开始"
log_info "============================================"

backup_mysql
backup_timescaledb
backup_maxkb
cleanup_old_backups

log_info "============================================"
log_info "  备份完成！备份目录: ${BACKUP_DIR}"
log_info "============================================"
