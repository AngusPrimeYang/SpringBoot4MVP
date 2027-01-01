# 呼叫指南：查詢單筆申請單

## 基本資訊
- Base URL：`http://localhost:8080`（環境變數 `BASEPLATE_BASE_URL` 可覆寫）
- 通用回應格式：成功回資源 JSON；失敗回 ProblemDetail（含 `errorCode`、`traceId`）。

## 端點說明
- `GET /api/applications/{id}`
- 前置依賴：憑證已由環境變數注入（見 authentication.md），無 login 工具；id 通常來自 list-applications 的結果。
- 僅 owner 本人或 ADMIN 可查。

## 必要參數
| 參數 | 類型 | 說明 |
|------|------|------|
| id | long | 申請單 id（path 參數） |

## 回應欄位
| 欄位 | 說明 |
|------|------|
| id / title / description | 基本資料 |
| status | DRAFT／SUBMITTED／APPROVED／REJECTED |
| owner | 建立者帳號 |
| createdAt / updatedAt | 建立與更新時間（ISO-8601） |
| version | 樂觀鎖版本 |

## 限制規則
- id 不存在回 404 `NOT_FOUND`。
- 非 owner 且非 ADMIN 回 403 `FORBIDDEN`。
- 未帶或 token 失效回 401 `UNAUTHENTICATED`。

## 使用流程
1. 確認 MCP client 設定檔的 `env` 已注入憑證（見 authentication.md）。
2. （可選）先 list-applications 取得 id。
3. 直接呼叫本端點。

## 注意事項
- 不要臆造 id；先列表確認存在再查詢。
