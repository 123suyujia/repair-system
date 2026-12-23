# ADR-0002：状态机集中裁决 + version 乐观锁

- 状态：已采纳（2026-12-23）
- 背景：工单有 6 个状态、8 个动作，很容易把 if/else 写散；两个人同时点“接单”会抢。
- 决定：
  1. 一张转换表放在 `TicketStateMachine`：from + action → to（再校验角色/归属）。
  2. 所有状态更新都带乐观锁：`UPDATE ... WHERE id=? AND status=? AND version=?`，
     affectedRows==0 → 409 CONFLICT。
  3. 每次流转写 `ticket_event`（谁、何时、动作、from→to、note），在同一事务里。
  4. 不用 synchronized / 分布式锁（单机、小规模，简单为上）。
- 后果：非法状态 / 并发冲突都有明确错误；时间线天然完整，统计和详情都靠它。
- 参考：spring5-20/campus-repair-system、shixun926-dotcom/CampusFix 的做法。
