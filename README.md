# mini-fsm

一个无状态的有限状态机实现，JDK 8 编写，核心模块只依赖 slf4j-api。

## 定位

mini-fsm 面向简单的状态流转场景，例如审批流、订单状态、工单流转。它只负责三件事：校验一条状态转移是否允许、执行调用方提供的转移逻辑、发布转移过程中的事件。

它不维护当前状态。当前状态由业务方自己持有（保存在数据库字段或业务对象中均可），每次调用时传入起始状态和目标状态。因此状态机定义在加载后是只读的，可以被多个业务实例共享，也不存在状态并发访问的问题。

以下能力不在 mini-fsm 的范围内：守卫条件、节点生命周期钩子、持久化、流程编排、并行网关。如果业务需要这些能力，应直接使用 Spring Statemachine、Flowable 等成熟组件，而不是在 mini-fsm 上继续扩展。

mini-fsm 只提供两个扩展点：`FSMTransition` 执行实际的转移动作，`FSMEventHandler` 监听转移过程中发布的事件。

## 模块

- `mini-fsm-core`：状态机定义模型、跳转逻辑、事件发布和 XML 解析
- `mini-fsm-spring-boot`：Spring Boot 自动装配，启动时加载 XML 中声明的状态机并注册容器中的事件处理器

## 快速开始

### 引入依赖

```xml
<dependency>
    <groupId>cn.ufo0x00</groupId>
    <artifactId>mini-fsm-core</artifactId>
    <version>0.1.1</version>
</dependency>
```

Spring Boot 项目可以直接引入 `mini-fsm-spring-boot`，它会传递引入 core：

```xml
<dependency>
    <groupId>cn.ufo0x00</groupId>
    <artifactId>mini-fsm-spring-boot</artifactId>
    <version>0.1.1</version>
</dependency>
```

### 定义状态机

状态机通过 XML 定义：

```xml
<?xml version="1.0" encoding="UTF-8" ?>
<fsm-list>
    <fsm id="review">
        <!-- type 表示节点类型，取值为 start、end、normal，省略时默认为 normal -->
        <state id="uploding" name="资料上传中" type="start">
            <jump to="reviewing"/>
            <jump to="canceled"/>
        </state>

        <state id="reviewing" name="审查中">
            <jump to="rejected"/>
            <jump to="finished"/>
            <jump to="canceled"/>
        </state>

        <state id="rejected" name="审查不通过">
            <jump to="canceled"/>
            <jump to="uploding"/>
        </state>

        <state id="finished" name="审查通过" type="end"/>
        <state id="canceled" name="审查取消" type="end"/>
    </fsm>
</fsm-list>
```

XML 由以下四种元素组成：

| 元素 | 属性 | 说明 |
| --- | --- | --- |
| `fsm-list` | - | 根元素，可包含多个 `<fsm>` |
| `fsm` | `id` | 状态机 ID，同一文件内唯一 |
| `state` | `id`、`name`、`type` | 状态节点；`type` 只允许 `start` / `end` / `normal`，缺省为 `normal` |
| `jump` | `to` | `state` 的子元素，声明一条允许的有向边 |

解析在 `FSMXmlResolver` 中完成，并执行以下校验，任何一项不满足都会抛出 `FSMException`：

- 根元素必须是 `<fsm-list>`，且至少包含一个 `<fsm>`
- `fsm id` 和 `state id` 不能为空，同一个 fsm 内 `state id` 不能重复（忽略大小写）
- 每个 fsm 必须恰好有一个 `start` 状态
- `jump to` 不能为空，目标状态必须存在，同一对起止状态不能重复声明
- `end` 状态不能有出边
- 不允许出现上述之外的标签；同时禁用 DOCTYPE，防止 XXE

### 加载和使用

```java
// 解析 XML，入参支持 InputStream / Path / byte[]
List<FSM> fsms = FSMXmlResolver.resolve(new FileInputStream("review.xml"));
for (FSM fsm : fsms) {
    FSMFactory.register(fsm.getId(), fsm);
}

// 业务代码中，当前状态由业务自己保存（例如 order.status）
FSM fsm = FSMFactory.get("review");
String from = order.getStatus();          // 例如 "uploding"
String to = "reviewing";

fsm.jump(from, to, new ReviewCmd(order.getId()), (fromStateId, toStateId, cmd) -> {
    // 实际的转移动作：更新业务表、发送 MQ、写审计等，由业务方实现
    orderMapper.updateStatus(cmd.getOrderId(), toStateId);
});
```

如果只需要判断能否转移，而不执行转移动作：

```java
if (fsm.canJump(from, to)) { ... }
```

`jump` 的行为如下：

| 情况 | 结果 |
| --- | --- |
| `transition` 为 `null` | 直接返回，不执行任何操作 |
| `canJump(from, to)` 为 `false` | 只发布 `reject_jump` 事件，不执行 transition，也不抛异常 |
| 允许跳转 | 依次发布 `before_jump` 事件、执行 `transition.jump(fromStateId, toStateId, data)`、发布 `after_jump` 事件 |
| transition 执行时抛异常 | 包装为 `FSMException` 抛出，`after_jump` 事件不会发布 |

状态 ID 和状态类型的比较都先去除首尾空白，再忽略大小写。例如 `canJump("UPLODING", "Reviewing")` 同样返回 `true`。

