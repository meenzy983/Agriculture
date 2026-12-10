# VERDANT · 智慧温室精密环控平台 — 安全架构与策略

> 最后更新：2026-12-10

---

## 一、安全态势总览

| 安全域 | 当前实施措施 | 风险等级 |
|--------|--------------|----------|
| 传输层加密 | Nginx TLS 1.2/1.3 终止 + HTTP/2，后端 PKCS12 证书，支持 Let's Encrypt 自动续签 | 低 |
| 身份认证 | JWT (12h) + BCrypt 密码哈希 + 图形验证码 + 活体检测人脸识别 | 低 |
| 账号防爆破 | 单账号连续 5 次失败自动锁定 15 分钟；密码复杂度强制 8 位 + 大小写 + 数字 | 低 |
| 权限与隔离 | 基于 `sys_user.role` (`admin`/`user`) 动态鉴权，禁止管理员自禁用/自删除 | 低 |
| 接口限流 | `RateLimitInterceptor` (Bucket4j)：认证端点 5 次/分钟/IP，通用 API 60 次/分钟/IP | 低 |
| 网络暴露面 | MySQL / Redis / MQTT / Spring Boot / Actuator 全部仅绑定 `127.0.0.1`，仅 Nginx 暴露 80/443 | 低 |
| AI 智能体安全 | 移除外部重型知识库沙箱攻击面，改为进程内受控工具白名单调用 + 输入长度截断与 Prompt Injection 拦截 | 低 |
| HTTP 安全头 | HSTS + CSP + `X-Content-Type-Options: nosniff` + `Referrer-Policy` + `Permissions-Policy` + `server_tokens off` | 低 |
| 容器运行时 | 核心容器启用 `no-new-privileges:true`，`greenhouse-app` 非 root 用户运行，Nginx 只读根文件系统 | 低 |
| 数据备份与留痕 | 操作审计日志落库 (`audit_log`) + 请求 `traceId` 追踪；可选备份容器支持 GPG AES256 加密与 SHA256 校验 | 低 |

---

## 二、端口与网络边界管控

| 端口 | 服务 | 绑定地址 | 暴露策略 |
|------|------|----------|----------|
| 80 / 443 | Nginx | `0.0.0.0` | 唯一对外 HTTP/HTTPS 入口 |
| 8081 | Nginx 内部 | `127.0.0.1` | 仅供本机或可选 `--profile tunnel` 穿透使用 |
| 8090 | Spring Boot | `127.0.0.1` | 仅宿主机回环调试，公网通过 Nginx `/api/` 反向代理 |
| 8088 | Actuator | `127.0.0.1` | 仅内部健康检查与指标采集 |
| 3306 | MySQL 8.0 | `127.0.0.1` | 禁止公网直连 |
| 6379 | Redis 7 | `127.0.0.1` | 禁止公网直连 |
| 1883 | Mosquitto MQTT | `127.0.0.1` | 强制账号密码认证，禁止匿名连接 |
| 9090 / 3000 | Prometheus / Grafana | `127.0.0.1` | 默认不启动，仅在 `--profile monitoring` 时按需启用 |

---

## 三、应用与数据安全细节

### 3.1 认证与会话防护
- **多因子注册与找回**：注册与密码重置需通过「抗干扰图形验证码（Redis 5min TTL，用完即焚）+ SMTP 邮箱 6 位动态验证码（5min TTL）」。
- **人脸活体校验**：刷脸登录与人脸特征注册均强制经过 MTCNN 单人检测与 IIC-FL 活体防伪校验，拒绝照片或屏幕翻拍攻击。
- **前端鉴权联动**：`http.js` 拦截 `401` 响应后自动清理本地会话凭据并引导重新登录；摄像头与麦克风采集前严格校验 `window.isSecureContext`。

### 3.2 内置 AI 智能体安全边界
- **零外部脚本执行风险**：采用 Spring Boot 进程内受控方法调用替代外部 Python 脚本沙箱，仅暴露 4 个强类型只读/受控业务工具（查总览、查传感器、白名单设备开关、查告警），杜绝命令注入与 SSRF 风险。
- **Prompt Injection 拦截**：`AgentServiceImpl` 对文本与语音转写输入统一执行 2000 字符截断与系统提示词覆盖特征检测。
- **凭据隔离**：`LLM_API_KEY`、`JWT_SECRET_KEY`、`MYSQL_ROOT_PASSWORD`、`MQTT_PASSWORD` 均通过 `.env` 注入环境变量（已纳入 `.gitignore`）。

### 3.3 SQL 与设备指令校验
- 数据访问层统一采用 MyBatis-Plus 参数化预编译查询，杜绝 SQL 注入。
- 设备控制接口强制校验设备白名单（仅允许 `Light`、`Motor`、`Pump`、`Curtain`），并由 `AuditLogger` 记录操作人、来源 IP、目标温室与执行结果。

---

## 四、生产环境进一步加固建议

- [x] `.env` 密钥隔离与 `.gitignore` 保护
- [x] 全套内部中间件收紧至 `127.0.0.1`
- [x] 登录失败锁定 + 密码复杂度校验 + 图形验证码
- [x] 容器 `no-new-privileges:true` + 非 root 运行 + Nginx 只读根文件系统
- [x] 54 项自动化单元测试与集成测试 + GitHub Actions CI
- [ ] 正式域名启用 Let's Encrypt 证书（可执行 `bash certbot/setup.sh <domain>`）
- [ ] JWT 升级为 RS256 非对称密钥并引入短期 Access Token + Refresh Token 轮换
- [ ] 引入 Docker Secrets / KMS 托管生产密钥
