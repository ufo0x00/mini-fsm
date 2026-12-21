# mini-fsm

一个**无状态**的最简有限状态机（JDK8）。

## 组件定位

mini-fsm 只做三件事：**定义校验、状态转移回调、事件通知**。

- **无状态**：框架不保存任何"当前节点"。当前状态由业务方自己持有（数据库字段、内存对象等），每次调用把 `fromStateId` / `toStateId` 传进来，框架只负责判定这条边是否允许、执行转移逻辑、发布事件。
- **定义只读**：状态机定义（状态、边）从 XML 解析后即成为只读内存对象，运行期不再变化，线程安全。
- **扩展点极简**：只有 `FSMTransition`（转移动作）和 `FSMEventHandler`（事件监听）两个接口。

它刻意**不做**守卫条件、节点生命周期钩子、持久化、流程编排、并行网关这类能力——如果需求走到那一步，请直接使用 Spring Statemachine、Flowable 等成熟组件，而不是把 mini-fsm 硬扩成"小 BPM"。mini-fsm 适合审批流、订单状态、工单流转这类简单的线性/环回状态流转。

## 模块结构

```
mini-fsm
├── mini-fsm-core          # 核心：定义模型、跳转、事件、XML 解析（唯一依赖 slf4j-api）
└── mini-fsm-spring-boot   # Spring Boot 自动装配：启动时加载 XML、注册事件处理器 Bean
```

## 快速开始

### 1. 引入依赖

```xml
<dependency>
    <groupId>cn.ufo0x00</groupId>
    <artifactId>mini-fsm-core</artifactId>
    <version>0.1.1</version>
</dependency>
```

Spring Boot 项目直接引 `mini-fsm-spring-boot` 即可（会传递引入 core）：

```xml
<dependency>
    <groupId>cn.ufo0x00</groupId>
    <artifactId>mini-fsm-spring-boot</artifactId>
    <version>0.1.1</version>
</dependency>
```

### 2. 定义状态机 XML

```xml
<?xml version="1.0" encoding="UTF-8" ?>
<fsm-list>
    <fsm id="review">
        <!-- type代表节点的类型，只有三类：start、end、normal，默认就是normal -->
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

标签说明：

| 标签 | 属性 | 说明 |
| --- | --- | --- |
| `fsm-list` | - | 根元素，可包含多个 `<fsm>` |
| `fsm` | `id` | 状态机 ID，同一文件内唯一 |
| `state` | `id`、`name`、`type` | 节点；`type` 只允许 `start`/`end`/`normal`，缺省 `normal` |
| `jump` | `to` | `state` 的子元素，声明一条允许的有向边 |

解析时会做完整校验（全部集中在 `FSMXmlResolver`），不合法直接抛 `FSMException`：

- 根元素必须是 `<fsm-list>`，至少一个 `<fsm>`；
- `fsm id`、`state id` 非空，且 `state id` 在同一个 fsm 内唯一（忽略大小写）；
- 每个 fsm 必须**恰好一个** `start`；
- `jump to` 非空、目标 state 必须存在、同一对起止不能重复声明；
- `end` 状态不能有出边；
- 不允许出现预期之外的标签；禁止 DOCTYPE（防 XXE）。

### 3. 加载与使用

```java
// 解析 XML（InputStream / Path / byte[] 三种入参）
List<FSM> fsms = FSMXmlResolver.resolve(new FileInputStream("review.xml"));
for (FSM fsm : fsms) {
    FSMFactory.register(fsm.getId(), fsm);
}

// 业务使用：当前状态由业务自己存（例如 order.status）
FSM fsm = FSMFactory.get("review");
String from = order.getStatus();          // 例如 "uploding"
String to = "reviewing";

