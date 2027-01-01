# 呼叫指南：驗證（環境變數注入，無 login 工具）

## 基本資訊
- Base URL：`http://localhost:8080`（環境變數 `BASEPLATE_BASE_URL` 可覆寫）
- 通用回應格式：成功回資源 JSON；失敗回 RFC 9457 ProblemDetail，
  含 `errorCode`、`traceId`、`title`、`detail`、`status`。
- 本 MCP server **沒有 login 工具**。工具參數由模型填寫，若提供
  `login(username, password)`，憑證會經過模型 context 與 log，
  有外洩與被套取的風險。原則：**模型永遠不碰憑證**，
  驗證在模型視野外完成。

## 端點說明
- 憑證由使用者寫在 MCP client 設定檔的 `env` 區塊，server 啟動時讀取。
- 方式一（優先）：`BASEPLATE_TOKEN`——使用者在模型外自行取得的 JWT，
  server 直接以 `Authorization: Bearer <token>` 帶入。
- 方式二（備援）：`BASEPLATE_USERNAME`＋`BASEPLATE_PASSWORD`——server
  首次呼叫時自行呼叫 `POST /api/auth/login` 換 JWT 存記憶體，
  收到 401（token 過期）時自動重新登入並重試一次，全程不經模型。
- 兩者皆未設定時，工具回明確的設定錯誤，提示在 MCP client 設定
  `env`，不回顯任何憑證值。

## 必要參數
環境變數（寫在 MCP client 設定檔，不經工具參數）：

| 變數 | 說明 |
|------|------|
| `BASEPLATE_TOKEN` | 優先。使用者以 curl 等方式在模型外取得的 JWT |
| `BASEPLATE_USERNAME` | 備援帳號，須與密碼成對設定 |
| `BASEPLATE_PASSWORD` | 備援密碼，須與帳號成對設定 |
| `BASEPLATE_BASE_URL` | 選填，預設 `http://localhost:8080` |

以 curl 取得 token（在本機終端執行，不要貼進對話）：

```bash
curl -s -X POST http://localhost:8080/api/auth/login \
  -H 'Content-Type: application/json' \
  -d '{"username":"<username>","password":"<password>"}'
# 取回應的 accessToken 填入 MCP client 設定檔的 BASEPLATE_TOKEN
```

## 回應欄位
登入端點 `POST /api/auth/login` 回應（僅 server 內部或 curl 使用，
不回傳給模型）：

| 欄位 | 說明 |
|------|------|
| accessToken | JWT，後續以 `Authorization: Bearer <token>` 帶入 |
| tokenType | 固定 `Bearer` |
| username | 登入帳號 |
| role | `ADMIN` 或 `USER` |

## 限制規則
- 帳密錯誤回 401 `INVALID_CREDENTIALS`，不區分帳號或密碼錯誤。
- 未帶或 token 失效回 401 `UNAUTHENTICATED`；設定了備援帳密時
  server 會自動重新登入重試，僅設定 `BASEPLATE_TOKEN` 時需使用者
  重新取得 token 並更新設定。
- Token 與密碼不得寫入 log、版控或對話；server 只存記憶體，
  不回傳、不記錄。

## 使用流程
1. 使用者在模型外以 curl 登入取得 JWT，或準備帳密。
2. 將 `BASEPLATE_TOKEN`（或帳密成對）寫入 MCP client 設定檔的 `env`。
3. 直接呼叫 `list_applications`／`get_application`，server 自動帶入憑證。

## 注意事項
- 不要要求模型提供、轉述或保管帳號、密碼或 token。
- demo 帳號僅供本機評估；正式環境應改用 OAuth 或受限權限的
  service token，並以 secret 管理機制注入。
