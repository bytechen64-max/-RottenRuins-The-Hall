# 异常攻击与追踪弹体

## 边界与入口

- `core/anomaly/AnomalyState`：纯 Java 的逐类型进度和逐攻击者节流，进度不会自然衰减。状态归属于受害生物，不保存实体或世界。
- `gameplay/anomaly/AnomalyTimer`：短期时间窗枚举（冷易伤、热灼烧、塌缩禁疗、塌缩周期、酸破甲），只保存类型与截止 tick。
- `api/anomaly/AnomalyAttack`：类型、每次累积量、最小命中间隔声明；`AnomalyDamageSource` 在保留原伤害类型、位置与归因的同时携带异常声明及攻击者 UUID。
- `content/anomaly/HallAnomalyAttacks`：具体 hall 生物与技能的默认声明。
- `gameplay/anomaly/AnomalyEngine`：命中求值、持续效果、伤害放大与满层效果编排，状态与时间窗均通过能力读写。
- `gameplay/anomaly/AnomalyRuntime`：平台服务契约；由 HallMod 构造时安装 `ForgeAnomalyServices`。服务在调用时解析注册表／能力，不缓存玩家、世界或服务器。
- `overworld/registry/capability/anomaly/AnomalyCapability`：所有 `LivingEntity` 挂载的能力，持有 `AnomalyState`、`immuneUntil` 与 `AnomalyTimer`，负责 NBT、序列化、触发事件与适应 Buff；死亡 Clone 复制状态。它迁移自历史能力目录，仍保留该路径。
- `event/impl/AnomalyEventHandler` 仅转发 Forge 事件：`LivingHurt` 调伤害放大、`LivingTick` 结算、`LivingHeal` 拦截塌缩禁疗；`AnomalyTriggerEvent` 与 `AnomalyDamageFilter`（忽略异常真伤）在事件层过滤。

异常的累积途径仅剩萨米使徒（`CollapsarEntity`）的攻击命中：每次命中通过
`AnomalyRuntime.services().addProgress(victim, AnomalyType.COLLAPSE, 1)` 附加 1 点塌缩异常。
伤害事件、`DirectHealth` 改血与异常弹体不再自动累积异常进度；`AnomalyAttack` 声明保留为异常伤害标记，
但不再作为进度来源。另有每类型 60 tick 的累积冷却与逐攻击者节流。
异常自身的周期性伤害与爆发使用 `rotten_ruins:anomaly_true` 伤害类型且不携带攻击声明，不会递归累积。

## 当前默认值

异常对所有 `LivingEntity` 生效；创造、旁观玩家不累积。体型上限：尺寸 >=2.5 为 4、>=1.2 为 2、否则 1；
超过上限的类型不可叠加。10 点满层、满层清零后发布事件再获得对应 300 tick 适应 Buff 的顺序保留；
爆发后 200 tick 内不再获得该类型。适应只阻止对应进度增加。触发事件可取消，取消可阻止默认爆发，清零与适应仍执行。

| 来源 | 异常 | 每次累积 | 最小间隔 |
| --- | --- | ---: | ---: |
| 萨米使徒攻击命中 | 塌缩 | 1 | 每类型 60 tick 累积冷却 |

其它 hall 生物与玩家武器的攻击不再附加异常；`/anomaly` 调试命令仍可手动设置进度。
异常进度不会自然消退，死亡 Clone 继续复制进度；短期攻击者节流不复制（不保存衰减时钟）。
命令 set 只设置进度而不触发爆发，set 到 10 仍只设置而不触发。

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
普通船锚飞向停止实体模拟的区块时消失。未落地的船锚按服务端世界时间在 200 tick 后到期，Boss 独立检查这个期限，
即使锚已经停止 tick 也能继续选招。召唤数据缺少启动计时字段时沿用 900 tick 的初始倒计时。

`skill_1` 前 100 tick 是蓄力，随后生成黑洞并用 20 tick 收招。蓄力粒子和音效由服务端发出；
黑洞的视觉半径为 0.6 格，引力半径仍为 3 格，伤害半径仍为 2 格。该视觉半径仅由萨米使徒的生成入口传入。

`skill_4` 在动作第 30 tick 锁定裂空斩的落点和朝向，以这块固定落点为中心判定 12×18 格的命中范围。
地面显示沿斩击方向展开的白色裂纹。
第 35 tick 命中时播放 `black_flash.ogg`，屏幕黑闪持续 16 tick。
裂隙在动作第 51–61 tick 展开，全开后停留 34 tick，再于第 95–130 tick 渐隐。
上述动作时间从 6 tick 起手过渡结束后开始计时。
管理员可用 `/collapsar skill4 [radius]` 让同维度内附近的萨米使徒立即释放完整招式，默认半径为 32 格。
指令跳过施放前的启动和冷却条件，并跳过正在瞬移、转阶段、执行死亡力场或已在释放该技能的实体。

