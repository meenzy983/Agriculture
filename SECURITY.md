# 智慧大棚系统 — 安全策略

> 最后更新：2026-06-19
> 适用环境：开发/测试。P0+P1 安全加固已完成。

---

## 一、安全现状评估

```
┌──────────────────────────────────────────────────────────────┐
│  层面       │ 当前状态                           │ 风险等级  │
├──────────────────────────────────────────────────────────────┤
│  传输加密   │ Nginx SSL 终止，后端自签名证书       │ 🟡 中    │
│  认证       │ JWT 12h + BCrypt + 人脸活体检测      │ 🟢 低    │
│  授权       │ JWT 拦截器，白名单路径放行           │ 🟢 低    │
│  CORS       │ 从 CORS_ALLOWED_ORIGINS 环境变量读取 │ 🟢 低    │
│  速率限制   │ RateLimitInterceptor 全局 /api/**     │ 🟢 低    │
│  端口暴露   │ 所有服务端口均绑定 127.0.0.1         │ 🟢 低    │
│  MaxKB沙箱  │ 禁止内网访问，白名单制               │ 🟢 低    │
│  密钥管理   │ .env 明文存储（已 gitignore）         │ 🟡 中    │
│  安全头     │ HSTS + CSP + Referrer-Policy + PP    │ 🟢 低    │
│  管理员权限 │ role 动态校验 + 禁止自禁用/自删除    │ 🟢 低    │
│  摄像头安全 │ HTTPS isSecureContext 检查 + 用户提示 │ 🟢 低    │
│  MaxKB后台  │ 端口收紧至 127.0.0.1，仅 nginx 代理  │ 🟢 低    │
│  日志审计   │ 结构化 JSON 日志 + traceId + 审计工具 │ 🟢 低    │
│  审计库表   │ audit_log 库表 + 前端查看界面        │ 🟢 低    │
│  依赖漏洞   │ 未做 SCA 扫描                       │ 🟡 中    │
│  监控告警   │ Prometheus + Grafana + 4 条告警规则  │ 🟢 低    │
└──────────────────────────────────────────────────────────────┘
```

---

## 二、网络安全

### 2.1 端口管控

| 端口 | 服务 | 绑定 | 策略 |
|------|------|------|------|
| 80/443 | Nginx | 0.0.0.0 | 对外服务 |
| 8080 | MaxKB | **127.0.0.1** | ✅ 仅本机访问，外网走 nginx `/admin/` 代理 |
| 8081 | Nginx 内部 | 127.0.0.1 | ✅ 仅内部 |
| 8082 | Metabase | 127.0.0.1 | ✅ 仅 nginx `/metabase/` 代理访问 |
| 8090 | Spring Boot | 127.0.0.1 | ✅ 仅内部 |
| 8088 | Actuator/Prometheus | 127.0.0.1 | ✅ 仅内部 |
| 9090 | Prometheus | 127.0.0.1 | ✅ 仅内部 |
| 3000 | Grafana | 127.0.0.1 | ✅ 仅 nginx `/grafana/` 代理访问 |
| 3306 | MySQL | 127.0.0.1 | ✅ |
| 5433 | TimescaleDB | 127.0.0.1 | ✅ |
| 1883 | MQTT | 127.0.0.1 | ✅ |
| 6379 | Redis | 127.0.0.1 | ✅ |

> ✅ 以上端口收紧已在 docker-compose.yml 中实施。

### 2.2 TLS / SSL

**当前**：自签名证书，`proxy_ssl_verify off`
**生产**：Let's Encrypt 自动续签（`certbot/setup.sh`），移除 `proxy_ssl_verify off`

### 2.3 ngrok 穿透安全

- `NGROK_AUTHTOKEN` 存储在 `.env` 中，`.env` 已 gitignore
- ngrok 免费版无 IP 白名单，公网 URL 可被任何人访问
- **建议**：演示结束后 `docker compose stop ngrok`

---

## 三、应用安全

### 3.1 认证

```
登录方式：
├── 账号密码 → BCrypt 哈希 → JWT（12h 有效期）
├── 人脸登录 → InsightFace 特征比对 + 活体检测 → JWT
└── 邮箱注册 → SMTP 验证码（5min 有效）→ BCrypt → JWT

JWT 校验：
├── JwtInterceptor 拦截 /api/**（白名单除外）
├── 前端 http.js 响应拦截器：401 → 清除 Token → 跳登录
├── 管理员权限基于 sys_user.role 动态校验（admin/user）
├── 管理员不能禁用/删除自己的账号（id 动态校验）
├── 白名单：/api/auth/**, /api/face/login, /api/face/register, /api/face/list, /api/health, /api/sensor/export
```

