# 呼叫指南：建立申請單

## 基本資訊
- Base URL：`http://localhost:8080`（環境變數 `BASEPLATE_BASE_URL` 可覆寫）
- 通用回應格式：成功回申請單 JSON（201）；失敗回 ProblemDetail（含 `errorCode`、`traceId`）。

## 端點說明
- `POST /api/applications`
- 前置依賴：憑證已由環境變數注入（見 authentication.md），server 自動帶 `Authorization: Bearer <token>`；無 login 工具，模型不碰憑證。
- 需要 `applications:write` scope 的 PAT（或登入 JWT）；唯讀 PAT 呼叫回 403。
- 建立者即 owner，初始狀態 DRAFT。

## 必要參數
| 參數 | 類型 | 必填 | 說明 |
|------|------|------|------|
| title | string | 是 | 標題，不可空白，上限 200 字 |
| description | string | 否 | 說明，上限 2000 字 |

## 回應欄位
| 欄位 | 說明 |
|------|------|
| id | 申請單編號，後續 update/submit 使用 |
| title / description | 建立時傳入的內容 |
| status | 固定 `DRAFT` |
| owner | 建立者帳號 |
| createdAt / updatedAt / version | 稽核欄位與樂觀鎖版本 |

## 限制規則
- title 空白或超長回 400 `VALIDATION_FAILED`。
- PAT 缺 `applications:write` scope 回 403 `FORBIDDEN`。
- 未帶或 token 失效回 401 `UNAUTHENTICATED`。

## 使用流程
1. 確認 MCP client 設定檔的 `env` 已注入具 write scope 的憑證。
2. 呼叫建立，記下回應的 `id`；需要送出時再呼叫 submit-application。

## 注意事項
- 建立只是草稿，不等於送出；核准/駁回不開放給 agent，由人處理。