三格内可选短程普攻，三至五格半仍可使用 `skill_3` 和两套前踏连斩。近战范围内的专用技能之间至少穿插一轮普攻，
飞行中的船锚也允许继续普攻，落地后优先接落锚。普攻和技能收招分别为 8 与 12 tick，并在近战范围内停止随机后撤瞬移。
战斗动作加入 6 tick 过渡，命中和特效按过渡后的动画时间同步。晚收到动作的客户端只播放剩余过渡。

客户端在 `ClientEventHelpers` 为萨米使徒注册 `CollapsarBladeLayer`。GeckoLib 主渲染时跟踪根骨骼
`Waist`、刀尖 `A` 与握把 `B` 的枢轴。两端变换到根骨骼局部空间后，任一端的位移速度达到
0.35 格/tick 就开始绘制白色刀光。每次达标续接 2.5 tick，期间低速帧仍采样。停止采样后，
历史截面按各自 5 tick 的寿命淡出。轨迹沿插值后的世界位置从 B 铺到 A，复用 `TrackedSlashTrails`
的深度测试与延迟绘制。瞬移缩放或长时间离开视野会断开轨迹。该效果仅在客户端绘制，不参与命中判定。

萨米使徒在有存活攻击目标、转阶段或尾杀力场期间同步战斗状态。64 格内存活的非旁观玩家通过原版音乐管理器
播放流式曲目 `collapsar_battle`，曲目结束时若战斗仍在则重新播放。短暂丢失目标或追踪时继续播放，
连续 200 tick 未检测到战斗才恢复原版音乐选择。确认 Boss 死亡、玩家死亡、进入旁观或切离世界时立即结束。
`CollapsarMusicMixin` 仅由 Mixin 配置的 `client` 入口载入，其两条原版客户端依赖登记在审查清单。

## 存档、同步与验证

异常存档在能力 NBT 中保留 `heat/cold/acid/collapse` 顶层进度，并额外写 `NextAdd`（累积冷却）、`ImmuneUntil`（爆发免疫截止 tick）和 `Timers`（短期时间窗截止 tick）；玩家死亡 Clone 整体复制这些状态，构建新的 `AnomalyState` 与持久化字段映射。
S2C 的 `syncData`／`applySyncData` 仍只传进度，与持久化字段分开；包 ID、方向和 int+NBT 布局不变。所有生物每 20 tick 同步给追踪客户端一次，玩家同时同步给本人，供 HUD/Jade 读取。
弹体存档增加 `Ghost`，沿用 `Life`、OwnerUUID、TargetUUID；黑洞保存用于异常节流的 `AnomalyAttacker` UUID，不持有施法者对象。
主网络协议为 7，双方需使用支持裂空斩特效同步的同版模组。

`tools/tests/AnomalyStateTest.java` 是纯 JDK 回归用例，覆盖进度不自然衰减、保存后恢复、
溢出、逐来源节流、同 tick 去重和独立骷髅发射循环，不运行 Minecraft。
常规构建继续执行全部既有架构检查与空 classpath 核心编译，没有放宽门禁或重建耦合清单。

实机／视觉仍由用户验收：对照萨米使徒命中附加塌缩异常、进度不自然衰减、盾牌与吸收排除、适应、死亡／重进存档，
并检查骷髅第 6 发的半透明贴图、穿墙追踪、连续接触伤害、100 tick 消失时喷射粒子和普通弹体爆炸。

## 异常长铳（玩家武器）

### 分层与入口

- `core/anomaly/AnomalyMagazine`：双弹槽的装填／取弹顺序（槽 0 先于槽 1），不可变快照，不引用游戏类型。
- `gameplay/anomaly/AnomalyGunImpact`：一发命中的异常伤害结算，构造 `AnomalyDamageSource`
  并走统一的异常伤害类型；不再累积异常进度，对玩家与生物一致。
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
单发基础伤害 6，命中不再累积异常进度。

### 资源与验证

资源为 `geo/anomaly_long_gun*.geo.json`（`format_version` 必须落在 GeckoLib 4.8.4 已知枚举内，
Blockbench 的 `1.21.110` 需改写为 `1.21.20`）、`animations/anomaly_long_gun*.animation.json`
（`attack` 后坐、`reload` 装填，均为触发式动画）、`textures/item/anomaly_long_gun*.png` 与
`models/item/anomaly_long_gun.json`（手写模型，已在 `ItemGenData` 白名单内）。

构建层验证：`checkArchitectureDependencies`、核心空 classpath 编译与 `build -x test` 全部通过。
实机／视觉仍由用户验收：装填混装、两组骨骼显隐切换、左键发射与命中伤害、两种冷却、
第三人称的 `attack` / `reload` 动画以及弹丸飞行与命中粒子。
