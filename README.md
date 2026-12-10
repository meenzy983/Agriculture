# VERDANT · 智慧温室精密环控平台 — 架构与部署指南

> 最后更新：2026-12-10

## 一、系统架构（高密轻量版：默认 6 核心容器，常驻内存 ~1.1 GB）

```
┌──────────────────────────────────────────────────────────────┐
│            Docker Compose Core Stack (默认 6 容器)            │
│                                                               │
│  外部访问:                                                     │
│    https://<HOST>             → Nginx (SSL + 前端 SPA 托管)   │
│    https://<HOST>/api/        → Spring Boot 主业务 + 内置 AI  │
│    https://<HOST>/ws/         → 实时传感器 + 离线语音通道      │
│    https://<HOST>/grafana/    → Grafana 看板 (可选 Profile)   │
│                                                               │
│  ┌──────────────────────────────────────────────────────────┐ │
│  │              Network: backend (bridge)                    │ │
│  │                                                          │ │
│  │  ┌────────┐ ┌──────────┐ ┌────────┐ ┌────────┐ ┌───────┐ │ │
│  │  │ Nginx  │ │  Spring  │ │ MySQL  │ │ Mosq-  │ │ Redis │ │ │
│  │  │ :80/443│ │   Boot   │ │ 8.0    │ │ uitto  │ │ 7     │ │ │
│  │  │ 64MB   │ │  (内置AI │ │ 320MB  │ │ 64MB   │ │ 96MB  │ │ │
│  │  └───┬────┘ │ +人脸语音)│ └────────┘ └────────┘ └───────┘ │ │
│  │      │      └──────────┘                                  │ │
│  │      │      ┌────────────┐                                │ │
│  │      │      │ Simulator  │  按需可选 Profile:             │ │
│  │      │      │  64MB      │  • monitoring (Prom + Grafana) │ │
│  │      │      └────────────┘  • ops        (MySQL 加密备份) │ │
│  │                             • tunnel     (Ngrok 穿透)     │ │
│  └──────────────────────────────────────────────────────────┘ │
└──────────────────────────────────────────────────────────────┘
```

## 二、服务端口

| 服务 | 端口 | 绑定 | 启动方式 | 说明 |
|------|------|------|----------|------|
| Nginx | 80, 443 | `0.0.0.0` | 默认核心 | SSL 终止 + 前端 SPA 静态托管 + API/WS 反向代理 |
| Nginx 内部 | 8081 | `127.0.0.1` | 默认核心 | 内部 HTTP 端点（供可选隧道穿透使用） |
| Spring Boot | 8090 → 8080 | `127.0.0.1` | 默认核心 | 主业务 API + 内置 AI 智能体 + 人脸识别 + 离线语音 |
| Spring Boot Mgmt | 8088 | `127.0.0.1` | 默认核心 | Actuator 健康检查与 Prometheus 指标 |
| MySQL 8.0 | 3306 | `127.0.0.1` | 默认核心 | 统一业务配置、用户权限与滚动传感器数据存储 |
| Redis 7 | 6379 | `127.0.0.1` | 默认核心 | 实时传感器/概览缓存 + 图形验证码存储 |
| Mosquitto MQTT | 1883 | `127.0.0.1` | 默认核心 | 物联网传感器采集与控制指令分发 |
| Prometheus | 9090 | `127.0.0.1` | `--profile monitoring` | 可选监控指标采集 |
| Grafana | 3000 | `127.0.0.1` | `--profile monitoring` | 可选系统性能监控看板 |

## 三、快速启动

> **注意：本地 AI 模型文件（`models/`）不在 Git 仓库中**（部分模型超过 GitHub 100MB 限制）。
> 请将模型文件放置到项目根目录 `models/` 下，目录结构如下：
> ```
> models/
> ├── asr/          # 离线语音识别模型 (encoder/decoder.onnx, tokens.txt)
> ├── tts/          # 离线语音合成模型 (tts-models/, vocoder/, lib/)
> ├── wakeword/     # 唤醒词模型 (encoder/decoder/joiner.onnx, tokens.txt, keywords.txt)
> └── face/         # 人脸识别与活体检测模型 (mtcnn/, insightface/, liveness/)
> ```
> 未挂载 `models/` 时，本地离线语音与人脸识别自动跳过，其余环控业务与内置 AI 文字问答均可正常运行。

