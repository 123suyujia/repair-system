# ADR-0004：不用框架，继续 Servlet + JDBC

- 状态：已采纳（2026-12-23）
- 背景：同类开源项目用了 Spring Boot / Vue / Go / React。我们的课程环境是
  Java 17 + Tomcat 10.1.62 + Jakarta Servlet 6 + MySQL；实验一已经用这套跑通四层结构。
- 决定：继续用 Servlet 6 + 手写 JDBC DAO + 原生 HTML/CSS/JS，不引 Spring / ORM / 前端框架。
- 理由：
  1. 课程验收环境一致，不用装 Node、不用配 Maven 大堆依赖；
  2. 老师能一眼看懂分层，重点在业务（状态机、SLA、权限）；
  3. 8 天时间宝贵，少踩框架配置的坑。
- 后果：要自己写 Json、事务模板、密码散列（都是 JDK 自带），但代码量很小、可控。
