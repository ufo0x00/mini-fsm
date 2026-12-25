# mini-fsm

一个无状态的有限状态机实现，JDK 8 编写，核心模块只依赖 slf4j-api。

## 定位

mini-fsm 面向简单的状态流转场景，例如审批流、订单状态、工单流转。它只负责三件事：校验一条状态转移是否允许、执行调用方提供的转移逻辑、发布转移过程中的事件。

它不维护当前状态。当前状态由业务方自己持有（保存在数据库字段或业务对象中均可），每次调用时传入起始状态和目标状态。因此状态机定义在加载后是只读的，可以被多个业务实例共享，也不存在状态并发访问的问题。

以下能力不在 mini-fsm 的范围内：守卫条件、节点生命周期钩子、持久化、流程编排、并行网关。如果业务需要这些能力，应直接使用 Spring Statemachine、Flowable 等成熟组件，而不是在 mini-fsm 上继续扩展。

mini-fsm 只提供两个扩展点：`FSMTransition` 执行实际的转移动作，`FSMEventHandler` 监听转移过程中发布的事件。

## 模块

- `mini-fsm-core`：状态机定义模型、跳转逻辑、事件发布，只依赖 slf4j-api
- `mini-fsm-spring-boot`：状态机定义的 XML/JSON 解析（门户类 `FSMResolver`），以及 Spring Boot 自动装配：启动时加载定义并注册容器中的事件处理器

## 快速开始

### 引入依赖

```xml
<dependency>
    <groupId>cn.ufo0x00</groupId>
    <artifactId>mini-fsm-core</artifactId>
    <version>0.1.5</version>
</dependency>
```

XML 和 JSON 定义的解析器（`FSMResolver`）位于 `mini-fsm-spring-boot` 模块中，本身不依赖 Spring Boot，也可以脱离自动装配单独使用。Spring Boot 项目直接引入 `mini-fsm-spring-boot`，它会传递引入 core：

```xml
<dependency>
    <groupId>cn.ufo0x00</groupId>
    <artifactId>mini-fsm-spring-boot</artifactId>
    <version>0.1.5</version>
</dependency>
```

### 定义状态机

状态机支持 XML 和 JSON 两种定义，二选一即可。

#### XML 定义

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

#### JSON 定义

```json
[
  {
    "id": "review",
    "states": [
      { "id": "uploding", "name": "资料上传中", "type": "start" },
      { "id": "reviewing", "name": "审查中", "type": "normal" },
      { "id": "rejected", "name": "审查不通过", "type": "normal" },
      { "id": "finished", "name": "审查通过", "type": "end" },
      { "id": "canceled", "name": "审查取消", "type": "end" }
    ],
    "edges": [
      { "fromId": "uploding", "toId": "reviewing" },
      { "fromId": "uploding", "toId": "canceled" },
      { "fromId": "reviewing", "toId": "rejected" },
      { "fromId": "reviewing", "toId": "finished" },
      { "fromId": "reviewing", "toId": "canceled" },
      { "fromId": "rejected", "toId": "canceled" },
      { "fromId": "rejected", "toId": "uploding" }
    ]
  }
]
```

JSON 由以下字段组成（与 XML 定义等价）：

| 字段 | 说明 |
| --- | --- |
| 根节点 | 数组，可包含多个 fsm 对象 |
| `id` | 状态机 ID，同一文件内唯一 |
| `states` | 状态数组；元素字段：`id`、`name`（缺省为空串）、`type`（只允许 `start` / `end` / `normal`，缺省为 `normal`） |
| `edges` | 边数组，可省略（表示没有边）；元素字段：`fromId`、`toId` |

#### 解析与校验

解析入口是 `cn.ufo0x00.minifsm.resolver` 包中的 `FSMResolver`。XML 与 JSON 只在“解析成 `List<FSM>`”这一步不同（XML 用 DOM 解析，JSON 用 Gson 直接反序列化并把缺省的 `name`/`type`/`edges` 补齐），之后的校验完全共用，任何一项不满足都会抛出 `FSMException`：

- 至少包含一个 fsm
- `fsm id` 和 `state id` 不能为空，同一个 fsm 内 `state id` 不能重复（忽略大小写）
- `type` 只允许 `start` / `end` / `normal`
- 每个 fsm 必须恰好有一个 `start` 状态
- 边的起点和终点都必须存在，同一对起止状态不能重复声明（忽略大小写）
- `end` 状态不能有出边

XML 解析的额外规则：根元素必须是 `<fsm-list>`，不允许出现上述之外的标签，并禁用 DOCTYPE（防止 XXE）。

### 加载和使用

