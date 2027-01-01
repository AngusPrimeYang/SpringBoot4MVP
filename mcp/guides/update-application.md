# 呼叫指南：修改申請單

## 基本資訊
- Base URL：`http://localhost:8080`（環境變數 `BASEPLATE_BASE_URL` 可覆寫）
- 通用回應格式：成功回更新後申請單 JSON；失敗回 ProblemDetail（含 `errorCode`、`traceId`）。

## 端點說明
- `PUT /api/applications/{id}`
- 前置依賴：憑證已由環境變數注入（見 authentication.md）；無 login 工具，模型不碰憑證。
- 需要 `applications:write` scope 的 PAT（或登入 JWT）；唯讀 PAT 呼叫回 403。
- 只能改自己的申請單，且僅限 DRAFT 狀態。

## 必要參數
| 參數 | 類型 | 必填 | 說明 |
|------|------|------|------|
| id | int | 是 | 申請單編號 |
| title | string | 是 | 新標題，不可空白，上限 200 字（全量取代） |
| description | string | 否 | 新說明，上限 2000 字；省略視為清空 |

## 回應欄位
同建立：id/title/description/status/owner/createdAt/updatedAt/version，`version` 遞增、`updatedAt` 更新。

## 限制規則
- 非 DRAFT（已送出/核准/駁回）修改回 409 `INVALID_STATE_TRANSITION`。
- 查無此單或非本人所有回 404 `NOT_FOUND`（不洩漏存在與否）。
- PAT 缺 `applications:write` scope 回 403 `FORBIDDEN`；驗證失敗回 400 `VALIDATION_FAILED`。

## 使用流程
1. 先以 get-application 確認目前內容與狀態為 DRAFT。
2. 帶完整 title/description 呼叫修改（全量取代，非 patch）。

## 注意事項
- description 省略會清空原說明，修改前先讀回原值再決定是否保留。
