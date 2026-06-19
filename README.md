# 智慧大棚系统 - 部署指南

> 最后更新：2026-06-19

## 一、系统架构

```
┌──────────────────────────────────────────────────────────────┐
│                  Docker Compose Stack (13 容器)                │
│                                                               │
│  外部访问:                                                     │
│    https://<HOST>             → Nginx (SSL + 反向代理)        │
│    https://<HOST>/admin/      → MaxKB AI 助手 (nginx 代理)    │
│    https://<HOST>/grafana/    → Grafana 监控看板              │
│                                                               │
│  数据可视化: ECharts 原生看板（前端自渲染，无需 BI 容器）       │
│                                                               │
│  ┌──────────────────────────────────────────────────────────┐ │
│  │              Network: backend (bridge)                    │ │
│  │                                                          │ │
│  │  ┌────────┐ ┌────────┐ ┌────────┐ ┌────────┐ ┌───────┐ │ │
│  │  │ Nginx  │ │ Spring │ │  MySQL │ │ Mosq-  │ │ Redis │ │ │
│  │  │ :80/443│ │  Boot  │ │  :3306 │ │ uitto  │ │ :6379 │ │ │
│  │  │ :8081  │ │  :8080 │ │        │ │  :1883 │ │       │ │ │
│  │  └───┬────┘ └───┬────┘ └───┬────┘ └───┬────┘ └───┬───┘ │ │
│  │      │          │          │          │          │       │ │
│  │      │    ┌─────┴──────────┴──────────┴──────────┴───┐  │ │
│  │      │    │  TimescaleDB │ Simulator │  Backup       │  │ │
│  │      │    │  :5433       │ (Python)  │  (cron 2AM)   │  │ │
│  │      │    └──────────────┴───────────┴───────────────┘  │ │
│  │      │                                                   │ │
│  │      ├────→ greenhouse-maxkb:8080  (MaxKB AI 代理)       │ │
│  │      ├────→ greenhouse-grafana:3000 (Grafana 代理)       │ │
│  │      ├────→ greenhouse-prometheus:9090 (监控采集)        │ │
│  └──────┼───────────────────────────────────────────────────┘ │
│         │                                                     │
│  ┌──────┴───────────────────────────────────────────────────┐ │
│  │              Network: maxkb-net (bridge)                 │ │
│  │  ┌──────────┐  ┌──────────┐                              │ │
│  │  │  MaxKB   │  │ MaxKB-DB │  ← App 连接调用 AI API      │ │
│  │  │  :8080   │  │  :5432   │                              │ │
│  │  └──────────┘  └──────────┘                              │ │
│  └──────────────────────────────────────────────────────────┘ │
└──────────────────────────────────────────────────────────────┘
```

## 二、服务端口

| 服务 | 端口 | 绑定 | 说明 |
|------|------|------|------|
| Nginx | 80, 443 | 0.0.0.0 | SSL 终止 + 反向代理 |
| Nginx 内部 | 8081 | 127.0.0.1 | 内部 HTTP（MaxKB 工具调用） |
| Spring Boot | 8090 | 127.0.0.1 | 主业务 |
| Spring Boot Mgmt | 8088 | 127.0.0.1 | Actuator / Prometheus 指标 |
| Redis | 6379 | 127.0.0.1 | 缓存 + 死信队列 |
| MySQL | 3306 | 127.0.0.1 | 业务数据 |
| TimescaleDB | 5433 | 127.0.0.1 | 传感器时序 |
| MQTT | 1883 | 127.0.0.1 | IoT 消息 |
| MaxKB | 8080 | **127.0.0.1** | AI 助手（仅 nginx 代理访问） |
| Prometheus | 9090 | 127.0.0.1 | 监控采集 |
| Grafana | 3000 | 127.0.0.1 | 监控看板 |

## 三、快速启动

> **注意：AI 模型文件（`models/`）不在 Git 仓库中**，因为部分模型超过 GitHub 100MB 限制。
> 你需要从原始来源获取模型文件，放置到 `models/` 目录下，目录结构如下：
> ```
> models/
> ├── asr/          # 语音识别模型 (encoder/decoder.onnx, tokens.txt)
> ├── tts/          # 语音合成模型 (tts-models/, vocoder/, lib/)
> ├── wakeword/     # 唤醒词模型 (encoder/decoder/joiner.onnx, tokens.txt, keywords.txt)
> └── face/         # 人脸识别模型 (mtcnn/, insightface/, liveness/)
> ```
> 模型文件可以从项目原始来源或备份中获取。没有模型文件时，AI 语音和人脸功能不可用，但系统其他功能正常运行。

