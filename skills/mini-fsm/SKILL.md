---
name: mini-fsm
description: 在业务项目中正确使用 mini-fsm 无状态有限状态机（cn.ufo0x00:mini-fsm-core / mini-fsm-spring-boot）。当需要集成状态流转、定义状态机 XML/JSON、调用 jump/canJump、注册事件处理器时使用。
---

# mini-fsm 使用规范

## 心智模型

- 无状态：FSM 不保存当前状态。当前状态由业务持有（数据库字段或业务对象），每次调用传入 from/to。
- FSM 只做三件事：校验转移是否允许、执行调用方提供的 transition、发布事件。
- 只有两个扩展点：`FSMTransition`（转移动作）、`FSMEventHandler`（事件旁路逻辑）。
- 没有 getCurrentState、守卫条件、持久化、流程编排。需要这些能力时换 Spring Statemachine / Flowable，**不要在 mini-fsm 上扩展**。

## 集成步骤（Spring Boot 项目）

1. 引入 `cn.ufo0x00:mini-fsm-spring-boot:0.1.5`（传递引入 core；Boot 2/3、JDK 8+ 均可）。非 Boot 项目用 `mini-fsm-core` + `FSMResolver.resolveXml/resolveJson` 解析后 `FSMFactory.register(fsm)`。
2. 定义文件放 `src/main/resources/mini-fsm/*.xml` 或 `*.json`，启动时自动加载注册；可用 `mini-fsm.locations` 覆盖扫描路径。
3. 定义必须满足：恰好一个 `start` 状态；`end` 状态无出边；state id / fsm id 不重复；边的起止状态必须存在。违反抛 `FSMException`。
4. 事件处理器声明为 Spring Bean 即自动注册；`@FSMEventListener` 可选，标注后只订阅列出的事件，不标注接收全部事件。

## 调用方式

```java
FSM fsm = FSMFactory.get("review"); // fsm id 忽略大小写与首尾空白
boolean ok = fsm.jump(from, to, data, (f, t, d) -> {
    // 实际转移动作：更新业务表、发 MQ 等，由业务实现
});
// 只预检不执行：fsm.canJump(from, to)
```

## 易错点（必须遵守）

- `jump` 被拒绝**不抛异常**：只发布 `reject_jump` 事件并返回 `false`。业务必须检查返回值，不能靠 try/catch 判断转移失败。
- `transition` 为 null：返回 `false`，不发布任何事件。
- `transition` 抛异常：包装为 `FSMException` 抛出，`after_jump` 不发布。
- 成功路径事件顺序：`before_jump` → 执行 transition → `after_jump`。
- 状态 id、状态类型、fsm id、事件名的比较均为 trim + 忽略大小写。
- `end` 状态不能再跳出；`canJump` 对空白或未定义状态返回 `false`。
- 事件处理器异常被隔离（仅记日志），不影响主流程和其他处理器。
- 不要给 FSM 增加状态字段或包装持久化；定义加载后只读、可被多业务实例共享。

## 最小定义示例

XML：

```xml
<fsm-list>
    <fsm id="review">
        <state id="uploading" name="上传中" type="start"><jump to="finished"/></state>
        <state id="finished" name="完成" type="end"/>
    </fsm>
</fsm-list>
```

JSON（与上面等价，`edges` 可省略表示没有边）：

```json
[
  {
    "id": "review",
    "states": [
      { "id": "uploading", "name": "上传中", "type": "start" },
      { "id": "finished", "name": "完成", "type": "end" }
    ],
    "edges": [ { "fromId": "uploading", "toId": "finished" } ]
  }
]
```
