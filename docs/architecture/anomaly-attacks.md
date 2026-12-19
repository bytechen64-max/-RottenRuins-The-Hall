# 异常攻击与追踪弹体

## 边界与入口

- `core/anomaly/AnomalyState`：纯 Java 的逐类型进度、衰减时钟（默认延迟 60 tick、之后每 20 tick，可由构造器配置）和逐攻击者节流。状态归属于受害生物，不保存实体或世界。
- `gameplay/anomaly/AnomalyTimer`：短期时间窗枚举（冷易伤、热灼烧、塌缩禁疗、塌缩周期、酸破甲），只保存类型与截止 tick。
- `api/anomaly/AnomalyAttack`：类型、每次累积量、最小命中间隔声明；`AnomalyDamageSource` 在保留原伤害类型、位置与归因的同时携带异常声明及攻击者 UUID。
- `content/anomaly/HallAnomalyAttacks`：具体 hall 生物与技能的默认声明。
- `gameplay/anomaly/AnomalyEngine`：命中求值、持续效果、伤害放大与满层效果编排，状态与时间窗均通过能力读写。
- `gameplay/anomaly/AnomalyRuntime`：平台服务契约；由 HallMod 构造时安装 `ForgeAnomalyServices`。服务在调用时解析注册表／能力，不缓存玩家、世界或服务器。
- `overworld/registry/capability/anomaly/AnomalyCapability`：所有 `LivingEntity` 挂载的能力，持有 `AnomalyState`、`immuneUntil` 与 `AnomalyTimer`，负责 NBT、序列化、触发事件与适应 Buff；死亡 Clone 复制状态。它迁移自历史能力目录，仍保留该路径。
- `event/impl/AnomalyEventHandler` 仅转发 Forge 事件：`LivingDamage` 入队、`LivingHurt` 调伤害放大、`LivingTick` 结算、`LivingHeal` 拦截塌缩禁疗、`PlayerTick` 末发送同步；`AnomalyTriggerEvent` 与 `AnomalyDamageFilter`（忽略异常真伤）在事件层过滤。

声明了 `AnomalyAttack` 的伤害在 `LivingDamageEvent` 的 LOWEST 阶段进入服务端暂存队列（忽略取消事件），
在 PlayerTick END（玩家）或 LivingTick（其它生物）结算时才读取最终的取消标记与最终正伤害并累积。
这样保留原始扣血、归因与通知顺序，也能排除后续监听者取消、完全格挡或吸收完的伤害。
队列没有全局登记表；清空待处理事件后再执行玩法，不复制到重生玩家或存档。

`DirectHealth` 等成功改血绕过伤害事件的入口，在写血后对声明了攻击来源的伤害显式通知同一玩法入口；
回退到原版 hurt 时只走事件队列。同一攻击者／受害者／类型受 `AnomalyAttack` 的间隔去重（普通攻击为同 tick），
另有每类型 60 tick 的累积冷却；同一骷髅的多个弹体和同一施法者的多个黑洞共享节流。
异常自身的周期性伤害与爆发使用 `rotten_ruins:anomaly_true` 伤害类型且不携带攻击声明，不会递归累积。

## 当前默认值

异常对所有 `LivingEntity` 生效；创造、旁观玩家不累积。体型上限：尺寸 >=2.5 为 4、>=1.2 为 2、否则 1；
超过上限的类型不可叠加。10 点满层、满层清零后发布事件再获得对应 300 tick 适应 Buff 的顺序保留；
爆发后 200 tick 内不再获得该类型。适应只阻止对应进度增加。触发事件可取消，取消可阻止默认爆发，清零与适应仍执行。

| 生物／招式 | 异常 | 每次累积 | 最小间隔 |
| --- | --- | ---: | ---: |
| InfPlayer 普通攻击 | 热 | 1 | 同 tick 去重 |
| InfPlayer 剑气倍伤 | 热 | 2 | 20 tick |
| InfPlayer 坍缩爆发 | 冷 | 2 | 20 tick |
| InfEnderman | 冷 | 1 | 同 tick 去重 |
| 普通骷髅弹体爆炸 | 冷 | 2 | 20 tick |
| ghost 弹体接触 | 冷 | 1 | 20 tick |
| 斥候、追踪者、异常鱿鱼 | 纳酸 | 1 | 同 tick 去重 |
| 巨碑、壁垒 | 冷 | 2 | 20 tick |
| 碎骨者、重磅本体／炸弹／死亡爆炸 | 热 | 2 | 20 tick |
| 缠绕柱持续吸取 | 纳酸 | 1 | 20 tick |
| Hearthstone 坍缩攻击 | 热 | 2 | 20 tick |
| Collapsar 斩击 | 冷 | 2 | 20 tick |
| 黑洞持续伤害 | 冷 | 1 | 20 tick |
| 陨石持续范围伤害／陨石事件爆炸 | 热 | 1／2 | 20 tick |