```bash
# 1. 初始化环境变量
cp .env.example .env && vim .env

# 2. 生成 MQTT 认证密码（首次部署）
docker run --rm eclipse-mosquitto:2 sh -c \
  'mosquitto_passwd -b -c /dev/stdout greenhouse <MQTT密码>' \
  > mosquitto/config/password.txt

# 3. 构建前端静态资源
cd frontend && npm install && npm run build && cd ..

# 4. 启动默认 6 容器精简核心栈（清理历史废弃容器建议加 --remove-orphans）
docker compose up -d --build --remove-orphans

# （可选）按需启动监控 / 定时备份 / 内网穿透
docker compose --profile monitoring up -d
docker compose --profile ops up -d
docker compose --profile tunnel up -d
```

## 四、环境变量 (.env)

| 分类 | 变量 | 说明 |
|------|------|------|
| 数据库 | `MYSQL_ROOT_PASSWORD` | MySQL root 密码（需与数据卷一致） |
| | `MYSQL_DATABASE` | 数据库名（默认 `greenhouse_db`） |
| | `SENSOR_RETENTION_DAYS` | 传感器历史报文自动保留天数（默认 `30`） |
| 安全 | `JWT_SECRET_KEY` | JWT 签名密钥（建议 `openssl rand -hex 32`） |
| | `KEYSTORE_PASSWORD` | 后端 PKCS12 SSL 证书密码 |
| | `CAPTCHA_ENABLED` | 图形验证码开关（`true`/`false`，默认 `true`） |
| 内置 AI | `LLM_API_URL` | OpenAI 兼容大模型接口地址（默认 `https://api.deepseek.com/v1`） |
| | `LLM_API_KEY` | 大模型 API Key（留空则自动使用内置离线环控语义引擎兜底） |
| | `LLM_MODEL` | 模型名称（默认 `deepseek-chat`，支持千问/Moonshot/OpenAI 等） |
| 本地模型 | `VOSK_ASR_ENABLED` / `VOSK_TTS_ENABLED` / `VOSK_WAKEWORD_ENABLED` | 离线语音识别、合成与唤醒词开关（默认 `true`） |
| MQTT | `MQTT_USERNAME` / `MQTT_PASSWORD` | MQTT Broker 账号与密码 |
| 邮件 | `MAIL_HOST` / `MAIL_PORT` / `MAIL_USERNAME` / `MAIL_PASSWORD` | SMTP 邮箱（用于注册验证码与告警邮件推送） |
| 部署 | `SPRING_PROFILES_ACTIVE` | `dev` / `prod`（生产建议设为 `prod` 关闭 Swagger） |
| | `CORS_ALLOWED_ORIGINS` | 跨域白名单 |
| | `DOMAIN` | 域名（Let's Encrypt / Grafana 使用） |
| 可选模块 | `GRAFANA_ADMIN_PASSWORD` / `BACKUP_ENCRYPTION_KEY` / `NGROK_AUTHTOKEN` | 对应 `monitoring` / `ops` / `tunnel` Profile |

## 五、数据存储与缓存设计

| 组件 | 引擎 | 用途 |
|------|------|------|
| `greenhouse_db` | MySQL 8.0（内存调优版） | 统一存储大棚主表、设备绑定、传感器历史数据、联动/定时/阈值规则、用户权限与审计日志；复合索引 `(greenhouse_id, received_time)` 支撑多粒度聚合查询，每日 03:30 自动滚动清理超期数据 |
| `redis` | Redis 7 Alpine (`64MB` 上限) | 缓存最新传感器快照（5s TTL，读请求零穿透数据库）、温室总览列表（10s TTL）与图形验证码（5min TTL） |

## 六、代码架构

### 后端模块（Spring Boot 3.2 + Java 21）
```
com.greenhouse/
├── config/           拦截器 / CORS / Redis / 限流 / 异步线程池 / Sherpa-ONNX 语音配置
├── controller/       大棚概览 / 传感器 / 设备控制与绑定 / 策略与阈值 / 认证与人脸 / 内置 AI / 报表 / 审计 / 管理后台
├── mqtt/             MqttGateway 统一客户端订阅与指令下发
├── event/            SensorDataEvent 事件驱动 → AlarmChecker (告警 + WS推送 + Redis缓存) / RuleEngineTrigger (联动控制)
├── service/impl/     核心业务实现（含 AgentServiceImpl 内置工具调用智能体、SensorServiceImpl 多粒度时序聚合、RuleExecutionEngineImpl 滞回防抖规则引擎、FaceRecServiceImpl 人脸活体识别）
├── task/             定时禁用用户任务 + SensorDataCleanupTask 历史传感器数据滚动清理
├── websocket/        SensorWebSocketHandler (实时遥测推送) + VoiceWebSocketHandler (离线唤醒/ASR/TTS 语音流交互)
└── test/             54 项单元测试 + H2 集成测试
```