```bash
cd Agriculture-improved

# 1. 配置
cp .env.example .env && vim .env

# 2. 生成 MQTT 密码
docker run --rm eclipse-mosquitto:2 sh -c \
  'mosquitto_passwd -b -c /dev/stdout greenhouse <MQTT密码>' \
  > mosquitto/config/password.txt

# 3. 启动所有服务
docker compose up -d --build

# 4. 重建前端（修改前端代码后）
cd frontend && npm run build
```

## 四、环境变量 (.env)

| 分类 | 变量 | 说明 |
|------|------|------|
| 数据库 | `MYSQL_ROOT_PASSWORD` | MySQL 密码（需与数据卷一致） |
| | `TSDB_URL` `TSDB_USER` `TSDB_PASSWORD` | TimescaleDB |
| 安全 | `JWT_SECRET_KEY` | JWT 签名（`openssl rand -hex 32`） |
| | `KEYSTORE_PASSWORD` | SSL 证书密码 |
| 邮件 | `MAIL_HOST` `MAIL_USERNAME` `MAIL_PASSWORD` | SMTP 邮箱 |
| AI | `AGENT_APP_ID` `AGENT_API_KEY` | MaxKB 应用 Key |
| MQTT | `MQTT_USERNAME` `MQTT_PASSWORD` | MQTT 认证 |
| 缓存 | `REDIS_HOST` `REDIS_PORT` | Redis |
| 部署 | `SPRING_PROFILES_ACTIVE` | `dev` / `prod` |
| | `CORS_ALLOWED_ORIGINS` | 跨域白名单 |
| | `DOMAIN` | 域名（Let's Encrypt / Grafana 使用） |
| 监控 | `GRAFANA_ADMIN_PASSWORD` | Grafana 管理员密码 |
| 验证码 | `CAPTCHA_ENABLED` | 算术验证码开关（`true`/`false`，默认 `true`） |

## 五、数据库

| 数据库 | 引擎 | 用途 |
|--------|------|------|
| greenhouse_db | MySQL 8.0 | 业务配置、用户、设备绑定 |
| greenhouse_ts | TimescaleDB (PG15) | 传感器时序（7天压缩 + 90天保留） |
| maxkb | PostgreSQL 15 + pgvector | MaxKB 知识库 |

## 六、代码架构

```
com.greenhouse/
├── iot/              MQTT 网关 + 数据采集 + 事件驱动
│   └── event/        TimescaleDB 写入 / 告警检查 / 联动触发
├── control/          设备控制 + 联动规则引擎 + 阈值告警
│   ├── strategy/     规则执行引擎（时间窗口 + 滞回控制）
│   └── alarm/        阈值告警服务
├── auth/             用户认证 + 人脸识别 + 管理员控制 + 定时任务
├── dashboard/        大棚概览 + 传感器 + 报表 + 审计日志 + 告警 + 通知
├── ai/vosk/          ASR 语音识别 + TTS 合成 + 唤醒词 + AgentService
├── ai/vosk/controller/  AI 接口 + 文件上传
├── common/
│   ├── config/       拦截器 / CORS / Redis / TraceId / Metrics / WebSocket
│   ├── util/         JWT / MQTT Topic / AuditLogger
│   ├── entity/       MyBatis 实体（含 AuditLog/NotificationConfig）
│   ├── mapper/       MyBatis Mapper
│   └── dto/          Request/Response DTO
├── test/             单元测试 + 集成测试 (35+ 用例)
```

