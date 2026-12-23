# ADR-0003：用 DTO 隔离接口，不外漏数据库对象

- 状态：已采纳（2026-12-23）
- 背景：直接把实体 `User` 序列化返回，会把 `password_hash` 也发出去；把数据库字段直接暴露到前端，
  以后改表就会牵连一大片。
- 决定：
  1. 接口入参用 `CreateTicketRequest`、`AssignRequest`、`TransitionRequest` 等 DTO。
  2. 接口返回用 `UserView`、`TicketView`、`TicketDetailView`、`PageResult` 等 `record`。
  3. `TicketDetailView` 带上 `events`、`attachments`、`allowedActions`（当前用户能做哪些动作）。
  4. `password_hash` 永不出现在任何响应里。
- 后果：API 形状稳定；但需要写转换方法（model → dto）。为了小项目，不做通用 Mapper。
