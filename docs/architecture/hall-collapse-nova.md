# Hall：坍缩星核（White Nova）

所有 hall 生物的坍缩技能共用同一套外观 `WHITE_NOVA`。首个持有者是 `hall_player`，
其余生物通过通用施放器 `CollapseCast` 接入，只换数值与释放条件。

## 边界与入口

| 职责 | 位置 |
| --- | --- |
| 通用施放器（冷却 / 起手 / 跟随 / 爆发 / 维持真伤 / 收尾） | `overworld/.../hall/skills/CollapseCast` |
| `hall_player` 的时间轴（自带减速/击退/粒子，未迁到施放器） | `overworld/.../hall/infected/InfPlayerEntity#tickCollapseSkill` |
| 坍缩类型 | `CollapseEntity.CollapseType.WHITE_NOVA`（追加在末尾，既有 ordinal 不变） |
| 出场粒子 | `CollapseEntity#spawnGatherParticles` / `spawnBurstParticles`（客户端 tick） |
| 冲击波释放 | `CollapseEntity#onServerPhaseChange`（只在 SPAWN → MAINTAIN 放一圈 `ShockwaveEntity`） |
| 爆发音效 | `SoundEventRegistry.COLLAPSE_BURST`（`assets/rotten_ruins/sounds/collapse_burst.ogg`），同一处广播 |
| 三段渲染 | `client/.../render/impl/CollapseRenderer#renderWhiteNova` |
| 调试入口 | `/collapse spawn nova [spawnDur] [maintainDur] [endDur] [color1] [color2] [radius]` |

实体侧只有逻辑与粒子，几何全在 client；`CollapseEntity` 不接触任何客户端类型。
`CollapseEntity#getElapsedTicks()` 是两端共用的时间读数（客户端按同步的 `LiveTime` 反推，最多滞后一次同步间隔）。

## 设计边界（已定稿）

- **所有生物的坍缩技能共用 `WHITE_NOVA` 这一套外观**（末地烛汇聚 → 白色填充二十面体 + 白色粗边 → 膨胀淡出）。
  新接一个生物 = 复用同一个 `CollapseType`，只换数值与释放条件；不要再给它单独设计造型。
- 差异只允许出现在这些维度上：半径（`CollapseEntity#getRadius`）、三段时长、每 tick / 单次伤害、冷却、
  释放位置（本体脚下 / 命中点 / 目标脚下）、是否跟随本体、是否带控制。
- 「造型」相关的常量（`NOVA_FACE_ALPHA`、`NOVA_EDGE_RATIO`、`NOVA_LIFT_RATIO`、`NOVA_GROW_TICKS`、
  `NOVA_SPAWN_TRANSITION_RATIO`、汇聚半径 `NOVA_GATHER_RADIUS`）是全局口径，不要按生物分叉。
- `CollapseType` 其余五个值保持现状：`DODECAHEDRON` 仍被王庭炉石使用，其余仅作 `/collapse` 调试入口。

## 现有持有者与参数

| 生物 | 半径 | 出场/持续/结束 | 爆发 | 维持期真伤 | 冷却 | 中心 | 跟随本体 |
| --- | ---: | --- | --- | --- | ---: | --- | --- |
| `hall_player` | 6 | 80/80/20 | 3× 攻击 + 击退 + 缓慢 I | 2/tick | 300 | 本体脚下 | 是 |
| `hall_enderman` | 4 | 30/20/10 | 1.2× 攻击 + 缓慢 I | — | 200 | 本体脚下 | 是 |
| `bonecrusher` | 5.5 | 20/20/10 | 1.5× 攻击 + 强击退 | — | 冲撞自带 300 | 本体脚下 | 是 |
| `rampart` | ≈7（按碰撞箱） | 20/≈88/12 | 每 10 tick 一次范围伤害（自带实现） | 非真伤 | 600 | 本体脚下 | 否 |
| `heavy_bomb` | 5 | 60/40/10 | 1.5× 攻击 + 击退 | — | 240 | 目标脚下 | 否 |
| `hall_skeleton` | 3.5 | 20/20/10 | 1.0× 攻击 | 1/tick | 160 | 目标脚下 | 否 |

`hall_player` 保留自己的流水线（爆发附带减速/击退/末地烛粒子，且伤害走 `effectiveAttackDamage × 3`），
其余五个走 `CollapseCast`；两者共用同一个体积实体、同一条渲染路径、同一套冲击波与音效。

> 维持段时长不能填 0：`CollapseEntity#getPhase()` 会从 `SPAWN` 直接跳到 `END`，
> 星核来不及长出来，而且冲击波与爆发音效都挂在 `SPAWN → MAINTAIN` 上。
> 不需要持续伤害的单位请给一个 1s 左右的维持段（`.tick(0)` 关掉伤害即可）。

## 渲染预算（配置项）

客户端每区块最多渲染几个星核由 `SplendidingConfig.collapseRenderPerChunk` 决定（Cloth Config 面板里可改）：

- `-1`（默认）= **无限**，按距离排序后全画；
- 正数 = 每区块保留最近的 N 个，其余按"离相机更远"淘汰。

读取点在 `CollapseRenderHandler#perChunkLimit()`；配置未加载或值为 `≤0` 时同样按无限处理。
这是纯客户端表现开关，不影响服务端的伤害与冷却。