**生产加固**：
- JWT 改为 RS256 非对称签名（当前 HS256）
- 增加 Refresh Token 机制（当前无）
- 登录失败 5 次锁定 15 分钟
- 密码复杂度要求：8 位 + 大小写 + 数字

### 3.2 CORS

```java
// WebConfig.java — 从 .env 读取，生产和开发隔离
.allowedOriginPatterns(origins.toArray(new String[0]))
```

**生产**：`CORS_ALLOWED_ORIGINS=https://your-domain.com`

### 3.3 WebSocket 安全

```java
// ✅ 已统一使用 CorsOriginProvider，从 CORS_ALLOWED_ORIGINS 环境变量读取
String[] allowedOrigins = corsOriginProvider.getAllowedOriginPatterns();
registry.addHandler(sensorWebSocketHandler, "/ws/sensor")
        .setAllowedOriginPatterns(allowedOrigins);
```

原生 WebSocket (`/ws/sensor`, `/ws/voice`) 和 STOMP (`/ws-api`) 均已统一配置来源。

### 3.4 速率限制

```java
// RateLimitInterceptor — 基于 Bucket4j + Redis
// 默认：60 req/min/IP
registry.addInterceptor(rateLimitInterceptor).addPathPatterns("/api/**");
```

**建议**：登录接口单独限流（5 req/min），Agent 接口限制 10 req/min。

---

## 四、数据安全

### 4.1 密钥管理

| 类型 | 存储位置 | 策略 |
|------|----------|------|
| JWT Secret | `.env` → 容器环境变量 | `openssl rand -hex 32` 生成 |
| DB 密码 | `.env` → 容器环境变量 | 仅容器内网可达 |
| DeepSeek Key | MaxKB 数据库（加密） | MaxKB 内置加密存储 |
| SMTP 密码 | `.env` → 容器环境变量 | 建议用应用专用密码 |
| Ngrok Token | `.env` → 容器环境变量 | 非必需可留空 |

**生产**：
- 使用 Docker Secrets 或 HashiCorp Vault 替代 `.env`
- 所有 Key 定期轮换（90 天）
- `.env` 永远不提交 Git（当前已 `.gitignore` ✅）

### 4.2 数据库

- MySQL 仅 127.0.0.1:3306，无公网暴露 ✅
- 所有 SQL 使用参数化查询（MyBatis `#{}`），防注入 ✅
- **生产**：
  - 数据库连接启用 SSL/TLS
  - 定期备份加密（`backup` 容器当前明文备份）
  - 审计日志表记录敏感操作

### 4.3 用户管理安全

- 管理员权限基于 `role` 字段动态判断（非硬编码 userId == 1）
- 管理员不能禁用/删除自己的账号（防止管理功能被锁）
- 支持定时禁用/启用（设置未来时间自动切换 isActive）
- 普通用户按钮和管理入口不暴露给非 admin 角色

### 4.4 用户数据

| 数据 | 存储 | 保护 |
|------|------|------|
| 密码 | BCrypt($2a$10$) | 不可逆 |
| 人脸特征 | face_info.feature（MEDIUMBLOB） | 仅容器内可达 |
| 验证码 | Redis（5min TTL） | 用完即删 |
| 传感器数据 | TimescaleDB（90天自动清理） | 时序自动过期 |

---

## 五、AI / Agent 安全

### 5.1 MaxKB 沙箱

```yaml
# docker-compose.yml
MAXKB_SANDBOX_PYTHON_BANNED_HOSTS:
  127.0.0.0/8        # 禁止回环
  localhost           # 禁止本地
  172.17.0.0/16       # 禁止 Docker 默认网络
  maxkb,pgsql,redis   # 禁止容器名访问
  0.0.0.0/32,::/0    # 禁止全网（IPv4+IPv6）
```

Python 工具只能通过 `nginx:8081` 调用 API。白名单在 `MAXKB_SANDBOX_PYTHON_PACKAGE_PATHS` 内。

### 5.2 工具调用鉴权

MaxKB 工具调用后端 API 时使用硬编码的 `admin/admin123`：

```python
def get_token():
    resp = requests.post("http://nginx:8081/api/auth/login",
        json={"username": "admin", "password": "admin123"})
```

**生产**：改用 API Key 或专用服务账号，密码从环境变量读取。

### 5.3 LLM 输入/输出

