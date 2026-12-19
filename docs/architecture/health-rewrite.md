# 服务端改血与 MeXin

`HealthAccess` 是存储和死亡入口。直伤、法术直写和显式斩杀读取 `HealthController.Outcome`，其中保留写入前读数、请求值、策略和写入后读数。设值命中、发生扣血、死亡开始各有独立判定。致死要求有限的实际读数小于等于零，写成零和写成负值在设值结果中仍有区别。显式斩杀先设置归因，再尝试负血和真实死亡流程，最后按原有强度走 hurt／kill 兜底。

## 血量修改事件

`HealthController.setHealth` 的对外请求、`HealthAccess.writeUsingSetter` 与 `SetHealthDieUnti.setDataHealth` 在真正写入前派发 `HealthModificationEvent`；原版 `LivingEntity.setHealth(float)` 则由 `LivingEntitySetHealthMixin` 在 HEAD 调整入参，同样进入 `HealthEngine.modifySetterArgument`。事件携带当前读数与将传给 `setHealth` 的目标参数；监听器可调用 `setTarget`，或用 `reduceDecrease` 在减血时提高目标值（最高回到当前血量，不反向治疗）。引擎内部的粘性重写使用已调整的目标，其写入线程标记和 `runWithSetterEventGuard` 会阻止 Mixin 重复派发。`platform/forge/badge/CollapsarBadgePassive` 只在服务端玩家装备彩章且 `isDecrease()` 时把原版 setter 的扣血参数提高 2；所有路径统一在这一个事件判断，避免原版 hurt 与直接改血重复减免。

尊重实体 setter 的调用走 `writeUsingSetter`。法术直写仍按原顺序投递 Forge 伤害事件，项目自己的吸血在回读后按实际扣血结算。异常队列读取带实际扣血的事件结果，法术 Post 也发送实际扣血量。受击表现、伤害配置和异常护盾继续由各自入口控制。

攻击型直伤在可读的实际扣血小于请求值时，可以用原伤害来源调用一次实体的 `hurt`。这次调用最多提交原攻击尚未扣除的部分，仍由实体自己的伤害上限、阶段、免疫和死亡流程结算。吸血和异常统计使用合并后的实际伤害。精确设值与显式斩杀沿用各自的结算方式。

## 存储选择与回滚

分析依赖 getter 的数据流。同步数据、字段、Map、数组槽和原子数值都有单独写法。派生值通过已识别的算式求逆，分支计划按回读判定实际生效。上次命中的计划在同一 Java 类上优先尝试，并在每次调用重新解析对象、键和槽位。运行时未解析的目标仍可进入已有的编码、setter、mutator、字段和最大血量回退。

可逆候选写入前登记原值。候选失败时反序还原，Map 快照保留键是否曾存在，镜像表跟随同一笔计划。setter、mutator 以及同步数据回调可有外部副作用，后续策略以当前读数继续，原版事件与回调仍可能观察到试写。

## MeXin 与跨 tick 重试

MeXin 在启动时索引已知的 `LivingEntity` 覆盖。钩子观察 setter、同步血量、明确的受伤和治疗以及死亡退出，服务端 tick END 执行写入。新结算替换旧观察，确认的新治疗或受伤结束旧观察。单个实体的预算有限，每 tick 最多检查 64 条并发起 8 次重写，耗时预算在各次重写之间检查。在观察间隔里发生重写时复用同一份死亡来源，吸血和伤害事件只属于原攻击。

变换器在副本上注入，写盘检验成功后采用。可容纳的 getter 类携带 MeXin 阶段的字节码快照，资源字节码仍可用于缺失快照的类。快照显示的是 MeXin 执行时看到的代码，所有计划都以实际运行回读验证。MeXin 关闭或覆盖未被索引时，结算使用原有写入和限次重试路径。

`tools/tests/HealthRewriteTest.java` 验证数值边界、分支和容器写入、镜像还原及有限重试。`tools/tests/MeXinTransformerTest.java` 在独立 JVM 校验注入。发布 JAR 的实际启动、联机行为和模组组合另行实机验收。
