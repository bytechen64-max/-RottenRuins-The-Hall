# 王庭炉石：冲击技能

王庭炉石（`rotten_ruins:hearthstone`）向 boss 改造的第一块：**可被躲开的冲锋技能**。
其余技能（治疗 / 强化 / 削弱 / 坍缩系 / 幻影 / 绑定）保持原样，改这里时不要顺带重排它们的优先级。

## 不做的事

**不按速度/向量摆骨骼姿态。** 曾经实现过（服务端算俯仰与侧倾、两个同步 float、客户端模型行为写
`group` 骨骼），已按要求移除。飞行就是悬浮平移，模型保持水平。不要再用
`ClientRenderRegistry.registerModelBehavior` 给这个实体加姿态骨骼行为。

## 边界与入口

| 职责 | 位置 |
| --- | --- |
| 冲击状态机 | `overworld/.../hall/apostle/HearthstoneEntity` 内部的 `ImpactPhase` + `tickImpactPhase` |
| 位移接管 | 同类的 `travel(Vec3)` 覆写 |
| 撞击判定 | 同类的 `resolveImpactContact` |
| 上一 tick 坐标 | 同类字段 `prevTickX/Y/Z`，每 tick 在 `super.aiStep()` 之前记录 |

实体只做逻辑，不接触 `PoseStack`、`CoreGeoBone` 或任何客户端类型；这一块没有客户端改动。

## 三段时序

| 阶段 | 时长 | 位移 | 说明 |
| --- | ---: | --- | --- |
| `WINDUP` | 12 tick | 沿锁定方向**倒退** 0.25 格/tick（约 3 格） | 唯一的躲避窗口；每 2 tick 沿冲锋线撒一排 `END_ROD` |
| `CHARGE` | ≤ 20 tick | 0.8 格/tick（≈16 格/秒） | 方向锁死；撞到生物或方块立即转入 `RECOVER` |
| `RECOVER` | 16 tick | 余速按 0.55 逐 tick 衰减 | 不放技能、不寻路，是玩家的反打窗口 |

**方向只在 `startImpact()` 里算一次**：目标碰撞箱中心 − 自身碰撞箱中心，垂直分量夹到水平分量的
±1 倍（俯冲角 ≤45°）。夹这一下有两个用处：保住"冲撞"的读法，并保证水平分量恒大于零 ——
否则目标在正上/正下时 `atan2` 给不出朝向，`lockImpactHeading()` 会把身体转到随机的 yaw 上。

冲程中 `tickImpactPhase()` 只读 `impactDir`，`lockImpactHeading()` 每 tick 把 yaw 按回去压制
`LookControl`。**不要为了"追得上人"在冲程里重算方向** —— 那会让这个技能失去唯一的反制手段。

## 位移为什么写在 travel

`travel(Vec3)` 里按相位设 delta，输入向量同时置 `Vec3.ZERO`。只有那里能保证"本 tick 设的 delta
就是本 tick 消耗的那一份"：`MoveControl` 在 aiStep 里已经写过 speed/zza，晚一步设置会被下一 tick
的 `moveRelative` 再叠一层，冲锋距离直接翻倍。

`tickChase` 与 `tickBinding` 在冲击期间直接返回，避免寻路/跟随和冲锋位移互相拉扯。

## 撞击判定

扫过「上一 tick 位置 → 当前位置」的合并体积，因为一 tick 走 0.8 格、只看当前碰撞箱会漏掉贴边目标。
扫描起点用实体自己记的 `prevTickX/Y/Z`；**不要用 `Entity#xo/yo/zo`** —— 那三个字段只在传送/读档时
由 `setOldPosAndRot` 写入，`move()` 并不维护，拿来当"上一 tick 的位置"会得到过时甚至恒等的值。

伤害是 `攻击力 × 1.5`，走普通攻击伤害源（护甲与盾牌仍生效），并带 `HEAT_HEAVY` 异常声明。
击退 1.1。撞墙不造成伤害，只吃硬直 —— 把冲锋引到墙上是有意义的操作。

选目标的条件：`Skill.IMPACT` 不在冷却、目标活着、距离在 4~26 格、`hasLineOfSight`。
冲锋途中不再改目标。

## 与既有系统的关系

- 冲击不参与过载：`isOverloaded()` 只挡坍缩系，冲锋照放。
- 冷却在**起手时**记录，读档中途退出不会让玩家白吃一发；相位本身不存档，读档后按 `NONE` 恢复。
- 幻影仍然完全不施法（`tryCastNextSkill` 对幻影不调用），因此不会出现幻影冲锋。

## 验证状态

已完成：`compileJava` 与 `checkArchitectureDependencies` 通过。

未完成（需实机验收）：后缩 3 格与 16 格/秒的手感、瞄准粒子在高速移动中是否够读、
撞墙硬直是否让玩家有反打时间。