### 前端组件（Vue 3）
| 页面 | 路由 | 功能 |
|------|------|------|
| Login | `/login` | 账号/注册/人脸登录 |
| Home | `/home` | 仪表板（双模式） |
| Dashboard | `/dashboard` | 数据看板 + 导出 + 历史对比 |
| Overview | `/overview` | 大棚概览 |
| DeviceControl | `/device-control` | 设备控制 |
| DeviceBinding | `/device-binding` | 设备绑定 |
| Strategy | `/strategy` | 联动策略 |
| LinkageLog | `/linkage-log` | 联动日志 |
| Profile | `/profile` | 个人资料 + 人脸管理 + 通知配置 |
| AuditLog | `/audit-log` | 审计日志 |
| UserManage | `/admin/users` | 用户管理（管理员） |
| CameraMonitor | `/camera` | 摄像头监控 |
| ReportPage | `/report` | 数据报表 |

**数据流**：
```
MQTT → DeviceDataIngestService (落 MySQL)
           ↓ 发布 SensorDataEvent
    ┌──────┼──────┐
    ↓      ↓      ↓
  TSDB  Alarm  RuleEngine
 写入   检查    联动控制
```

## 七、AI 助手

### MaxKB 管理后台
- 直连：`http://<HOST>:8080/admin/`
- 账号：`admin` / `Admin@123`
- 模型：`deepseek-v4-flash`（DeepSeek API，model_name: `deepseek-chat`）

### AI 悬浮窗（右下角 🤖）
- 登录后出现，点击打开聊天面板
- **文字输入**：输入框打字 → 回车/点击发送 → WebSocket 流式回复
- **语音输入**：点击 🎙️ 按钮 → 唤醒词检测 → ASR 识别 → AI 回复 + TTS 播报
  - 打开面板时自动启动麦克风采集（有点击手势，不会被浏览器拦截）
  - 后端持续做唤醒词检测，检测到自动进入语音模式
- **文件上传**：点击 📎 按钮支持上传图片、PDF、Word、Excel、TXT（最大 20MB）
  - 上传到 `/api/agent/upload`，后端保存文件并返回确认
- WebSocket 断开时自动 fallback 到 REST API (`/api/agent/execute`)
- 退出登录自动断开 WebSocket 并释放麦克风

### MaxKB API Key 更新
MaxKB 重启后 API Key 可能变化，需同步更新 `.env` 中的 `AGENT_API_KEY`：
```bash
# 查询当前 Key
docker exec greenhouse-maxkb-db psql -U maxkb -d maxkb -t -A \
  -c "SELECT secret_key FROM application_api_key WHERE application_id = '019ebabf-775f-73a0-8202-08fed857fdfd';"

# 更新 .env 后重启 app
docker compose up -d app
```

### DeepSeek API Key 配置
登录 MaxKB 后台 → 系统设置 → 模型设置 → `deepseek-v4-flash` → 填入真实 Key → 测试连接

## 八、数据可视化看板

- **ECharts 原生看板**：Dashboard 页面内置（替代 Metabase），无额外容器
- **趋势图**：温度 / 湿度 / 光照 时序折线图（面积渐变）
- **设备状态**：横向柱状图（ON 绿 / OFF 红）
- **时段均值卡片**：温度 / 湿度 / 光照 / 土壤湿度 四指标均值
- **数据来源**：TimescaleDB → `/api/sensor/history?interval=5m|30m|hour|day`
- **自动刷新**：实时卡片 5 秒，图表 30 秒
- **时间范围**：1h / 6h / 24h / 7d 可切换，短时段自动用细粒度聚合
- **导出 CSV**：点击 📥 导出按钮，下载当前时段传感器数据
- **历史对比**：点击 📊 对比按钮，选择两个时段对比指标均值差异
- **图表工具栏**：每个图表支持保存为图片（PNG 2x）、查看数据视图

## 九、大棚管理

- **添加**：`POST /api/greenhouse` `{"greenhouseId":"gh_02","name":"2号大棚"}`
- **列表**：`GET /api/greenhouse/list`
- **删除**：`DELETE /api/greenhouse/{greenhouseId}`
- 概览（传感器状态）：`GET /api/overview`（已有缓存）

## 十、用户认证

- **人脸登录**：活体检测 → 特征比对 → JWT
- **账号密码**：BCrypt + JWT（12h 有效期），登录返回 `role` 字段
- **邮箱注册**：邮箱验证码 5 分钟 + 算术验证码 + 确认密码
- **登录保护**：连续 5 次失败锁定 15 分钟 + 算术验证码
- **忘记密码**：邮箱验证码重置（需先验证验证码）
- **个人资料**：登录后可修改昵称/密码