```java
// 解析 XML；JSON 用 FSMResolver.resolveJson，用法一致
// 入参支持 String / InputStream / Path / byte[] 四种
List<FSM> fsms = FSMResolver.resolveXml(new FileInputStream("review.xml"));
List<FSM> jsonFsms = FSMResolver.resolveJson("[{\"id\":\"review\", ...}]");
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

事件发布时，先执行 `@FSMEventListener` 中列出了该事件的处理器，再执行全局注册的处理器，同一个处理器只执行一次。

## Spring Boot 集成

引入 `mini-fsm-spring-boot` 后自动装配生效，不需要额外编写配置类。同一份代码同时支持 Spring Boot 2 与 Spring Boot 3：Boot 2 通过 `META-INF/spring.factories` 发现自动装配类，Boot 3 通过 `META-INF/spring/org.springframework.boot.autoconfigure.AutoConfiguration.imports` 发现，两个文件都打包在 jar 中。启动过程依次完成两件事：

1. 按配置的资源位置解析 XML/JSON 定义，将每个状态机注册到 `FSMFactory`，注册 key 为 `fsm` 的 `id`；按文件扩展名选择解析方式，`.xml` 走 `FSMResolver.resolveXml`，`.json` 走 `FSMResolver.resolveJson`
2. 将容器中所有 `FSMEventHandler` 类型的 Bean 注册到 `FSMEventManager`

配置项只有一个，且为可选：

```properties
# 状态机定义资源位置（支持 xml 与 json），支持 Spring 资源模式，
# 默认为 classpath*:mini-fsm/*.xml,classpath*:mini-fsm/*.json
mini-fsm.locations=classpath*:mini-fsm/*.xml,classpath*:mini-fsm/*.json,file:/etc/mini-fsm/order.xml
```

将 XML 或 JSON 定义放在 `src/main/resources/mini-fsm/` 下即可被默认路径扫描到（测试模块的 `src/test/resources/mini-fsm/demo.xml` 即按此方式加载）。事件处理器声明为 Bean 即可自动注册：

```java
@Component
@FSMEventListener(FSMConstant.EVENT_NAME_AFTER_JUMP)
public class AfterJumpNotifier implements FSMEventHandler {
    @Override
    public void handle(FSMEvent event) { ... }
}
```

运行期用法与 core 模块一致，仍然通过 `FSMFactory.get("review").jump(...)` 调用。

Spring Boot 版本由根 pom 的 `dependencyManagement` 导入 `spring-boot-dependencies` BOM 统一管理，各模块不单独指定版本：

| 构建 | BOM 版本 | 要求 JDK | 用途 |
| --- | --- | --- | --- |
| 默认（Boot 2） | `2.7.18` | 8+ | 发布产物，同时兼容 Boot 2 与 Boot 3 应用 |
| `-Pboot3`（Boot 3） | `3.3.4` | 17+ | 以 Boot 3 依赖编译并运行同一套测试，做兼容性验证 |

spring-boot 模块只使用了 Boot 2 时代就存在的自动装配 API（`@Configuration`、`@ConditionalOnClass`、`ApplicationContextRunner` 等），因此默认构建出的 Java 8 字节码 jar 在 Boot 3 应用（JDK 17+）中同样可以直接使用，`boot3` profile 只是把依赖切换到 Boot 3 来验证这一点。发布请使用默认 profile；两个 BOM 版本都可以用 `-Dspring-boot.version=...` 临时覆盖。

日志依赖与 Spring Boot 版本解耦：core 只依赖 `slf4j-api`，编译基线为 1.7.36（用 slf4j 1.x API 编写的代码在 1.7 与 2.x 运行时上都可运行），不绑定任何日志实现。宿主应用中由宿主自己的 Spring Boot BOM 决定 slf4j-api 与日志实现的版本：Boot 2 使用 slf4j 1.7.x + logback 1.2.x，Boot 3 使用 slf4j 2.x + logback 1.4+/1.5.x，两者都能正常输出日志；`-Pboot3` 构建下 slf4j-api 也切换到与 Boot 3 对齐的 2.0.16。

## 开发

### 构建与测试

```bash
# 默认：Spring Boot 2.7.18，JDK 8 及以上
mvn test
# Spring Boot 3.3.4 兼容性验证，JDK 17 及以上
mvn -Pboot3 test
```

源码按 JDK 8 编译（默认 profile，产物为 Java 8 字节码，可在 JDK 8、17、21 上运行），`boot3` profile 以 JDK 17 为目标编译并针对 Boot 3 运行同一套测试。core 模块只依赖 slf4j-api，spring-boot 模块额外依赖 gson（版本由 Spring Boot BOM 统一管理）。测试用例为 JUnit 4 写法，spring-boot 模块通过 vintage 引擎在 Boot 2.7+ / Boot 3 的 JUnit Platform 上执行。core 的测试覆盖工具类、工厂、事件管理、跳转语义；spring-boot 模块的测试覆盖自动装配、自动装配元数据和 XML/JSON 解析校验。

### 代码约定

- 空值判断使用 `Objects.isNull` / `Objects.nonNull`；字符串判空使用 `FSMUtil.isBlank`，集合、Map 和数组判空使用 `FSMUtil.isEmpty`
- 字符串比较统一使用 `FSMUtil.equalsIgnoreCase`，该方法先去除首尾空白再忽略大小写比较，任一参数为空白时返回 `false`
- 解析器结构：`FSMResolver` 是唯一对外门户（`resolveXml` / `resolveJson`）；父类 `FSMBaseResolver` 负责入参判空、异常包装和全部校验逻辑（XML 与 JSON 共用）；`FSMXmlResolver` / `FSMJsonResolver` 继承父类，只实现 `parse`（解析成 `List<FSM>` 并补齐缺省值）。校验逻辑不分散到 `FSM` 等模型类
- 新增事件类型时，在 `FSMConstant` 中添加事件名常量，并在 `FSM.jump` 中发布
- 不使用 XML/JSON 定义时，可以直接构造 `new FSM(id, states, edges)`，再调用 `FSMFactory.register(fsm.getId(), fsm)` 注册

## 已知事项

- `FSMFactory` 和 `FSMEventManager` 使用静态全局容器，单元测试中注册的数据会在不同用例间残留。编写测试时应使用独立的 fsmId 或事件名进行隔离。
- 事件处理器是 Spring 代理对象时：CGLIB 子类代理能继承 `@FSMEventListener`（该注解带有 `@Inherited`），JDK 接口动态代理无法获取注解，会按全局处理器注册。这只影响分桶优化，不影响正确性。

## License

MIT，见 [LICENSE](LICENSE)。