### 前端页面与设计体系（Vue 3 + Vite + ECharts 按需分包）

采用 **VERDANT · 精密植物工坊（Swiss Agritech Precision）** 设计系统，默认提供温润护眼的**晨曦浅色**主题，顶栏支持一键切换**夜巡深色**主题，全站采用统一线性 SVG 矢量图标（`UiIcon.vue`）与非阻塞通知（`useToast.js`）：

| 页面组件 | 路由 | 功能说明 |
|----------|------|----------|
| `Login.vue` | `/login` | 分屏式植物工坊视觉展示 + 账号登录 / 邮箱注册 / 活体人脸登录 / 找回密码 + 图形验证码 |
| `Home.vue` | `/home` | 态势总览中枢：集群健康度圆环、核心 KPI、温室实时矩阵（四维指标 + 四路执行器）、活跃告警一键确认/消警 |
| `Dashboard.vue` | `/dashboard` | 环境遥测看板：四项微气候指标舒适度评估、主题自适应 ECharts 曲线（1h/6h/24h/7d）、CSV 导出与双时段对比 |
| `Overview.vue` | `/overview` | 温室矩阵管理：在线/离线/告警状态筛选、新建与移除温室舱室、快速跳转看板或控制台 |
| `DeviceControl.vue` | `/device-control` | 现场设备控制台：顶部实时微气候上下文 + 补光灯 / 环流风机 / 滴灌水泵 / 遮阳帘工业触感开关 |
| `Strategy.vue` | `/strategy` | 三合一策略与阈值中心：**环境联动规则**（支持持续防抖与滞回恢复）+ **Cron 定时任务** + **安全越界阈值规则** |
| `LinkageLog.vue` | `/linkage-log` | 运行与告警日志：自然中文联动触发轨迹 + 历史阈值告警筛选与闭环处置 |
| `DeviceBinding.vue` | `/device-binding` | 设备拓扑绑定：采集节点与执行控制器同温室舱室的映射绑定与解绑 |
| `CameraMonitor.vue` | `/camera` | 视频巡检矩阵：支持 HTTP/MJPEG/MP4 实时预览与 RTSP 台账，双击全屏监看 |
| `ReportPage.vue` | `/report` | 统计报表：日 / 周 / 月四维环境指标均值、极小值、中位数、极大值及区间可视化 |
| `AuditLog.vue` | `/audit-log` | 安全审计：登录鉴权、设备控制、策略变更、人脸认证留痕检索与分页 |
| `UserManage.vue` | `/admin/users` | 成员与权限（管理员）：角色分配、即时启停与计划时间自动启停 |
| `Profile.vue` | `/profile` | 账户与安防设置：昵称与密码修改、活体人脸特征录入与注销、SMTP 邮件 / Webhook 告警订阅 |

**核心数据流**：
```
MQTT 上报 (2s/次) → DeviceDataIngestService (落 MySQL device_data)
                         ↓ 发布 SensorDataEvent
               ┌─────────┴─────────┐
               ↓                   ↓
         AlarmChecker       RuleEngineTrigger
  (WS 实时推送 + 阈值告警     (防抖 + 滞回条件评估
   + 刷新 Redis 5s 缓存)      → 自动下发 MQTT 指令)
```

## 七、内置轻量级 AI 智能体与离线语音

系统已彻底移除重型外部知识库容器（省去 ~2.5GB+ 内存），由 Spring Boot 内置的 `AgentServiceImpl` 直接提供智能问答与环控操作：

1. **云端大模型 + 进程内原生工具调用（配置 `LLM_API_KEY` 后生效）**
   - 兼容所有 OpenAI 格式接口（默认 DeepSeek `https://api.deepseek.com/v1` + `deepseek-chat`）。
   - 内置 4 个原生 Function Calling 工具，直接在 JVM 内存内调用业务 Service（零 HTTP 绕行、毫秒级响应）：
     - `get_greenhouse_overview`：获取全部温室在线状态、实时温湿度与告警标志
     - `get_sensor_data`：获取指定温室四维传感器读数与四路执行器状态
     - `control_device`：远程开关补光灯 (`Light`)、环流风机 (`Motor`)、滴灌水泵 (`Pump`)、遮阳帘 (`Curtain`)
     - `get_active_warnings`：查询当前未闭环的活跃阈值告警
