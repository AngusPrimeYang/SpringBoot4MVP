# 呼叫指南：送出申請單

## 基本資訊
- Base URL：`http://localhost:8080`（環境變數 `BASEPLATE_BASE_URL` 可覆寫）
- 通用回應格式：成功回更新後申請單 JSON；失敗回 ProblemDetail（含 `errorCode`、`traceId`）。

## 端點說明
- `POST /api/applications/{id}/submit`
- 前置依賴：憑證已由環境變數注入（見 authentication.md）；無 login 工具，模型不碰憑證。
- 需要 `applications:write` scope 的 PAT（或登入 JWT）；唯讀 PAT 呼叫回 403。
- 狀態流轉 DRAFT → SUBMITTED，僅 owner 可送出。

## 必要參數
| 參數 | 類型 | 必填 | 說明 |
|------|------|------|------|
| id | int | 是 | 申請單編號 |

## 回應欄位
同建立：id/title/description/status/owner/createdAt/updatedAt/version，`status` 為 `SUBMITTED`。

## 限制規則
- 非 DRAFT 重複送出回 409 `INVALID_STATE_TRANSITION`。
- 查無此單或非本人所有回 404 `NOT_FOUND`。
- PAT 缺 `applications:write` scope 回 403 `FORBIDDEN`。

## 使用流程
1. 以 get-application 確認內容無誤且狀態為 DRAFT。
2. 呼叫送出；之後等待人工核准（approve/reject 不開放給 agent）。

## 注意事項
- 送出後不可再修改；內容有誤需由人處理，agent 無刪除/撤回工具。