## 三段时序（技能默认参数）

| 阶段 | 时长 | 表现 |
| --- | ---: | --- |
| `SPAWN` 出场 | 80 tick（4s） | 前 3s：中心 8 格内喷 `END_ROD`，可用半径按 `8·(1−p)²` 收束并带朝心 + 切向速度；地面白色收束圈同步缩小；中心白核渐亮。最后 1s：**过渡段**（`NOVA_SPAWN_TRANSITION_RATIO`）—— 圈已收完，白核改成高频脉动，读作"蓄满了"。**本体照常行动**（可移动、近战、大跳），坍缩中心每 tick 跟随本体脚下 |
| `MAINTAIN` 持续 | 80 tick（4s） | 爆发那一帧起 12 tick 内 0 → 6 格长出白色二十面体（`easeOutBack`，轻微过冲）：20 个三角面填充白 + 陨石式白色粗边 + 反向自转外壳 + 中心亮核；开头约 4 tick 叠一层衰减白闪。星核停在爆发点，不再跟随；**范围内每 tick 2 点真伤** |
| `END` 结束 | 20 tick（1s） | 星核膨胀到 1.25 倍并淡出。**不迸发任何光束**（升降光柱、汇聚光束、扫射光束全部去掉），结束帧只有星核本身 |

**维持阶段持续伤害**：`tickMaintainDamage` 每 tick 对中心 6 格内的非王庭单位调用
`SetHealthDieUnti.damage(victim, this, 2)` —— 该入口自带**创造/旁观豁免**与**0 伤害受击表现**
（每次调用先清目标无敌帧再 `hurt(source, 0)`，所以逐 tick 连续触发、不会被原版 10 tick 无敌帧吃掉一半；
原版吞掉 0 伤害时手动补 `hurtTime`）。血量本身仍是直接改血：护甲 / 抗性药水 / 伤害吸收 / 无敌帧全部不参与，
血尽时补原版死亡流程。过滤口径与爆发一致（`canHitWithRangeAttack`）。80 tick 全吃 = 160 点，
所以这是"必须立刻离开"的领域。

**冲击波**（`ShockwaveEntity`，纯视觉、不带伤害）：**只有正式爆发那一圈** —— `SPAWN → MAINTAIN` 那一帧在中心放
厚壳波（速度 26、半径 10、寿命 14 tick，比 6 格伤害判定先到）。结束阶段不推波。
放在坍缩实体里而不是召唤方，所以 `/collapse spawn nova` 预览时冲击波同样在场；读档后 `prevPhase` 会对齐当前阶段，不会重放已放过的波。

**爆发音效**：`collapse_burst`（`SoundEventRegistry.COLLAPSE_BURST`，音频是 Kenney Sci-fi Sounds 的
`explosionCrunch_001.ogg`，放在 `assets/rotten_ruins/sounds/collapse_burst.ogg`），与冲击波同一 tick 在坍缩中心
`playSound(null, x, y, z, ..., HOSTILE, 1.6, 1.0)` 广播；字幕键 `subtitles.rotten_ruins.collapse_burst`。
`sounds.json` 由 datagen（`SoundData`）生成。hall 玩家侧的 `WARDEN_SONIC_BOOM` 已去掉，避免两声叠加糊掉爆炸 crunch。

满径取自 `CollapseEntity#getRadius()`（技能写 6，`/collapse` 的 `radius` 也会写进这个字段）。
实体原点在地面（本体脚下），星核几何中心另抬 `0.5 × 半径`：球底正好压地，不会被地形切掉半个；
收束圈仍然贴地。

## 数值与判定

- 冷却 300 tick（15s），触发距离 9 格。中心钉在**本体脚下**并每 tick 跟着走（`followCollapse`）：这是"边跑边读条的移动领域"，
  玩家要躲的是它脚下那 6 格，而不是起手瞬间的固定坐标。
- 跟随的平滑度：服务端在 `tick()` 的 `super.tick()`（位移结算处）之后 `setPos` 体积；客户端由
  `CollapseRenderer.renderOne` 用 `Mth.lerp(partialTick, xo, getX())` 三轴插值，所以移动中不会一 tick 一跳。
- 爆发伤害 = `effectiveAttackDamage × 3`，球形半径 6，另附加 40 tick 缓慢 I。
- 冲击波推人：伤害之后按「中心 → 受害者」水平方向 `knockback(1.6)` + `push(0, 0.35, 0)`；目标压在中心上时退回 +Z。
- 过滤口径与近战扇形一致（`canHitWithRangeAttack`）：创造 / 旁观 / 王庭同阵营不受伤。
- 与近战、剑气、大跳互不阻塞：只用自己的冷却字段，不占 `doHurtCooldown`、也不触发攻击动画。
- 假死（爆体）/ 死亡 / `isNoAi()` 会清掉起手状态并收掉体积，避免复活或重进世界后隔空结算。

## 验证状态

已完成：`compileJava`、`build -x test --offline`（含 `checkArchitectureDependencies` 等全部依赖门）。

未完成（需实机验收）：8 格汇聚粒子的读法、填充白在光影下的实心度、每 tick 2 点真伤在 4s 维持期里的压迫感是否过强。