2. **零外部依赖离线兜底引擎（未填 `LLM_API_KEY` 或断网演示时自动生效）**
   - 内置中文农艺环控语义解析，可直接识别「查看所有大棚状态」「查询 1 号大棚温湿度」「打开 1 号大棚通风风扇」「查看当前未处理告警」等自然语言指令并真实执行查询或控制。
3. **右下角「AI 环控」抽屉与离线语音交互**
   - 支持快捷指令气泡、WebSocket 流式文本回复、附件上传（`/api/agent/upload`，最大 20MB）。
   - 点击麦克风按钮即通过 `/ws/voice` 启用服务端 Sherpa-ONNX 唤醒词检测、离线 ASR 语音识别与 Matcha-TTS 语音播报。

## 八、认证与安全体系

- **多模态认证**：账号密码（BCrypt + 12h JWT）与活体人脸登录（MTCNN 检测 + 活体防伪 + InsightFace 特征比对）。
- **图形验证码**：后端自绘抗干扰 4 位字符验证码，答案存于 Redis（5 分钟 TTL），零外部依赖。
- **暴力破解防护**：单账号连续 5 次密码错误自动锁定 15 分钟；认证接口限流 5 次/分钟，通用 API 限流 60 次/分钟（Bucket4j）。
- **Prompt Injection 防护**：内置输入长度截断与提示词注入特征拦截。
- **角色隔离与防误锁**：区分 `admin` 与 `user`，管理员不可禁用或删除自身当前登录账号。

### 常用 API 速查
| 端点 | 方法 | 说明 | 需登录 |
|------|------|------|--------|
| `/api/captcha` | GET | 获取图形验证码 Base64 | 否 |
| `/api/auth/send-code` | POST | 发送注册/找回邮箱验证码 | 否 |
| `/api/auth/register` | POST | 邮箱验证码 + 图形验证码注册 | 否 |
| `/api/auth/login` | POST | 账号登录（返回 JWT 与 `role`） | 否 |
| `/api/auth/reset-password` | POST | 邮箱验证码重置密码 | 否 |
| `/api/auth/profile` | PUT | 修改昵称或登录密码 | 是 |
| `/api/face/register` / `/api/face/login` | POST | 人脸特征录入 / 刷脸活体登录 | 否 |
| `/api/overview` | GET | 全部温室舱室实时概览（含缓存） | 是 |
| `/api/greenhouse` / `/api/greenhouse/{id}` | POST / DELETE | 新建 / 移除温室舱室 | 是 |
| `/api/sensor/request` | POST | 查询指定温室最新传感器与执行器状态 | 是 |
| `/api/sensor/history` | GET | 多粒度历史聚合（`5m`/`30m`/`hour`/`day`/`week`） | 是 |
| `/api/sensor/export` | GET | 导出指定时段传感器 CSV | 否 |
| `/api/device/command` | POST | 远程开关 `Light`/`Motor`/`Pump`/`Curtain` | 是 |
| `/api/threshold` / `/api/threshold/list` | POST / GET | 保存 / 查询传感器安全越界阈值 | 是 |
| `/api/linkage/rule` / `/api/linkage/log` | POST / GET | 保存联动策略 / 查询联动触发轨迹 | 是 |
| `/api/timer/rule` / `/api/timer/list` | POST / GET | 保存 / 查询 Cron 定时任务 | 是 |
| `/api/warning/list` | GET | 分页查询阈值告警列表 | 是 |
| `/api/warning/{id}/acknowledge` / `resolve` | PUT | 确认告警 / 标记消警闭环 | 是 |
| `/api/report/summary` | GET | 日报 / 周报 / 月报统计汇总 | 是 |
| `/api/agent/execute` / `/api/agent/upload` | POST | AI 助手文本指令 / 附件上传 | 是 |
| `/api/audit/list` | GET | 安全审计日志分页检索 | 是 |
| `/api/admin/users/**` | GET/PUT/DELETE | 管理员成员管理、角色与定时启停 | 是（管理员） |