### 角色与权限
- 用户角色：`admin`（管理员）、`user`（普通用户）
- 管理员可通过左侧「用户管理」菜单进入管理后台
  - 查看所有用户（用户名/邮箱/角色/状态）
  - 修改用户角色
  - 启用/禁用用户（支持立即或定时执行）
  - 删除用户
  - 管理员不能操作自己的账号（防止误禁用）
- 免认证：`/api/auth/**` `/api/captcha/**` `/api/face/**` `/api/health` `/api/sensor/export`

### 算术验证码
- 自托管随机算式（如 `15 - 3 = ?`），答案存 Redis (5min TTL)
- 零外部依赖，零费用
- 覆盖：登录、注册、发送邮箱验证码
- 配置 `CAPTCHA_ENABLED=false` 可关闭

### API 速查
| 端点 | 方法 | 说明 | 需登录 |
|------|------|------|--------|
| `/api/captcha` | GET | 获取算术验证码 | 否 |
| `/api/captcha/verify` | POST | 校验验证码 | 否 |
| `/api/auth/send-code` | POST | 发送邮箱验证码 | 否 |
| `/api/auth/register` | POST | 注册 | 否 |
| `/api/auth/login` | POST | 登录（返回 role） | 否 |
| `/api/auth/reset-password` | POST | 忘记密码 | 否 |
| `/api/auth/profile` | PUT | 修改个人资料 | 是 |
| `/api/face/register` | POST | 人脸注册（multipart） | 否 |
| `/api/face/login` | POST | 人脸登录（multipart） | 否 |
| `/api/face/list` | GET | 已注册人脸列表 | 否 |
| `/api/face/remove` | POST | 删除人脸记录 | 可选 |
| `/api/audit/list` | GET | 审计日志（分页+筛选） | 是 |
| `/api/admin/users` | GET | 用户列表（管理员） | 是 |
| `/api/admin/users/{id}/role` | PUT | 修改角色（管理员） | 是 |
| `/api/admin/users/{id}/status` | PUT | 启用/禁用（支持定时） | 是 |
| `/api/admin/users/{id}` | DELETE | 删除用户（管理员） | 是 |
| `/api/warning/list` | GET | 告警列表（分页） | 是 |
| `/api/warning/{id}/acknowledge` | PUT | 确认告警 | 是 |
| `/api/warning/{id}/resolve` | PUT | 解决告警 | 是 |
| `/api/notification/list` | GET | 通知配置列表 | 是 |
| `/api/notification/save` | POST | 保存通知配置 | 是 |
| `/api/notification/{id}` | DELETE | 删除通知配置 | 是 |
| `/api/report/summary` | GET | 数据报表（日/周/月） | 是 |
| `/api/sensor/export` | GET | 导出传感器 CSV | 否 |
| `/api/agent/upload` | POST | 上传文件（multipart） | 是 |

## 十一、人脸管理

- **人脸注册**：Profile 页面 → 人脸管理 → 点击注册新人脸
  - 支持摄像头拍照或上传照片
  - 注册时需填写姓名（年龄可选）
  - 后端执行 MTCNN 检测 + InsightFace 特征提取 + 活体检测
- **人脸列表**：显示已注册的人脸（姓名/年龄/注册时间）
- **人脸删除**：可删除已注册的人脸记录
- **人脸登录**：Login 页面 → 人脸登录 → 摄像头拍照比对

## 十二、审计日志

- 查看所有操作记录（登录/设备控制/规则变更/人脸认证）
- 支持按类型、用户名、时间范围筛选
- 分页展示，每页 20 条
- 页面：左侧菜单「审计日志」(`/audit-log`)

## 十三、数据报表

- 支持日报/周报/月报三种粒度
- 展示温度、湿度、光照、土壤湿度的均值/最小/最大/中位数统计
- 数据来源：TimescaleDB 聚合查询
- 页面：左侧菜单「数据报表」(`/report`)

## 十四、摄像头监控

- 管理 IP 摄像头列表（名称 + 流地址）
- 四列网格展示，支持双击全屏
- 摄像头配置保存在浏览器 localStorage（无需后端）
- 页面：左侧菜单「摄像头监控」(`/camera`)

