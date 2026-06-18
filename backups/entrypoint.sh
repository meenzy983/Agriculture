#!/bin/bash
# 备份容器入口 — 每日 2:00 AM 执行全量备份
set -e

echo "============================================"
echo "  智慧大棚 — 数据库备份容器已启动"
echo "  备份计划: 每日 02:00 (Asia/Shanghai)"
echo "  备份目录: ${BACKUP_DIR:-/backups/data}"
echo "============================================"

# 立即执行一次首次备份
echo "[$(date)] 执行首次备份..."
/backup.sh || echo "[$(date)] 首次备份失败（数据库可能尚未就绪）"

# 主循环：等待到凌晨 2 点执行
while true; do
    CURRENT_HOUR=$(date +%H)
    CURRENT_MIN=$(date +%M)

    # 在 02:00 到 02:05 之间执行备份
    if [ "$CURRENT_HOUR" = "02" ] && [ "$CURRENT_MIN" -lt "5" ]; then
        echo "[$(date)] 执行定时备份..."
        /backup.sh || echo "[$(date)] 备份失败"
        # 备份完成后休眠 10 分钟，避免重复执行
        sleep 600
    fi

    sleep 50
done