## 九、内存规划（瘦身优化后）

| 容器 | Limit | 实际常驻估算 | 优化要点 |
|------|-------|------------|----------|
| `app` | 1280 MB | ~800 - 1050 MB | JVM `-Xmx512m` + `G1PeriodicGCInterval` + `MALLOC_ARENA_MAX=2` 抑制 JNI 堆外碎片 + 常驻人脸与离线语音模型 + 内置 AI Agent |
| `mysql` | 320 MB | ~140 MB | 关闭 `performance_schema`，`innodb_buffer_pool_size=64M`，连接数上限 50，30 天自动滚动清理 |
| `redis` | 96 MB | ~20 MB | `maxmemory 64mb` + `allkeys-lru` |
| `mqtt` | 64 MB | ~12 MB | Eclipse Mosquitto 2 |
| `nginx` | 64 MB | ~15 MB | Alpine 只读根文件系统 + SSL + 前端静态资源直接托管 |
| `simulator` | 64 MB | ~25 MB | Python 模拟 2 秒周期传感器上报与指令回执 |
| **默认核心合计** | **~1.88 GB** | **~1.05 - 1.3 GB** | **相比原 13 容器方案节省约 7~8.5 GB 内存（2G 内存主机即可稳定流畅部署）** |

## 十、可选运维模块（Docker Compose Profiles）

1. **Prometheus + Grafana 监控（`--profile monitoring`）**
   - 启动：`docker compose --profile monitoring up -d`
   - 访问：`https://<HOST>/grafana/` 或直连 `http://127.0.0.1:3000`（账号 `admin` / `${GRAFANA_ADMIN_PASSWORD}`）
2. **MySQL 定时加密备份（`--profile ops`）**
   - 启动：`docker compose --profile ops up -d`
   - 每日凌晨 02:00 自动执行 `mysqldump` 压缩备份，配置 `BACKUP_ENCRYPTION_KEY` 时启用 GPG AES256 加密并生成 `.sha256` 校验和，自动保留 30 天。
   - 恢复示例：
     ```bash
     gpg --decrypt mysql_greenhouse_db_20261210_020000.sql.gz.gpg > backup.sql.gz
     gunzip < backup.sql.gz | docker exec -i greenhouse-mysql mysql -u root -p"${MYSQL_ROOT_PASSWORD}" greenhouse_db
     ```
3. **Ngrok 内网穿透（`--profile tunnel`）**
   - 在 `.env` 中填入 `NGROK_AUTHTOKEN` 后执行：`docker compose --profile tunnel up -d`
   - 查看公网地址：`docker logs greenhouse-ngrok`

## 十一、开发调试与测试

```bash
# 本地运行后端全量单元测试与集成测试（需 JDK 21）
cd greenhouse && mvn test -B

# 本地启动前端开发服务器（自动代理 /api 与 /ws 到 https://localhost:8090）
cd frontend && npm run dev

# 构建前端生产包（输出至 frontend/dist，Nginx 容器直接挂载生效）
cd frontend && npm run build

# 查看主应用日志与容器实时内存占用
docker logs -f greenhouse-app
docker stats --no-stream
```

## 十二、常见问题

**Q: 未配置大模型 API Key 时，右下角 AI 助手能用吗？**
A: 可以直接使用。未配置 `LLM_API_KEY` 或离线环境下，后端会自动启用内置农艺环控语义引擎，支持查询所有大棚总览、实时温湿度、未处理告警以及语音/文字远程开关四路设备；在 `.env` 中填入 `LLM_API_KEY` 并执行 `docker compose up -d app` 后即可无缝解锁完整云端大模型流式对话与原生工具调用。

**Q: 管理员默认账号是什么？**
A: 默认管理员账号为 `admin` / `admin123`，登录后左侧导航栏「系统管理」分组下会显示「成员与权限」入口。

**Q: 语音识别或人脸登录提示摄像头/麦克风不可用？**
A: 浏览器安全策略要求通过 `https://`（Nginx 443 端口已默认配置 SSL）或 `localhost` 访问页面才能调用摄像头与麦克风权限。

**Q: 如何自己签发本地开发环境 SSL 证书？**
A:
```bash
openssl req -x509 -nodes -days 365 -newkey rsa:2048 \
  -keyout nginx/certs/privkey.pem -out nginx/certs/fullchain.pem \
  -subj "/CN=localhost"
```