fsm.jump(from, to, new ReviewCmd(order.getId()), (fromStateId, toStateId, cmd) -> {
    // 真正的转移动作：更新业务表、发 MQ、写审计……由业务方实现
    orderMapper.updateStatus(cmd.getOrderId(), toStateId);
});
```

也可以先只做校验不入库：

```java
if (fsm.canJump(from, to)) { ... }
```

`jump` 的语义（无状态、不抛业务异常）：

| 情况 | 行为 |
| --- | --- |
| `transition` 为 `null` | 直接 return，什么都不做 |
| `canJump(from, to)` 为 `false` | 只发布 `reject_jump` 事件，不执行 transition，不抛异常 |
| 允许跳转 | 发布 `before_jump` → 执行 `transition.jump(fromStateId, toStateId, data)` → 发布 `after_jump` |
| transition 执行抛异常 | 包装为 `FSMException` 抛出，`after_jump` 不会发布 |

状态 ID 与类型比较均**忽略大小写和两端空白**（`FSMUtil.equalsIgnoreCase` 语义），例如 `canJump("UPLODING", "Reviewing")` 可以命中。

### 4. 事件监听

事件名常量定义在 `FSMConstant`：

| 事件名 | 时机 |
| --- | --- |
| `before_jump` | 跳转前 |
| `after_jump` | 转移成功之后 |
| `reject_jump` | 跳转被拒绝（`canJump == false`） |

`FSMEvent` 字段：`name` 事件名、`fsmId` 状态机 ID、`fromStateId` / `toStateId`、`data` 转移数据、`isStartState`（起点是否为 start）、`isEndState`（终点是否为 end）。

**全局监听**（接收所有事件）：

```java
FSMEventManager.register(event -> {
    log.info("fsm={} {} -> {}", event.getFsmId(), event.getFromStateId(), event.getToStateId());
});
```

**按事件名订阅**（推荐，避免无关回调）：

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

- 标注 `@FSMEventListener` 且值非空：注册时按事件名分桶，`publish` 时直接桶查，只回调订阅了该事件的处理器（性能上 O(订阅者) 而非 O(全部处理器)）；
- 未标注 / 值空 / lambda：进入全局列表，接收全部事件；
- `publish` 先执行命名桶、再执行全局列表；已在命名桶执行过的处理器会被跳过，不会重复执行；
- 事件名匹配忽略大小写与两端空白；注解里写空白事件名会在注册时抛 `FSMException`；
- 单个处理器抛异常只记日志（slf4j），不影响其他处理器也不影响主流程。

## Spring Boot 集成

引入 `mini-fsm-spring-boot` 后自动装配生效（`spring.factories`），无需任何代码：

1. 启动时按配置的资源位置解析 XML，逐个注册到 `FSMFactory`（key 为 `fsm id`）；
2. 容器中所有 `FSMEventHandler` 类型的 Bean 自动注册到 `FSMEventManager`。

配置（全部可选）：

```properties
# 状态机 XML 资源位置，支持 Spring 资源模式，默认为 classpath*:mini-fsm/*.xml
mini-fsm.locations=classpath*:mini-fsm/*.xml,file:/etc/mini-fsm/order.xml
```

把 XML 放到 `src/main/resources/mini-fsm/` 下即可被默认路径扫到。事件处理器直接声明成 Bean：

```java
@Component
@FSMEventListener(FSMConstant.EVENT_NAME_AFTER_JUMP)
public class AfterJumpNotifier implements FSMEventHandler {
    @Override
    public void handle(FSMEvent event) { ... }
}
```

使用方式与核心模块完全一致：`FSMFactory.get("review").jump(...)`。

**版本管理**：Spring Boot 版本统一在根 pom 的 `dependencyManagement` 里通过导入 `spring-boot-dependencies` BOM 管理，模块内不写死任何 Spring 依赖版本；默认 `${spring-boot.version}=2.0.7.RELEASE`，可用 `-Dspring-boot.version=...` 覆盖或直接改属性。

## 扩展与开发

### 构建与测试

```bash
mvn test
```

- JDK8 编译（`maven.compiler.source/target=1.8`），无第三方依赖（core 仅 slf4j-api）；
- 测试：core 46 个（工具类、工厂、事件管理、跳转语义、XML 解析与校验）+ spring-boot 3 个（自动装配）。

### 代码约定

- 空/null 判断统一用 `Objects.isNull` / `Objects.nonNull` 和 `FSMUtil.isEmpty`（Collection/Map/数组）/ `FSMUtil.isBlank`；
- 字符串比较统一用 `FSMUtil.equalsIgnoreCase`（trim + 忽略大小写，任一为空返回 false）；
- XML 相关的解析与**全部校验逻辑只写在 `FSMXmlResolver`** 内（内部类 `FSMListResolver` / `StrictErrorHandler`），不要在 `FSM` 等模型类里加校验；
- 新增事件名：在 `FSMConstant` 加常量，`FSM.jump` 处发布；
- 自定义定义来源（DB、注解、代码配置等）：自行构造 `new FSM(id, states, edges)` 后 `FSMFactory.register(fsm.getId(), fsm)` 即可，不需要经过 XML。

### 已知事项

- `FSMFactory`、`FSMEventManager` 是静态全局容器，单元测试里注册的数据会跨用例残留，测试请用独立 fsmId / 事件名隔离；
- 若事件处理器是 Spring 代理对象：CGLIB 子类代理可继承 `@FSMEventListener`（注解带 `@Inherited`）；JDK 接口动态代理取不到注解，会退回全局注册（仅损失分桶优化，不影响正确性）；
- 本组件 slf4j-api 使用 2.x，与 Spring Boot 2.0.7 自带的 logback 1.2.x 绑定不兼容（日志会走 NOP，无输出）；宿主如需日志，请换 logback 1.3+ 或其他 slf4j 2.x 绑定。

### 发布到 Maven Central

根 pom 已配置好 Central Portal 发布所需内容：MIT 协议/开发者/SCM 元数据、sources/javadoc 包、GPG 签名、`central-publishing-maven-plugin`（旧 OSSRH staging 地址已停用，会返回 402）。

发布前确认：

1. **settings.xml** 中配置了 Sonatype token 的 `<server>`，其 `id` 与根 pom 属性 `<sonatype.server.id>`（默认 `central`）一致；
2. **本机已安装 gpg** 且有可用的签名密钥。若 `gpg` 不在 PATH，把根 pom 属性 `<gpg.executable>` 改成 gpg.exe 的完整路径（正斜杠，如 `C:/Program Files/GnuPG/bin/gpg.exe`）。签名时会要求输入私钥口令；签名公钥需发布到公钥服务器（如 keys.openpgp.org）并通过邮箱验证，否则 Central 校验签名失败；
3. 执行 `mvn deploy`（IDEA 点 deploy 同效），插件会把发布包上传到 Central Portal；
4. 到 https://central.sonatype.com 门户 → Deployments 找到本次发布，校验通过后点 **Publish**（根 pom 里 `<autoPublish>true</autoPublish>` 可改为自动发布）。

## License

MIT（见 [LICENSE](LICENSE)）。