每种异常独立计时：能力侧连续 61 tick（3 秒叠加冷却 + 1 tick，避免同刻衰减抵消）没有成功增加进度时首次减少 1 点，之后每 20 tick 减少 1 点；
再次增加只重置该类型的衰减计时。命令 set 同样重置计时，set 到 10 仍只设置而不触发。
进度与衰减时钟在死亡 Clone 中继续复制；短期攻击者节流与待处理命中不复制。

常态周期效果每 20 tick 结算一次：热造成 `max(0.5, 0.25% 最大生命)` 真伤并点燃；冷造成 `max(1, 0.2% 最大生命)` 真伤、缓慢与冻伤，并在水中／雨中／气泡中或雪地上减速；纳酸造成 `max(0.5, 0.15% 最大生命)` 真伤、虚弱，并腐蚀护甲（玩家随机一件护甲快速耗损，生物永久降低护甲值）；塌缩每 600 tick 造成 `max(1.5, 2.5% 最大生命)` 真伤并造成虚空伤害，同时骸物造成的伤害翻倍且禁疗（时间窗）。存在热异常时火焰／岩浆伤害 ×1.3（异常自身的 `on_fire` 不计）；冷易伤窗口内雨中／水中伤害 ×1.5。

满层爆发伤害按规格减半：热为 20% 真伤 + 火焰并在 5 秒内持续每秒灼烧，冷为 20% 真伤 + 窒息／冻伤，纳酸为 17.5% 真伤并短时破甲，塌缩为 10% 真伤并短时禁疗；旧适应效果数值保留在 `AnomalyEffects`。
异常真伤经 `ForgeAnomalyServices.trueDamage` 使用注册的 `rotten_ruins:anomaly_true` 伤害类型（`bypasses_armor`），先走 `AnomalyArc.absorbAnomaly`，剩余部分作用于生命并保证击杀有掉落。
普通伤害在存在异常弧护盾时只对生命造成 20%；只有异常伤害（声明式异常伤害或异常真伤）才会削减护盾，溢出的异常伤害继续作用到生命。
「治疗性异常单元」物品尚未实现，塌缩禁疗目前没有解除道具。

## 骷髅 ghost 分支

`core/anomaly/SkeletonShotCycle` 为每只骷髅保存独立计数，循环为 5 发普通、1 发 ghost，第 6、12、18 发为 ghost。
计数保存为骷髅 NBT `NormalShotsFired`，换目标不会重置。

`InfSkeletonArrowEntity` 共用实体类型与几何资源，由同步布尔字段 `GHOST` 选择贴图：
普通型 `hall_skeleton_arrow.png`；ghost 型 `hall_skeleton_arrow_ghost.png`。通用渲染器通过既有 `texture()` 扩展点获取资源，不添加具体实体分支。
非 Living 的自动实体模型 `GeoEntityModel` 同时读取 `IAutoRenderableEntity.translucentTexture()` 声明：
默认 false 保留 GeckoLib 的 cutout 渲染；ghost 返回 true 使用 `entityTranslucent`，保留 PNG 的部分 alpha 混合。
API 和实体只声明布尔值，不加载 RenderType 等客户端类型，渲染模式由客户端模型解释。

ghost 沿用追踪速度和转向参数，穿过方块与生物，不因接触或受攻击爆炸／消失。
目标失效时每 10 tick 尝试选择发射者的新目标或 32 格内最近的有效敌对生物。
接触判定使用本 tick 移动扫过的碰撞箱；每个接触目标每 tick 最多调用一次 `hurt(..., 2)`，
调用前后均将该目标 `invulnerableTime` 清零。盾牌、永久无敌、护甲等其余规则仍有效。
排除发射者、hall 同阵营、创造／旁观玩家；接触其他有效生物也会伤害。
ghost 寿命为 100 tick（5 秒），最后一个 tick 仍可接触伤害。普通型的爆炸、碰撞和 200 tick 寿命路径保留。
ghost 到期丢弃或被 kill 时，在服务端 remove 入口、实体尚未移除前发送一次喷射：24 个向外飞散的 END_ROD，
叠加少量原飞行速度与向上偏移，另加 8 个 POOF 作为消散烟雾。它只有视觉效果，不爆炸、不造成额外伤害。
仅处理 KILLED／DISCARDED；区块卸载和跨维度移除不播放，已移除实体不会重复喷射。

## 萨米使徒的动作与黑洞

`CollapsarEntity` 用同一个 GeckoLib 控制器混合待机、行走、攻击与阶段演出。服务端同步当前动作和起始游戏 tick，
客户端按同一时间轴取样。投锚动画结束且船锚落地后直接接落锚，转阶段和死亡力场接管时会中止当前招式。

`skill_1` 前 100 tick 是蓄力，随后生成黑洞并用 20 tick 收招。蓄力粒子和音效由服务端发出；
黑洞的视觉半径为 0.6 格，引力半径仍为 3 格，伤害半径仍为 2 格。该视觉半径仅由萨米使徒的生成入口传入。

## 存档、同步与验证

