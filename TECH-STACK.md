# 智慧大棚系统 — 技术选型说明

## 总览

```
┌───────────────────────────────────────────────────────────┐
│  层        │ 选型              │ 同类替代                   │
├───────────────────────────────────────────────────────────┤
│  前端框架   │ Vue 3 + Vite     │ React / Svelte / Angular  │
│  UI 组件   │ 纯 CSS + ECharts │ Element Plus / Naive UI   │
│  路由      │ Vue Router 4     │ React Router / SvelteKit   │
│  HTTP      │ Axios + Fetch    │ Ky / ofetch / SWR          │
│  构建      │ Vite 5           │ Webpack / Turbopack        │
│  后端框架   │ Spring Boot 3.2  │ Quarkus / Micronaut / Gin │
│  ORM       │ MyBatis-Plus     │ JPA / Hibernate / Exposed  │
│  消息队列   │ MQTT (Mosquitto)│ Kafka / RabbitMQ / NATS    │
│  WebSocket │ Spring WebSocket │ Netty / Socket.io          │
│  语音      │ Vosk + Sherpa    │ Whisper / Coqui / Picovoice│
│  人脸      │ InsightFace      │ FaceNet / ArcFace / DLib   │
│  AI Agent  │ MaxKB (LangChain)│ Dify / FastGPT / Coze      │
│  LLM       │ DeepSeek API     │ OpenAI / Qwen / Claude     │
│  数据库     │ MySQL 8.0        │ PostgreSQL / MariaDB       │
│  时序库     │ TimescaleDB     │ InfluxDB / TDengine        │
│  缓存      │ Redis 7          │ Memcached / Dragonfly      │
│  反向代理   │ Nginx 1.27       │ Caddy / Traefik / Envoy    │
│  内网穿透   │ Ngrok            │ Cloudflare Tunnel / FRP    │
│  容器化     │ Docker Compose   │ K8s / Podman / Nomad       │
│  构建      │ Maven + Docker   │ Gradle / Bazel             │
│  数据看板   │ ECharts 原生     │ Metabase / Superset / Grafana │
│  监控      │ Prometheus 2.53   │ VictoriaMetrics / Datadog   │
│  可视化     │ Grafana 11.1     │ Kibana / Chronograf        │
│  结构化日志  │ Logstash Logback │ Fluentd / Filebeat          │
└───────────────────────────────────────────────────────────┘
```

---

## 一、前端

### Vue 3 + Vite
- **选型**：Vue 3 Composition API + `<script setup>` 语法
- **原因**：项目规模不大（12 个组件），Vue 学习曲线低，`<script setup>` 写起来接近原生 JS，配合 Vite 秒级热更新
- **替代**：React（生态更大但样板代码多）、Svelte（更简洁但生态小）、Angular（太重）

### Vue Router 4
- **原因**：官方路由，路由守卫 `beforeEach` 做登录鉴权，`afterEach` 做状态同步，天然契合 Vue 3

### Axios
- **原因**：拦截器统一注入 Token、统一错误处理（401 自动跳登录）。`AiChatFloat` 中额外的 `fetch` 用于不受拦截器影响的 Agent 调用

### ECharts（数据可视化看板）
- **原因**：百度出品，文档全、示例多。原生渲染替代 BI 工具（Metabase），零额外容器，省 ~1GB 内存
- **功能**：时序折线图（温度/湿度/光照）+ 设备状态柱状图 + 时段均值卡片 + 多粒度聚合（5m/30m/hour/day）
- **替代**：Chart.js（更轻量）、D3.js（更灵活但复杂）、Metabase（BI 工具但内存大）

### 纯 CSS（无 UI 框架）
- **原因**：12 个组件，样式总量不大，引入 UI 框架（Element Plus ~1MB）得不偿失

---

## 二、后端

### Spring Boot 3.2
- **原因**：Java 生态最成熟的微服务框架，自动配置、健康检查、Actuator 开箱即用
- **替代**：Quarkus（启动更快但生态小）、Micronaut（类似）、Go Gin（性能更好但需重写所有 AI 模型集成，Java 有 DJL + ONNX 原生绑定）
- **关键依赖**：
  - `spring-boot-starter-websocket`：语音 WebSocket
  - `spring-integration-mqtt`：IoT 消息
  - `spring-boot-starter-mail`：邮箱验证码
  - `java-jwt`：JWT 认证

### MyBatis-Plus
- **原因**：项目数据库表结构固定、查询简单（按大棚 ID 查、按时间范围查），MyBatis 的 XML SQL 比 JPA 的 `@Query` 更可控
- **替代**：JPA/Hibernate（自动建表方便但复杂查询难调试）

### Maven + Docker 多阶段构建
- **原因**：`maven:3.9` 镜像编译 → `eclipse-temurin:21-jre` 镜像运行，最终镜像不包含 Maven/JDK。阿里云 Maven 镜像（`settings.xml`）加速依赖下载

---

## 三、数据层

### MySQL 8.0
- **原因**：业务数据（用户、设备绑定、策略规则）需要 ACID 事务，MySQL 是最成熟的方案
- **替代**：PostgreSQL（功能更强但现有数据卷已是 MySQL）