- **当前**：无内容过滤，用户输入直接送 LLM
- **建议**：
  - 输入侧：敏感词过滤 + Prompt Injection 检测
  - 输出侧：长度限制（已有 600 字符截断）+ 敏感信息脱敏

---

## 六、Nginx 安全头

**当前已配置**：
```nginx
add_header X-Content-Type-Options "nosniff" always;
add_header X-XSS-Protection "1; mode=block" always;
add_header X-Frame-Options "SAMEORIGIN" always;  # Metabase 路径
```

**当前已覆盖（443 + 8081 双端口）**：
- 443 HTTPS server block ✅ 全量安全头已配置
- 8081 内部 HTTP server block ✅ 已补充 CSP + Permissions-Policy 头

---

## 七、MaxKB 后台加固

**当前风险**：默认密码 `Admin@123`，端口 8080 全开放

```
修复步骤：
1. 登录 http://<HOST>:8080/admin/
2. 用户管理 → admin → 修改密码为强密码
3. docker-compose.yml 改端口绑定为 127.0.0.1:8080:8080
```

---

## 八、Docker 安全

```yaml
# 容器已配置的安全项
security_opt:
  - no-new-privileges:true       # 禁止提权（当前未配置）
read_only: true                  # 根文件系统只读（部分容器适用）
```

**建议**：
```yaml
# app 容器
deploy:
  resources:
    limits:
      memory: 1792M
      cpus: "1.5"
# 添加
security_opt:
  - no-new-privileges:true
```

- 所有容器使用非 root 用户运行（`greenhouse-app` 已配置 `USER greenhouse` ✅）
- 定期更新基础镜像（`docker compose pull`）

---

## 九、日志与监控

| 类型 | 当前 | 建议 |
|------|------|------|
| 登录日志 | ❌ | 记录所有登录（成功/失败）、IP、时间 |
| 操作审计 | ❌ | 设备控制、策略修改记录操作人和时间 |
| 异常检测 | ❌ | 连续登录失败告警、API 频率异常告警 |
| 容器健康 | ✅ healthcheck | 接入 Prometheus + Grafana |
| 日志收集 | 容器 stdout | 接入 ELK / Loki |

---

## 十、安全检查清单

### 开发环境（当前）
- [x] `.env` 已 gitignore
- [x] 数据库/Redis/MQTT/TimescaleDB 绑定 127.0.0.1
- [x] MaxKB 端口收紧至 127.0.0.1
- [x] JWT 认证 + BCrypt 密码哈希
- [x] 全局速率限制
- [x] MaxKB 沙箱限制网络访问
- [x] 人脸登录含活体检测
- [x] 前端 401 自动跳登录
- [x] WebSocket origin 从 CorsOriginProvider 读取
- [x] HSTS / CSP / Referrer-Policy / Permissions-Policy 安全头
- [x] nginx server_tokens off
- [x] 结构化 JSON 日志 + traceId 请求追踪
- [x] 操作审计日志工具 (AuditLogger)
- [x] System.out.println → SLF4J
- [x] 核心业务单元测试 + 集成测试 (35+ 用例)
- [x] Prometheus + Grafana 监控 + 4 条告警规则
- [x] X-Frame-Options DENY (Metabase)
- [x] MB_EMBEDDING_APP_ORIGIN 限制为具体域名
- [x] 内部 HTTP 端口 8081 也配置了 CSP + Permissions-Policy 头
- [x] 前端摄像头/麦克风 isSecureContext 检查 + HTTPS 提示
- [x] 管理员基于 role 字段动态授权，支持多管理员
- [x] 管理员自禁用/自删除拦截
- [x] 定时禁用/启用用户调度器
- [x] audit_log 数据库表 + 审计日志前端查看器

### 生产环境（补充）
- [x] Let's Encrypt 正式证书（certbot/setup.sh 已就绪）
- [x] 登录失败锁定 + 密码复杂度策略
- [x] 注册强制邮箱验证码
- [x] 定期备份加密（GPG AES256 + SHA256）
- [x] 容器 no-new-privileges + nginx 只读根文件系统
- [x] Prompt Injection 基础防护
- [x] 设备名白名单校验
- [x] GitHub Actions CI 流水线
- [x] 操作审计日志（AuditLogger 全量接入）
- [x] 算术验证码（自托管，零成本，覆盖登录/注册/发送验证码）
- [ ] JWT RS256 + Refresh Token
- [ ] 数据库连接 SSL
- [ ] 密钥使用 Vault / Docker Secrets
- [ ] SCA 依赖漏洞扫描
- [ ] WAF / Cloudflare 抗 DDoS
