# Enterprise API Baseplate Constitution

本 constitution 由既有 `specs/spec.md` 與 `docs/decisions/` 三份 ADR 提煉而成
（speckit-api-to-mcp skill 階段 1 審計後補齊），不取代、不重寫既有文件；
衝突時以 ADR 的決策紀錄為準，並回頭修訂本檔。

## Core Principles

### I. 一套服務層、兩個入口
業務規則只寫在 service 層（純 Java 簽名，不碰 servlet 型別）。
REST controller 與 MCP 工具都是薄 adapter；權限、驗證、狀態機、稽核
不得在任一入口重複實作。MCP 為外部 Node.js stdio server，經 HTTP
呼叫 REST API，因此稽核 source 目前為 `REST`（見 ADR 0003 的演進說明）。

### II. 統一錯誤合約
所有錯誤回應一律 RFC 9457 ProblemDetail，附穩定 `errorCode` 與
`traceId`；不得洩漏 stack trace 或內部訊息。MCP 工具必須原樣呈現
`errorCode`／`traceId`，不得吞掉或改寫（ADR 0002）。

### III. 安全預設值
Stateless JWT（HS256、環境變數提供密鑰）、BCrypt、method-level
`@PreAuthorize`、CORS 白名單、安全標頭。Token 不得寫入 log 或版控；
demo 帳號僅供本機評估，README 必須明示。**模型永遠不碰憑證**：
MCP 不得提供 login 工具（工具參數由模型填寫，憑證會經過模型
context 與 log）；憑證一律由 MCP client 設定檔的環境變數注入
（`BASEPLATE_TOKEN` 優先，或帳密成對由 server 自行登入），
驗證在模型視野外完成。人用 JWT、系統/agent 用 Personal Access
Token：PAT 具 scope（`applications:read`／`applications:write`）、
可撤銷、僅存 SHA-256 雜湊、明文只顯示一次，且不帶 ROLE 權限
（ADR 0004）；PAT 存取預設拒絕（default-deny）：僅能存取
SecurityConfig 宣告表中明列且 scope 相符的 endpoint，未宣告的
新 endpoint 對 PAT 一律 403；`BASEPLATE_TOKEN` 首選填唯讀 PAT。

### IV. 稽核不可繞過
寫入型業務動作以 `@Auditable` AOP 記錄 actor/action/resource/result/
duration/source，獨立交易（REQUIRES_NEW）確保業務 rollback 後仍留痕。
新增寫入 API 或 MCP 寫入工具時必須同步納入稽核。

### V. 測試鎖定行為
每個 acceptance criterion 至少一個 MockMvc 測試；`./mvnw test` 全過
才算完成。MCP 工具以 stdio JSON-RPC 實呼叫驗證（skill 階段 8），
不以「連得上」充當成功。

## 技術棧與通用格式

- Spring Boot 4.2.1 / Java 21 / Maven wrapper；單模組分包
  `platform` / `auth` / `sample`（ADR 0001）。
- 後端呼叫：JSON over HTTP，`Authorization: Bearer <JWT>`；
  回傳：資源 JSON 或 ProblemDetail；分頁回傳
  `content/page/size/totalElements/totalPages`，排序欄位白名單。
- MCP：Node.js + TypeScript，`@modelcontextprotocol/sdk`，stdio 傳輸，
  預留 SSE port 8895；Base URL 由環境變數 `BASEPLATE_BASE_URL` 提供，
  預設 `http://localhost:8080`。
- 資料庫：H2（dev/test）；PostgreSQL 為後續階段。

## 階段 3 約束的適配註記（speckit-api-to-mcp）

skill 階段 3 五條約束原為「既有系統薄封裝 API」設計（不改 DB schema、
沿用既有函式/ViewModel、新程式獨立檔案等）。本專案為 greenfield 底板，
API 與 schema 皆為自有，故適配如下，明文記錄、不默默忽略：

1. 新程式獨立檔案：適用（MCP 全部置於 `mcp/`，不汙染 Java 原始碼）。
2. 驗證／查詢沿用既有函式：適用於 API 層——MCP 不重做驗證，
   一律經 REST API 走既有 service 規則。
3. 不改 DB schema：本階段適用（MCP 唯讀工具、憑證環境注入，不需 schema 變更）；
   未來底板演進允許改 schema，但須更新 spec 與 ADR。
4. 沿用既有 ViewModel：對應為沿用既有 DTO 形狀
   （ApplicationResponse／PageResponse），MCP 不另造回應格式。
5. 共通架構有誤先詢問：適用，無例外。

## Governance

- 架構決策寫入 `docs/decisions/` ADR；規格變更先改 `specs/spec.md`。
- 個人作品集專案：不得宣稱生產經驗；對外文件維持英文 README，
  skill 產物（constitution／rules／呼叫指南）依 skill 使用繁體中文。
- 本 constitution 修訂須註明日期與理由。

**Version**: 1.0.3 | **Ratified**: 2027-01-01 | **Last Amended**: 2027-01-01
（1.0.1：移除 MCP login 工具，憑證改環境變數注入——模型永遠不碰憑證。
1.0.2：新增 PAT，原則 III 補「人用 JWT、agent 用 PAT」——agent 不應
持有人的短效全權限 JWT，改持唯讀、可撤銷的 scoped token。
1.0.3：PAT 改預設拒絕——scope 檢查由 service 層手動呼叫改為
SecurityConfig 宣告表，新增 endpoint 忘了宣告 scope 時 PAT 自動被擋，
不再不受限。）
