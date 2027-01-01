# 呼叫指南：查詢申請單列表

## 基本資訊
- Base URL：`http://localhost:8080`（環境變數 `BASEPLATE_BASE_URL` 可覆寫）
- 通用回應格式：成功回分頁 JSON；失敗回 ProblemDetail（含 `errorCode`、`traceId`）。

## 端點說明
- `GET /api/applications`
- 前置依賴：憑證已由環境變數注入（見 authentication.md），server 自動帶 `Authorization: Bearer <token>`；無 login 工具，模型不碰憑證。
- USER 只看自己的申請單；ADMIN 看全部。

## 必要參數
皆為 query 參數，可省略：
| 參數 | 類型 | 預設 | 說明 |
|------|------|------|------|
| page | int | 0 | 頁碼（0 起） |
| size | int | 20 | 每頁筆數，上限 100 |
| sort | string | createdAt | 排序欄位，僅允許 createdAt／updatedAt／title／status |
| ascending | boolean | false | true 為升冪 |

## 回應欄位
| 欄位 | 說明 |
|------|------|
| content[] | 申請單陣列（id/title/description/status/owner/createdAt/updatedAt/version） |
| page / size | 目前頁碼與每頁筆數 |
| totalElements / totalPages | 總筆數與總頁數 |

status 可能值：DRAFT／SUBMITTED／APPROVED／REJECTED。

## 限制規則
- sort 不在白名單回 400 `INVALID_SORT`。
- 未帶或 token 失效回 401 `UNAUTHENTICATED`。

## 使用流程
1. 確認 MCP client 設定檔的 `env` 已注入憑證（見 authentication.md）。
2. 直接呼叫本端點，依 totalPages 決定是否翻頁。

## 注意事項
- size 超過 100 會被截為 100，不報錯。