## 十五、告警通知

- 支持邮件和 Webhook 两种通知方式
- 配置位置：Profile 页面 → 告警通知
- Webhook 自动 POST JSON 到指定 URL（含告警 ID/设备/内容/时间）
- 告警产生时异步发送所有已启用的通知

## 十六、IoT 模拟器

- 上报间隔：2 秒
- 指标：温度(15-40°C)、湿度(20-95%)、光照(0-1500)、土壤湿度(10-80%)
- 设备：补光灯(Light)、风扇(Motor)、水泵(Pump)、遮阳帘(Curtain)
- Topic：`greenhouse/{id}/data`、`greenhouse/+/command`

## 十七、告警管理

- 阈值告警 → WebSocket 实时推送 + 数据库持久化
- 状态流转：`active` → `acknowledged` → `resolved`
- API：`GET /api/warning/list` `POST /api/warning/{id}/acknowledge` `POST /api/warning/{id}/resolve`

## 十八、规则引擎

联动规则支持条件格式：
```json
{
  "logic": "AND",
  "items": [{"indicator": "Temperature", "operator": ">", "value": 30}],
  "duration": 5,
  "hysteresis": {"offValue": 26, "indicator": "Temperature"}
}
```
- `duration`: 连续满足 N 次才触发（防抖动）
- `hysteresis`: 开/关不同阈值（防频繁切换）

## 十九、数据可靠性

| 机制 | 说明 |
|------|------|
| 双写 | MySQL (同步) + TimescaleDB (异步) |
| 死信队列 | TSDB 写入失败 → Redis `dlq:tsdb`，TTL 7天 |
| 备份 | 每日 2:00 全量备份 MySQL + TSDB + MaxKB |
| 压缩 | TimescaleDB 7天自动压缩 |
| 清理 | TimescaleDB 90天自动删除 |

## 二十、Ngrok 内网穿透

```bash
# 启动（需先在 .env 配置 NGROK_AUTHTOKEN）
docker compose up -d ngrok

# 查看公网地址
docker logs greenhouse-ngrok 2>&1 | grep -oP 'url=https://[a-zA-Z0-9-]+\.ngrok-free\.\w+'
```

穿透走 nginx:8081 内部 HTTP 端口，可以访问 API 和 WebSocket。MaxKB 管理后台需直连宿主机 8080 端口。

## 二十一、SSL 证书

```bash
# 开发环境（自签名）
openssl req -x509 -nodes -days 365 -newkey rsa:2048 \
  -keyout nginx/certs/privkey.pem -out nginx/certs/fullchain.pem \
  -subj "/CN=localhost"

# 生产环境（Let's Encrypt）
bash certbot/setup.sh your-domain.com
```

生产环境 `greenhouse.p12` 通过 volume 挂载，不打包在 JAR 内。

## 二十二、内存规划

| 容器 | Limit | 说明 |
|------|-------|------|
| app | 1.75 GB | JVM -Xmx1g + ONNX 模型 |
| maxkb | 2 GB | MaxKB Django + Celery + Redis |
| mysql | 512 MB | buffer pool |
| timescaledb | 512 MB | shared_buffers |
| redis | 192 MB | maxmemory 128MB |
| prometheus | 256 MB | TSDB 30天保留 |
| grafana | 256 MB | 仪表板渲染 |
| 其他 | ~1.5 GB | MQTT/Nginx/备份/模拟器等 |
| **合计** | **~6 GB** | 宿主机建议 ≥ 8 GB |

> MaxKB 1G 内存时会频繁 OOM 崩溃，已调整为 2G。

## 二十三、安全加固清单

