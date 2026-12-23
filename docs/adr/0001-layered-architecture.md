# ADR-0001：分层架构与单向依赖

- 状态：已采纳（2026-12-23）
- 背景：8 天做完一个中小型 Web 应用，还要避免代码堆成“屎山”。
- 决定：
  1. 采用 controller → service → dao → model 的分层（Presentation-Domain-Data，见 Fowler 的
     PresentationDomainDataLayering）。
  2. 依赖只允许向下；controller 不 import dao，service 不 import jakarta.servlet，dao 不 import service。
  3. SQL 只在 dao；状态只由 state 包里的 TicketStateMachine 决定。
  4. controller 只做 HTTP 适配；service 负责业务规则和事务；dao 只做数据访问。
- 后果：
  - 容易按层找代码，容易替换任一层。
  - 多写一点点 DTO/转换代码，但能堵住“Servlet 里写 SQL”的经典屎山。
  - code review checklist：违反上面 4 条就打回。
