#!/bin/bash
# ============================================================
# SSL Certificate Setup & Auto-Renewal Script
# 支持 certbot Docker (webroot 模式，无需停止 nginx)
# ============================================================
set -euo pipefail

SCRIPT_DIR="$(cd "$(dirname "$0")" && pwd)"
PROJECT_DIR="$(dirname "$SCRIPT_DIR")"
CERT_DIR="${PROJECT_DIR}/nginx/certs"
WEBROOT_DIR="${PROJECT_DIR}/certbot/www"
DOMAIN="${1:-}"

RED='\033[0;31m'
GREEN='\033[0;32m'
YELLOW='\033[1;33m'
NC='\033[0m'

log_info()  { echo -e "${GREEN}[INFO]${NC} $*"; }
log_warn() { echo -e "${YELLOW}[WARN]${NC} $*"; }
log_error(){ echo -e "${RED}[ERROR]${NC} $*"; }

INSTALL_CRON=false
STAGING=""
FORCE=""

usage() {
    echo "Usage: $0 <your-domain.com> [OPTIONS]"
    echo ""
    echo "Options:"
    echo "  --staging      使用 Let's Encrypt staging 环境测试（不消耗速率限制）"
    echo "  --force        强制续期"
    echo "  --install-cron 自动添加 crontab 续期任务"
    echo "  --webroot      使用 webroot 模式（不停止 nginx，默认开启）"
    echo ""
    echo "Prerequisites:"
    echo "  1. 域名 DNS 已指向本服务器 IP"
    echo "  2. nginx 已配置 /.well-known/acme-challenge/ location"
    echo ""
    echo "Example:"
    echo "  $0 greenhouse.example.com                        # 首次签发 (webroot)"
    echo "  $0 greenhouse.example.com --staging              # 测试签发"
    echo "  $0 greenhouse.example.com --install-cron         # 签发并安装续期 cron"
    exit 1
}

if [ -z "$DOMAIN" ]; then
    usage
fi

# Parse flags
for arg in "$@"; do
    case "$arg" in
        --staging) STAGING="--staging" ;;
        --force) FORCE="--force-renewal" ;;
        --install-cron) INSTALL_CRON=true ;;
        --webroot) ;; # default, no-op
        --help|-h) usage ;;
    esac
done

mkdir -p "$CERT_DIR" "$WEBROOT_DIR"

# ---- Method 1: certbot in Docker (webroot mode, no downtime) ----
setup_with_certbot_webroot() {
    log_info "使用 Docker certbot (webroot 模式) 签发证书..."
    log_info "无需停止 nginx — 通过 /.well-known/acme-challenge/ 验证"

    # Ensure webroot directory is writable by certbot container
    chmod 755 "$WEBROOT_DIR"

    docker run --rm \
        -v "${CERT_DIR}:/etc/letsencrypt" \
        -v "${WEBROOT_DIR}:/var/www/certbot" \
        certbot/certbot \
        certonly --webroot \
        -w /var/www/certbot \
        $STAGING \
        $FORCE \
        --non-interactive --agree-tos \
        --email "admin@${DOMAIN}" \
        -d "$DOMAIN"

    # certbot outputs to /etc/letsencrypt/live/<domain>/
    if [ -d "${CERT_DIR}/live/${DOMAIN}" ]; then
        cp "${CERT_DIR}/live/${DOMAIN}/fullchain.pem" "${CERT_DIR}/fullchain.pem"
        cp "${CERT_DIR}/live/${DOMAIN}/privkey.pem"   "${CERT_DIR}/privkey.pem"
        chmod 644 "${CERT_DIR}/fullchain.pem"
        chmod 600 "${CERT_DIR}/privkey.pem"
        log_info "证书已安装到 ${CERT_DIR}/"
        log_info "fullchain.pem + privkey.pem 已就绪，重启 nginx 生效"
    else
        log_error "证书签发失败，请检查域名 DNS 解析和 nginx 配置"
        return 1
    fi
}

# ---- Method 2: acme.sh ----
setup_with_acme_sh() {
    log_info "使用 acme.sh 签发证书..."

    if ! command -v acme.sh &>/dev/null; then
        log_info "安装 acme.sh..."
        curl https://get.acme.sh | sh -s email="admin@${DOMAIN}"
        # shellcheck disable=SC1091
        source ~/.bashrc 2>/dev/null || true
    fi

    # Use webroot mode
    ~/.acme.sh/acme.sh --issue \
        -d "$DOMAIN" \
        -w "$WEBROOT_DIR" \
        $STAGING \
        --force

    # Install to nginx certs directory
    ~/.acme.sh/acme.sh --install-cert -d "$DOMAIN" \
        --fullchain-file "${CERT_DIR}/fullchain.pem" \
        --key-file       "${CERT_DIR}/privkey.pem" \
        --reloadcmd      "docker restart greenhouse-nginx 2>/dev/null || systemctl reload nginx 2>/dev/null || true"

    chmod 644 "${CERT_DIR}/fullchain.pem"
    chmod 600 "${CERT_DIR}/privkey.pem"

    log_info "证书已安装，acme.sh 将自动在到期前续期"
}

# ---- Auto-renewal cron ----
setup_renewal_cron() {
    local certbot_cmd="0 3 1,15 * * cd ${PROJECT_DIR} && docker run --rm -v ${CERT_DIR}:/etc/letsencrypt -v ${WEBROOT_DIR}:/var/www/certbot certbot/certbot renew --webroot -w /var/www/certbot --quiet --post-hook 'docker restart greenhouse-nginx'"

    if [ "$INSTALL_CRON" = true ]; then
        log_info "正在安装 crontab 续期任务..."
        (crontab -l 2>/dev/null | grep -v "certbot/certbot renew"; echo "$certbot_cmd") | crontab -
        log_info "crontab 已添加：每月 1 日和 15 日凌晨 3:00 自动续期"
    else
        log_info "建议添加以下 crontab 实现自动续期（每月1日和15日凌晨3点）："
        echo ""
        echo "  $certbot_cmd"
        echo ""
        echo "或运行: $0 $DOMAIN --install-cron"
        echo ""
    fi
}

# ---- Main ----
log_info "============================================"
log_info "  SSL 证书签发工具 (webroot 模式)"
log_info "  域名: ${DOMAIN}"
log_info "  证书目录: ${CERT_DIR}"
log_info "  Webroot: ${WEBROOT_DIR}"
log_info "============================================"

if docker info &>/dev/null 2>&1; then
    setup_with_certbot_webroot
else
    setup_with_acme_sh
fi

setup_renewal_cron

log_info "============================================"
log_info "  证书签发完成！"
log_info "  重启 nginx 生效: docker restart greenhouse-nginx"
log_info "  浏览器访问: https://${DOMAIN}"
log_info "============================================"
