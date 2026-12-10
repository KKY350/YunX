# YunX 卡密验证服务

这是 YunX Android 客户端配套的自建卡密验证服务，零第三方依赖，Node.js 18+ 可直接运行。

## 1. 部署

在云服务器、容器或支持 Web 函数的云函数平台运行：

```bash
cd license-server
export LICENSE_ADMIN_TOKEN="改成一个长随机管理口令"
export LICENSE_DATA_FILE="./data/cards.json"
export PORT=8787
node server.js
```

生产环境必须放在 HTTPS 后面，例如 Nginx/Caddy 反向代理到 `127.0.0.1:8787`。
云函数 Web 函数通常会注入 `PORT`，本服务会自动监听该端口。

## 2. 生成卡密

```bash
# 30 天卡，允许 1 台设备，生成 10 张
node gen-card.js --days 30 --devices 1 --plan monthly --count 10

# 永久卡，允许 2 台设备，生成 1 张
node gen-card.js --days 0 --devices 2 --plan permanent --count 1
```

生成结果会写入 `data/cards.json`。该文件包含卡密和设备绑定信息，不要提交到公开仓库。

## 3. 客户端配置

Android 端默认地址在：

```text
app/src/main/kotlin/com/yunx/app/data/license/LicenseConfig.kt
```

把 `DEFAULT_BASE_URL` 改成你的 HTTPS 域名，例如：

```kotlin
const val DEFAULT_BASE_URL = "https://license.example.com"
```

也可以在 App 激活页的“验证服务器”输入框里临时填写地址，地址会保存在本机。

## 4. 接口协议

### 激活

`POST /api/license/activate`

```json
{
  "cardKey": "XXXX-XXXX-XXXX-XXXX",
  "deviceId": "SHA-256 设备标识",
  "deviceName": "Xiaomi 14",
  "appVersion": "1.3.1",
  "platform": "android"
}
```

成功：

```json
{
  "ok": true,
  "token": "服务端签发的随机令牌",
  "expiresAt": 1790000000000,
  "plan": "monthly",
  "message": "激活成功"
}
```

失败：

```json
{
  "ok": false,
  "message": "卡密不存在 / 已过期 / 设备数超限"
}
```

### 校验

`POST /api/license/verify`

```json
{
  "token": "激活时返回的令牌",
  "deviceId": "SHA-256 设备标识"
}
```

成功返回 `ok: true`、`expiresAt`、`plan`；失败返回 `ok: false` 和原因。

## 5. 安全说明

- 必须使用 HTTPS，避免卡密和 token 被中间人窃取。
- `LICENSE_ADMIN_TOKEN` 只用于管理接口，不要写进 Android 客户端。
- 当前 JSON 文件存储适合小规模使用；用户量增大后应替换为数据库。
- 客户端本地保存 token，Root/越狱设备仍可能被读取；服务端应保留设备绑定、过期时间、停用能力和异常调用监控。
- 卡密验证只能提高破解门槛，不能保证绝对无法被逆向；重要商业授权建议再加服务端签名、风控和定期轮换。
