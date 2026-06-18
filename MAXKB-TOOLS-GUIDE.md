# MaxKB 工具配置指南（HTTP 请求方式）

## 访问 MaxKB

- 地址: `http://<HOST_IP>:8080/admin/`
- 用户名: `admin`
- 密码: `Admin@123`

## 配置步骤

### 1. 登录后，进入「工具」页面

### 2. 创建 3 个自定义工具，选择「自定义 → HTTP 请求」类型

---

#### 工具 1: 查询传感器数据

**名称**: 查询传感器数据
**描述**: 查询指定大棚的最新传感器数据

| 字段 | 值 |
|------|-----|
| 请求方法 | POST |
| URL | `http://nginx:8081/api/sensor/request` |
| Headers | `Content-Type: application/json` |
| Body (JSON) | `{"greenhouseId": "gh_01", "action": "request_data"}` |

---

#### 工具 2: 查询大棚列表

**名称**: 查询大棚列表
**描述**: 获取所有大棚的列表和实时数据

| 字段 | 值 |
|------|-----|
| 请求方法 | GET |
| URL | `http://nginx:8081/api/overview` |

---

#### 工具 3: 控制设备

**名称**: 控制设备
**描述**: 远程控制大棚设备（补光灯、风扇、水泵、遮阳帘）

| 字段 | 值 |
|------|-----|
| 请求方法 | POST |
| URL | `http://nginx:8081/api/device/command` |
| Headers | `Content-Type: application/json` |
| Params | `greenhouseId=gh_01&device=Light&turnOn=true` |

---

### 3. 配置「小艺」应用

1. 进入「应用」→ 打开「小艺」
2. 在「工具」选项卡中，添加上述 3 个工具
3. 保存配置

### 4. 测试

- "今天温度多少？"
- "帮我打开补光灯"
- "有哪些大棚？"

## 注意事项

1. **地址**: 容器内使用 `http://nginx:8081`，宿主机测试用 `http://localhost:8081`
2. **认证**: 工具调用需要 JWT Token，可在工具的 Headers 中添加 `Authorization: Bearer <token>`
3. **Token 获取**: 先调用 `POST http://nginx:8081/api/auth/login` 获取 Token
4. **凭据管理**: 登录凭据通过环境变量 `GREENHOUSE_API_USERNAME` 和 `GREENHOUSE_API_PASSWORD` 传入，不再硬编码在脚本中。运行前请设置：
   ```bash
   export GREENHOUSE_API_USERNAME=admin
   export GREENHOUSE_API_PASSWORD=your_secure_password
   ```
5. **动态参数**: 工具脚本支持通过命令行参数或环境变量传入 dynamic greenhouseId、device 等参数，可根据实际需要调整 `main()` 函数的默认值