### TimescaleDB（PostgreSQL 15 + 扩展）
- **原因**：传感器时序数据需要自动压缩（7 天）和自动清理（90 天），TimescaleDB 的 hypertable + 压缩策略比 MySQL 分区表更专业
- **替代**：InfluxDB（更纯粹的时序库但查询语言独特）、TDengine（国产但生态小）

### Redis 7
- **原因**：大棚列表缓存 + 死信队列（TSDB 写入失败暂存）+ 限流
- **替代**：Memcached（只做缓存，无队列功能）

---

## 四、消息与实时通信

### MQTT (Eclipse Mosquitto)
- **原因**：IoT 设备通信的事实标准，轻量级、支持 QoS、保留消息、遗嘱消息。模拟器和真实设备用同一套 Topic 协议，切换无需改代码
- **替代**：Kafka（太重，不适合传感器设备）、RabbitMQ（协议是 AMQP 而非 MQTT）

### Spring WebSocket（原生）
- **原因**：语音实时双向流需要原生的二进制 + 文本混合传输。STOMP（`/ws-api`）用于 Dashboard 实时推送
- **替代**：Socket.io（需要 Node.js 服务端）、Netty（性能极致但开发量大）

---

## 五、AI 与语音

### MaxKB（Dify 同类产品）
- **原因**：国产开源 AI Agent 平台，内置工具调用、知识库、应用编排。通过 API 对外暴露 `/chat/completions` 兼容接口
- **替代**：Dify（功能更强但资源消耗大）、FastGPT（知识库强但 Agent 弱）、Coze（闭源）

### DeepSeek API
- **原因**：国产大模型，API 兼容 OpenAI 格式，推理价格低，中文理解好
- **替代**：OpenAI（贵且需翻墙）、Qwen（阿里系，MaxKB 原生支持）、Claude（偏代码）

### Vosk（离线 ASR）
- **原因**：完全离线运行，不需要联网，延迟低。中文小模型 ~50MB
- **替代**：Whisper（精度更高但需 GPU）、Sherpa-ONNX（更灵活但配置复杂）

### Sherpa-ONNX（离线 TTS）
- **原因**：C++ 推理引擎 + Java JNI 绑定，直接在 JVM 内合成语音，无需额外服务
- **替代**：Edge-TTS（在线，免费但依赖微软接口）、Coqui TTS（更强但需 Python 环境）

### InsightFace（人脸识别）
- **原因**：开源人脸识别 SOTA，Java 端通过 DJL 加载 PyTorch 模型，附带活体检测
- **替代**：FaceNet（更老）、ArcFace（学术方案难部署）、DLib（精度不足）

---

## 六、基础设施

### Nginx
- **原因**：SSL 终止、反向代理、WebSocket 代理、静态文件服务，一个二进制搞定
- **替代**：Caddy（自动 HTTPS 但配置不如 nginx 灵活）、Traefik（云原生但学习曲线高）

### Docker Compose
- **原因**：12 个服务有明确的依赖关系（MySQL → App → Nginx），Compose 的 `depends_on` + `healthcheck` + `network` 完美表达
- **替代**：Kubernetes（12 个 Pod 杀鸡用牛刀）、Podman（CentOS 默认但 Compose 兼容性不如 Docker）

### Ngrok
- **原因**：临时内网穿透/演示，一行命令启动，免费版够用
- **替代**：Cloudflare Tunnel（永久免费但需域名）、FRP（自建但需公网服务器）

### Metabase（已移除）
- **原用途**：开源 BI，iframe 嵌入 Dashboard
- **移除原因**：内存占用大（~1GB），频繁 OOM 重启；换用 ECharts 原生渲染，零额外资源

---

## 七、监控与可观测性

### Prometheus
- **选型**：Prometheus 2.53 + Spring Boot Actuator + Micrometer
- **原因**：云原生监控事实标准，Spring Boot 原生集成，Pull 模式对容器友好
- **替代**：VictoriaMetrics（兼容 PromQL 但生态小）、Datadog（商业、贵）

### Grafana
- **选型**：Grafana 11.1
- **原因**：最流行的开源可视化平台，Prometheus 数据源原生支持，iframe 嵌入友好
- **替代**：Kibana（偏向日志）、Chronograf（InfluxDB 专有）

### 结构化日志
- **选型**：Logstash Logback Encoder
- **原因**：Java 生态最成熟的 JSON 日志方案，Docker stdout 友好，可接入 ELK/Loki
- **替代**：Fluentd（需要额外 agent）、Filebeat（Elastic 绑定）

---

## 八、选型原则总结

| 原则 | 体现 |
|------|------|
| **够用就好** | Vue 不用 React，MySQL 不用 PG，不引入 UI 框架 |
| **国产优先** | DeepSeek、MaxKB、ECharts、TDengine(未选) |
| **离线可用** | Vosk + Sherpa 纯本地推理，断网照常工作 |
| **容器化** | 所有服务 Docker Compose 管理，一键启动 |
| **不重复造轮子** | LLM Agent 用 MaxKB，BI 用 ECharts 自渲染，监控用 Prometheus + Grafana |
| **可观测性** | 结构化日志 + traceId + 自定义业务指标 + 预置告警规则 |