| 项目 | 状态 |
|------|------|
| 密钥 .env 管理、不入 Git | ✅ |
| MySQL/MQTT/Redis/TimescaleDB/MaxKB 仅 127.0.0.1 | ✅ |
| MaxKB 管理后台端口收紧（仅 nginx 代理访问） | ✅ |
| WebSocket CORS 从环境变量读取 | ✅ |
| MQTT 账号密码认证 | ✅ |
| 人脸登录含活体检测 | ✅ |
| Swagger 仅 dev profile 启用 | ✅ |
| SQL 初始化幂等（CREATE IF NOT EXISTS） | ✅ |
| SSL 密钥 volume 挂载 | ✅ |
| MQTT 统一客户端（MqttGateway） | ✅ |
| Python 工具凭据走环境变量 | ✅ |
| 设备支持 Light/Motor/Pump/Curtain 四种 | ✅ |
| 数据看板 ECharts 原生渲染（替代 Metabase） | ✅ |
| HSTS / CSP / Referrer-Policy 安全头 | ✅ |
| nginx 版本号隐藏 | ✅ |
| 全局速率限制（认证 5次/分，API 60次/分） | ✅ |
| 结构化日志 + 请求 traceId 追踪 | ✅ |
| 操作审计日志（登录/设备控制/规则变更） | ✅ |
| 核心业务单元测试 + 集成测试（35+ 用例） | ✅ |
| Prometheus + Grafana 监控 + 告警规则 | ✅ |
| 注册强制邮箱验证码 | ✅ |
| 密码复杂度校验（8位+大小写+数字） | ✅ |
| 登录失败 5 次锁定 15 分钟 | ✅ |
| Prompt Injection 基础防护 | ✅ |
| 设备名白名单校验 | ✅ |
| 容器 no-new-privileges 安全加固 | ✅ |
| nginx 只读根文件系统 | ✅ |
| 备份 GPG AES256 加密 + SHA256 校验 | ✅ |
| GitHub Actions CI（后端测试 + 前端构建） | ✅ |
| 算术验证码（自托管，零成本，覆盖登录/注册/发码） | ✅ |

## 二十四、监控与告警

### Prometheus
- 直连：`http://127.0.0.1:9090`
- 指标采集：Spring Boot Actuator `/actuator/prometheus`（端口 8088）
- 数据保留：30 天
- 告警规则：`prometheus/alert_rules.yml`

### Grafana
- 访问：`https://<HOST>/grafana/`（nginx 代理）或直连 `http://127.0.0.1:3000`
- 默认账号：`admin` / `${GRAFANA_ADMIN_PASSWORD}`
- 预置仪表板：智慧大棚监控（HTTP 速率、JVM 内存、传感器入库、告警检查、登录尝试）

### 告警规则
| 告警 | 条件 | 级别 |
|------|------|------|
| ServiceDown | 应用不可达 > 1min | critical |
| HighErrorRate | HTTP 5xx > 0.1/s | critical |
| HighJvmMemoryUsage | 堆内存 > 90% | warning |
| HighLoginFailureRate | 登录失败 > 5/s | warning |

## 二十五、开发调试

```bash
# 编译后端 JAR（需 Maven 容器，首次会下载依赖，后续秒级）
docker run --rm -v "$PWD/greenhouse":/app -w /app \
  -v /tmp/m2repo:/root/.m2/repository \
  maven:3.9-eclipse-temurin-21 mvn package -DskipTests -B

# 热替换 JAR 到运行容器（不需 docker compose build，10 秒完成）
docker cp greenhouse/target/greenhouse-v2-1.0.0.jar greenhouse-app:/app/app.jar
docker restart greenhouse-app

# 重建前端
cd frontend && npm run build

# 运行测试
cd greenhouse && mvn test

# 查看日志
docker logs -f greenhouse-app
docker logs -f greenhouse-maxkb

# 测试 API
TOKEN=$(curl -sk "https://localhost/api/auth/login" \
  -X POST -H 'Content-Type: application/json' \
  -d '{"username":"admin","password":"admin123"}' | python3 -c "import sys,json;print(json.load(sys.stdin)['token'])")
curl -sk "https://localhost/api/agent/execute" \
  -X POST -H "Content-Type: application/json" \
  -H "Authorization: Bearer $TOKEN" \
  -d '{"text":"你好"}'
```

### nginx 配置要点
- HTTPS 443 使用 nginx 直接 `try_files` 服务前端静态文件（不走后端 SPA fallback），避免绑定挂载失效导致 500
- API `/api/` 通过 `proxy_pass` 代理到后端，分离了静态和动态路由
- HTTP 8081 server 使用 `$backend_upstream` 代理，配合 `resolver 127.0.0.11 valid=10s` 动态解析
- WebSocket `/ws/voice` / `/ws/sensor` 走 `/ws/` location，已配置 Upgrade 头
- MaxKB API 通过正则 location 分流到 MaxKB 容器

