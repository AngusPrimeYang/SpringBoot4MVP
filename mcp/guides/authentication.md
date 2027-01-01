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
- 方式一（優先）：`BASEPLATE_TOKEN`——使用者在模型外自行建立的
  Personal Access Token（PAT，`bp_pat_` 開頭）。scope 依工具給：
  唯讀工具需 `applications:read`、寫入工具（create/update/submit）
  需 `applications:write`，完整使用建 read+write 兩種 scope；
  只查詢的 agent 只給唯讀。PAT 長效、可單獨撤銷、不帶使用者
  角色權限，是給 agent 的最小權限憑證。server 直接以
  `Authorization: Bearer <token>` 帶入。
- 方式一的備選：`BASEPLATE_TOKEN` 也可填登入取得的 JWT，但 JWT
  60 分鐘過期且帶完整角色權限，僅適合短暫測試。
- 方式二（備援）：`BASEPLATE_USERNAME`＋`BASEPLATE_PASSWORD`——server
  首次呼叫時自行呼叫 `POST /api/auth/login` 換 JWT 存記憶體，
  收到 401（token 過期）時自動重新登入並重試一次，全程不經模型。
- 兩者皆未設定時，工具回明確的設定錯誤，提示在 MCP client 設定
  `env`，不回顯任何憑證值。

## 必要參數
環境變數（寫在 MCP client 設定檔，不經工具參數）：

| 變數 | 說明 |
|------|------|
| `BASEPLATE_TOKEN` | 優先。使用者在模型外建立的 PAT（read 唯讀、read+write 完整使用）；JWT 亦可但短效 |
| `BASEPLATE_USERNAME` | 備援帳號，須與密碼成對設定 |
| `BASEPLATE_PASSWORD` | 備援密碼，須與帳號成對設定 |
| `BASEPLATE_BASE_URL` | 選填，預設 `http://localhost:8080` |

以 curl 建立 PAT（在本機終端執行，不要貼進對話）：

```bash
# 1. 先登入取得 JWT（僅用於建立 PAT）
JWT=$(curl -s -X POST http://localhost:8080/api/auth/login \
  -H 'Content-Type: application/json' \
  -d '{"username":"<username>","password":"<password>"}' | jq -r .accessToken)

# 2. 建立 PAT（完整使用給 read+write；只查詢就只給 read）；明文只出現一次
curl -s -X POST http://localhost:8080/api/auth/tokens \
  -H "Authorization: Bearer $JWT" -H 'Content-Type: application/json' \
  -d '{"name":"mcp-agent","scopes":["applications:read"],"expiresInDays":90}'
# 取回應的 token 欄位填入 MCP client 設定檔的 BASEPLATE_TOKEN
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
- 未帶或 token 失效回 401 `UNAUTHENTICATED`（PAT 被撤銷或過期亦同）；
  設定了備援帳密時 server 會自動重新登入重試，僅設定
  `BASEPLATE_TOKEN` 時需使用者重新建立 PAT（或取得 JWT）並更新設定。
- PAT scope 不足回 403 `FORBIDDEN`；唯讀工具需 `applications:read`，
  寫入工具需 `applications:write`（write 不含 read，反之亦然）。
  PAT 無法管理 token、無法 approve/reject；delete/approve/reject
  亦未做成工具，刪除與核准留給人。
- Token 與密碼不得寫入 log、版控或對話；server 只存記憶體，
  不回傳、不記錄。

## 使用流程
1. 使用者在模型外以 curl 登入並建立 PAT（依需要給 read 或 read+write），或準備帳密。
2. 將 `BASEPLATE_TOKEN`（或帳密成對）寫入 MCP client 設定檔的 `env`。
3. 直接呼叫工具（list/get/create/update/submit），server 自動帶入憑證。

## 注意事項
- 不要要求模型提供、轉述或保管帳號、密碼或 token。
- PAT 明文只在建立當下顯示一次，遺失只能撤銷重建；疑似外洩時以
  `DELETE /api/auth/tokens/{id}` 立即撤銷（需 JWT）。
- demo 帳號僅供本機評估；正式環境應以 secret 管理機制注入 PAT，
  並設定合理的過期天數。
