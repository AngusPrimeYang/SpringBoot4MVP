# 呼叫指南：登入取得 JWT

## 基本資訊
- Base URL：`http://localhost:8080`（環境變數 `BASEPLATE_BASE_URL` 可覆寫）
- 通用回應格式：成功回資源 JSON；失敗回 RFC 9457 ProblemDetail，
  含 `errorCode`、`traceId`、`title`、`detail`、`status`。

## 端點說明
- `POST /api/auth/login`，公開端點，無前置依賴。
- 後續所有 `/api/applications` 呼叫都依賴本端點取得的 JWT。

## 必要參數
| 參數 | 類型 | 說明 |
|------|------|------|
| username | string | 帳號（demo：admin／user） |
| password | string | 密碼（demo 僅供本機評估） |

## 回應欄位
| 欄位 | 說明 |
|------|------|
| accessToken | JWT，後續以 `Authorization: Bearer <token>` 帶入 |
| tokenType | 固定 `Bearer` |
| username | 登入帳號 |
| role | `ADMIN` 或 `USER` |

## 限制規則
- 帳密錯誤回 401 `INVALID_CREDENTIALS`，不區分帳號或密碼錯誤。
- Token 不得寫入 log 或版控；MCP server 只存記憶體。

## 使用流程
1. 呼叫本端點取得 accessToken。
2. 將 token 存入 MCP server 記憶體，後續工具自動帶入。

## 注意事項
- 參數缺漏或空白回 400 `VALIDATION_FAILED`，含欄位錯誤清單。