### MQTT 数据流
- MQTT topic: `greenhouse/+/data`（模拟器 `simulator.py` 发布到此 topic）
- 后端 `MqttGateway` 订阅 → `DeviceDataIngestService` 入库 → 发布 `SensorDataEvent`
- `AlarmChecker` 监听事件 → 推送 WebSocket + 阈值告警 + Redis 缓存
- 前端 Dashboard 优先走 WebSocket 实时推送，不可用时自动回退到 5 秒 HTTP 轮询

## 二十六、备份策略

- 每日 2:00 全量备份（MySQL + TimescaleDB + MaxKB）
- 支持 GPG AES256 加密（设置 `BACKUP_ENCRYPTION_KEY` 环境变量启用）
- 每个备份文件自动生成 `.sha256` 校验和
- 保留 30 天，自动清理

### 恢复备份
```bash
# 解密（如已加密）
gpg --decrypt mysql_greenhouse_db_20260617_020000.sql.gz.gpg > backup.sql.gz

# 导入 MySQL
gunzip < backup.sql.gz | docker exec -i greenhouse-mysql mysql -u root -p"${MYSQL_ROOT_PASSWORD}" greenhouse_db
```

## 二十七、CI/CD

GitHub Actions 自动运行：
- **后端**：Java 21 + Maven 测试（push/PR 到 main）
- **前端**：Node 20 + Vite 构建

配置文件：`.github/workflows/ci.yml`

## 二十八、常见问题

**Q: AI 悬浮窗打不开？**
A: 确认已登录（悬浮球只在登录后显示）。登录后若仍不出现，刷新页面（Ctrl+Shift+R）。

**Q: AI 回复无响应？**
1. 检查 MaxKB 是否存活：`curl http://localhost:8080/admin/`
2. 检查 MaxKB 内存：`docker stats greenhouse-maxkb --no-stream`（内存超 80% 会 OOM）
3. 检查 MaxKB API Key 是否匹配 `.env` 中的 `AGENT_API_KEY`
4. 如 MaxKB 崩溃：`docker compose restart maxkb`

**Q: MaxKB 页面空白 / 崩溃？**
A: 老配置 MaxKB 仅 1G 内存，频繁 OOM。现已改为 2G。确认 `docker-compose.yml` 中 `maxkb.deploy.resources.limits.memory: 2G`。

**Q: 语音唤醒不工作？**
A: 点击悬浮球打开面板 → 点击 🎙️ 按钮启用语音。浏览器需要 HTTPS 才能访问麦克风。

**Q: 通过 ngrok 穿透时语音用不了？**
A: ngrok 免费版可能限制 WebSocket 大流量（音频持续上传约 88KB/s）。局域网直连不受影响。

**Q: app 容器重启后 nginx 返回 502？**
A: nginx 缓存了旧容器 IP。`docker compose restart nginx` 或等 10 秒 resolver 自动更新。

**Q: 管理员账号是什么？**
A: 默认管理员 `admin` / `admin123`，登录后侧边栏会显示「用户管理」入口。普通用户看不到。

**Q: 管理员不小心禁用了自己怎么办？**
A: 无法禁用自己——后端有 `id.equals(currentUserId)` 检查保护。如需恢复其他管理员误禁：`docker compose exec mysql mysql -uroot -p${MYSQL_ROOT_PASSWORD} greenhouse_db -e "UPDATE sys_user SET is_active=1 WHERE username='xxx';"`

**Q: 审计日志在哪里看？**
A: 左侧菜单「审计日志」（`/audit-log`），支持按类型/用户/时间筛选。

**Q: 数据怎么导出？**
A: Dashboard 页面点击 📥 按钮导出 CSV。也支持 ECharts 图表工具栏保存为图片。

**Q: AI 聊天支持上传文件吗？**
A: 支持。点击输入框左侧的 📎 按钮上传图片或文档（最大 20MB）。

**Q: 摄像头监控怎么用？**
A: 左侧菜单「摄像头监控」→ 点击右上角「+ 添加摄像头」→ 输入名称和流地址。配置保存在浏览器本地。