### 事件监听

状态机在跳转过程中发布三类事件，名称常量定义在 `FSMConstant` 中：

| 事件名 | 时机 |
| --- | --- |
| `before_jump` | 跳转前 |
| `after_jump` | 转移成功之后 |
| `reject_jump` | 跳转被拒绝（`canJump` 返回 `false`） |

`FSMEvent` 包含字段：`name`、`fsmId`、`fromStateId`、`toStateId`、`data`，以及 `isStartState`（起点是否为 `start` 类型）和 `isEndState`（终点是否为 `end` 类型）。

事件处理器通过 `FSMEventManager.register` 注册。不区分事件的全局处理器接收所有事件：

```java
FSMEventManager.register(event -> {
    log.info("fsm={} {} -> {}", event.getFsmId(), event.getFromStateId(), event.getToStateId());
});
```

如果只关心特定事件，可以在实现类上标注 `@FSMEventListener` 并列出事件名：

```java
@FSMEventListener({FSMConstant.EVENT_NAME_BEFORE_JUMP, FSMConstant.EVENT_NAME_REJECT_JUMP})
public class JumpAuditHandler implements FSMEventHandler {
    @Override
    public void handle(FSMEvent event) {
        // 审计、通知等旁路逻辑
    }
}

FSMEventManager.register(new JumpAuditHandler());
```

注册时，标注了注解且值非空的处理器会按事件名分桶；未标注、值为空或使用 lambda 的处理器进入全局列表。发布时先回调命名桶中的处理器，再回调全局列表中的处理器，已经在前者执行过的处理器会被跳过，不会重复调用。事件名匹配忽略大小写和首尾空白，注解中出现空白事件名会在注册时抛出 `FSMException`。单个处理器抛出异常只记录日志，不影响其他处理器，也不影响主流程。

## Spring Boot 集成

引入 `mini-fsm-spring-boot` 后自动装配生效（通过 `META-INF/spring.factories` 注册），不需要额外编写配置类。启动过程依次完成两件事：

1. 按配置的资源位置解析 XML，将每个状态机注册到 `FSMFactory`，注册 key 为 `fsm` 的 `id`
2. 将容器中所有 `FSMEventHandler` 类型的 Bean 注册到 `FSMEventManager`

配置项只有一个，且为可选：

```properties
# 状态机 XML 的资源位置，支持 Spring 资源模式，默认为 classpath*:mini-fsm/*.xml
mini-fsm.locations=classpath*:mini-fsm/*.xml,file:/etc/mini-fsm/order.xml
```

将 XML 放在 `src/main/resources/mini-fsm/` 下即可被默认路径扫描到。事件处理器声明为 Bean 即可自动注册：

```java
@Component
@FSMEventListener(FSMConstant.EVENT_NAME_AFTER_JUMP)
public class AfterJumpNotifier implements FSMEventHandler {
    @Override
    public void handle(FSMEvent event) { ... }
}
```

运行期用法与 core 模块一致，仍然通过 `FSMFactory.get("review").jump(...)` 调用。

Spring Boot 版本由根 pom 的 `dependencyManagement` 导入 `spring-boot-dependencies` BOM 统一管理，各模块不单独指定版本。默认版本为 `2.0.7.RELEASE`，可以通过 `-Dspring-boot.version=...` 覆盖，或直接修改根 pom 中的属性。

## 开发

### 构建与测试

```bash
mvn test
```

源码按 JDK 8 编译，core 模块只依赖 slf4j-api。core 的测试覆盖工具类、工厂、事件管理、跳转语义和 XML 解析校验；spring-boot 模块的测试覆盖自动装配。

### 代码约定

- 空值判断使用 `Objects.isNull` / `Objects.nonNull`；字符串判空使用 `FSMUtil.isBlank`，集合、Map 和数组判空使用 `FSMUtil.isEmpty`
- 字符串比较统一使用 `FSMUtil.equalsIgnoreCase`，该方法先去除首尾空白再忽略大小写比较，任一参数为空白时返回 `false`
- XML 解析和所有校验逻辑都集中在 `FSMXmlResolver` 中，不分散到 `FSM` 等模型类
- 新增事件类型时，在 `FSMConstant` 中添加事件名常量，并在 `FSM.jump` 中发布
- 不使用 XML 定义时，可以直接构造 `new FSM(id, states, edges)`，再调用 `FSMFactory.register(fsm.getId(), fsm)` 注册

## 已知事项

- `FSMFactory` 和 `FSMEventManager` 使用静态全局容器，单元测试中注册的数据会在不同用例间残留。编写测试时应使用独立的 fsmId 或事件名进行隔离。
- 事件处理器是 Spring 代理对象时：CGLIB 子类代理能继承 `@FSMEventListener`（该注解带有 `@Inherited`），JDK 接口动态代理无法获取注解，会按全局处理器注册。这只影响分桶优化，不影响正确性。
- core 使用的 slf4j-api 为 2.x，与 Spring Boot 2.0.7 自带的 logback 1.2.x 绑定不兼容，日志输出会走 NOP，没有任何日志。宿主应用如需日志，应改用 logback 1.3+ 或其他 slf4j 2.x 绑定。

## License

MIT，见 [LICENSE](LICENSE)。