异常存档在能力 NBT 中保留 `heat/cold/acid/collapse` 顶层进度，并额外写 `IdleTicks` 衰减时钟、`NextAdd`（累积冷却）、`ImmuneUntil`（爆发免疫截止 tick）和 `Timers`（短期时间窗截止 tick）；玩家死亡 Clone 整体复制这些状态，构建新的 `AnomalyState` 与持久化字段映射。
S2C 的 `syncData`／`applySyncData` 仍只传进度，与持久化字段分开；包 ID、方向和 int+NBT 布局不变。所有生物每 20 tick 同步给追踪客户端一次，玩家同时同步给本人，供 HUD/Jade 读取。
弹体存档增加 `Ghost`，沿用 `Life`、OwnerUUID、TargetUUID；黑洞保存用于异常节流的 `AnomalyAttacker` UUID，不持有施法者对象。
主网络协议为 5，要求双方使用包含 ghost 与萨米使徒动作同步字段的同版模组。

`tools/tests/AnomalyStateTest.java` 是纯 JDK 回归用例，覆盖衰减边界、续击重置、类型隔离、
保存后恢复、溢出、逐来源节流、同 tick 去重和独立骷髅发射循环，不运行 Minecraft。
常规构建继续执行全部既有架构检查与空 classpath 核心编译，没有放宽门禁或重建耦合清单。

实机／视觉仍由用户验收：对照不同 hall 攻击累积、盾牌与吸收排除、适应与衰减、死亡／重进存档，
并检查骷髅第 6 发的半透明贴图、穿墙追踪、连续接触伤害、100 tick 消失时喷射粒子和普通弹体爆炸。

## 异常长铳（玩家武器）

### 分层与入口

- `core/anomaly/AnomalyMagazine`：双弹槽的装填／取弹顺序（槽 0 先于槽 1），不可变快照，不引用游戏类型。
- `gameplay/anomaly/AnomalyGunImpact`：一发命中的异常结算，构造 `AnomalyDamageSource` 并统一走
  `AnomalyEventHandler/ForgeEventHelpers 入队 → Flush → AnomalyEngine → AnomalyCapability` 链路，对玩家与生物一致。
- `content/anomaly/AnomalyLongGunProjectile`：弹丸实体，无重力、2.6 格/tick、40 tick 自灭，
  同步一个 byte 的弹药类型。
- `overworld/registry/items/AnomalyLongGunItem`：物品本身只声明参数与读写 ItemStack NBT，不保存玩家状态。
- 客户端入口 `client/gun/AnomalyLongGunClientHandler` 挂 `InputEvent.InteractionKeyMappingTriggered`：
  持枪时取消那一刀近战并发送 `AnomalyLongGunFirePacket`（走既有 `UniversalPacket` + `PacketActionRegistry`，
  不新增包序号）。服务端在 `AnomalyLongGunItem#tryFire` 里自行校验主手、弹槽与冷却。
- 渲染入口：1.20.1 的物品 ISTER 只能从 `Item#initializeClient` 取得，`client/entity/render/impl/AnomalyLongGunItemRenderer`
  只负责按 NBT 隐藏骨骼，不含玩法判断；这两条耦合已登记在 `tools/architecture/reviewed-coupling.txt`。

### 状态与模型骨骼

两个弹槽写在 ItemStack NBT：`ChamberA` / `ChamberB`，值为 `heat` / `cold` / `acid`，缺省即空槽。
两组骨骼同一时刻只显示一个：A2／B2 空槽、A3／B3 热、A4／B4 纳酸、A5／B5 冷，由渲染器在
`preRender` 里对 `BakedGeoModel#getBone` 逐个 `setHidden`。模型缓存为该物品独占，不跨物品泄漏。

右键（副手持 `heat/cold/acid_anomaly_extract`）装入第一个空槽并消耗 1 个，允许两槽混装；
左键按「A → B」顺序发射并扣掉该槽。左键与右键分别有 10 / 8 tick 冷却（走原版 `ItemCooldowns`）。
单发基础伤害 6，每次命中累积 2 点对应异常，同一攻击者／目标／类型间隔 10 tick。

### 资源与验证

资源为 `geo/anomaly_long_gun*.geo.json`（`format_version` 必须落在 GeckoLib 4.8.4 已知枚举内，
Blockbench 的 `1.21.110` 需改写为 `1.21.20`）、`animations/anomaly_long_gun*.animation.json`
（`attack` 后坐、`reload` 装填，均为触发式动画）、`textures/item/anomaly_long_gun*.png` 与
`models/item/anomaly_long_gun.json`（手写模型，已在 `ItemGenData` 白名单内）。

构建层验证：`checkArchitectureDependencies`、核心空 classpath 编译与 `build -x test` 全部通过。
实机／视觉仍由用户验收：装填混装、两组骨骼显隐切换、左键发射与命中三系异常、两种冷却、
第三人称的 `attack` / `reload` 动画以及弹丸飞行与命中粒子。
