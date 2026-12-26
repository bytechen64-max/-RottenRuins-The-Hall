# null 实体与屏幕黑块

面向维护者的说明：`null` 是什么、它的黑块从哪来、要改手感/观感时该动哪几个数。
实现入口按用户要求放在 `overworld/registry/entities/population/misc/`（历史内容目录），
屏幕效果在 `client/rend/`，两者之间只有一条单向调用：渲染器登记 → 客户端屏效绘制。

## 文件清单

| 职责 | 文件 |
| --- | --- |
| 实体（站桩、静默、零收益） | `overworld/registry/entities/population/misc/NullEntity.java` |
| 实体注册 | `overworld/registry/EntityTypeRegistry.java` 的 `NULL` |
| 渲染器（画模型 + 登记本帧被渲染） | `client/entity/render/impl/NullEntityRenderer.java` |
| 屏幕黑块（投影 / 遮挡采样 / 绘制） | `client/rend/NullScreenCover.java` |
| 着色器注册 | `client/rend/SplendidingShaders.java` 的 `nullCoverShader` |
| 着色器资源 | `assets/rotten_ruins/shaders/core/rendertype_null_cover.{vsh,fsh,json}` |
| 占位模型 / 贴图 / 动画 | `assets/rotten_ruins/geo/null.geo.json`、`textures/entity/null.png`、`animations/null.animation.json` |
| 刷怪蛋 | `RegisterItem.NULL_SPAWN_EGG`（原版蛋形模板 + 两色染色，见 `ItemGenData.TEMPLATE_SPAWN_EGGS`） |

## 数据流

1. `NullEntityRenderer#render` 在画模型前调用 `NullScreenCover.beginCapture(entity)`，
   画完后 `endCapture(entity)`；每个 GeckoLib cube 画完时
   （`renderCube`）调用 `accumulateCube(poseStack.last().pose(), cube)`。
   - `pose` 是**这个 cube 最终提交给 GPU 的完整变换**：实体位移/yaw、
     GeckoLib 的倒地旋转（`deathTime`）、骨骼动画、cube 自己的 pivot/rotation 都在里面。
   - 把 cube 的每个顶点乘这个矩阵得到视空间坐标，再乘当前投影矩阵，累计
     `min/max` 屏幕坐标 —— 遮罩就是这些**真实模型顶点**的外接矩形，
     模型倒地/伸出去多少，矩形就跟到多少。
   - 同样的顶点再转回世界坐标，得到**模型的世界包围盒**，供遮挡采样使用。
   - 光影 shadow pass、隐身、旁观者不可见时 `beginCapture` 直接不启用采集。
2. `RenderLevelStageEvent.Stage.AFTER_SKY` 清空上一帧的登记。
3. `RenderLevelStageEvent.Stage.AFTER_LEVEL`：
   - 先用 `event.getFrustum()` 复核**扫描兜底**的登记；渲染器登记本身已过视锥剔除。
   - 用模型的世界包围盒做 **3×3×3 = 27 条方块射线**遮挡采样。全部被挡住就不画 ——
     用方块把生物（包括倒地后的模型）完全挡死时不会出现黑块。
     玻璃 / 树叶 / 冰这类 `canOcclude() == false` 的方块会被射线穿过去
     （每条射线最多穿 4 层，第 5 层起按看不见处理）。
   - 渲染器登记的矩形已经在采集阶段算好；扫描兜底没有顶点数据，退回碰撞箱投影。
   - 全程 NaN / Inf 防范：非有限顶点/矩形直接丢弃；着色器对 `vUV` 做 `isnan/isinf` 检查。
   - 投影矩阵临时换成 `[0,1]²` 正交，逐矩形画一个 `POSITION_TEX` 四边形，
     用 `rendertype_null_cover` 输出**纯黑**（不采样、无渐变、无噪点）。
4. 因为画在 `AFTER_LEVEL`，黑块盖住实体、名牌、影子与命中框，但不会盖住玩家的手和 HUD。

## 为什么是"矩形"而不是"剪影"

需求要的是一块**纯黑矩形**，所以取模型所有渲染顶点的屏幕外接矩形：
距离变化会缩放、转头会滑动、模型倒地/摆动时会跟着变，形态始终是一个不自然的黑方块。
要精确到逐像素剪影，需要把实体单独渲进 mask 再全屏合成（另一条管线）。

## 调参位置

| 想改什么 | 改哪里 |
| --- | --- |
| 临时关掉黑块看模型本身 | `NullScreenCover.COVER_ENABLED = false`（本地调试用） |
| 黑块四周留白（像素） | `NullScreenCover.PADDING_PIXELS` |
| 遮挡采样密度 | `NullScreenCover.OCCLUSION_GRID`（默认 3 → 27 条射线；调高更严格也更贵） |
| 实体是否消失、是否可推、是否静音 | `NullEntity` 对应覆写（`removeWhenFarAway`、`isPushable`、`getSoundVolume` 等） |

黑块的范围来自 GeckoLib 每个 cube 的顶点，所以换模型/加骨骼不需要改遮罩代码；
倒地、旋转、骨骼动画都会自动跟随。只有"扫描兜底"（渲染器没被调用）时才退回碰撞箱投影。

模型的骨骼名（`body` / `head` / `left_arm` / `right_arm` / `left_leg` / `right_leg`）
可以随便换，只要 `null.animation.json` 的 `idle` 里用的是同一套名字；
实体侧只硬编码了动画名 `idle`。

贴图 UV 约定（占位资源，换美术时留意）：眼睛用 `uv [48,48]` 的 8×8 白块，
其余 cube 共用 `uv [8,8]`；眼片前脸只占 1.4×0.9 texel，所以白块要留够余量，
别贴着暗像素画。眼睛是独立的小 cube，浮在脸前 0.2 单位。

## 已知边界

- 着色器只在运行时编译。构建期只能验证 Java 编译、JSON 语法与架构门禁；
  着色器是否通过 GLSL 编译、黑块观感如何，需要实机验收（见 `AGENTS.md` 的协作约定）。
- 排查"黑块没出现"时先看 `latest.log` 里的四行一次性日志：
  `<Shaders> rendertype_null_cover 已加载`、`[Null] 屏效处理器已到达 AFTER_LEVEL`、
  `[Null] 渲染器首次登记黑块`、`[Null] 黑块绘制: 登记=…`。四行能直接区分
  "实体没生成 / 着色器没加载 / 渲染器没登记 / 投影遮挡全被过滤"。
- 自定义着色器没加载成功时会退回原版 `position_color` 画纯黑矩形，
  保证黑块本身仍然可见。
- 黑块是屏幕空间一次性绘制，不写深度；挡在实体前面的方块会被一并涂黑。
  这是有意的"画面坏块"读感；若要改成被前景遮挡，需要改成按实体深度做深度测试的方案。
- 1.20.1 的 `ShaderInstance` **不解析** shader JSON 里的 `depthtest` / `depthwrite`
  （只解析 blend / vertex / fragment / attributes / samplers / uniforms）。
  深度的真实状态由 `NullScreenCover.drawBlackRects` 里的 `RenderSystem.*` 调用决定；
  改 JSON 里的深度键不会生效。
- 光影（Oculus/Iris）的 shadow pass 用 `ShaderPackDetector.isShadowPass()` 挡掉了，
  但主视图的最终合成仍由光影接管，与其它 `SplendidingShaders` 屏效同属"尽力而为"。
  透明方块穿透上限是 4 层；再厚的透明层会把黑块当成"看不见"。
- `accesstransformer.cfg` 把 `Entity` / `LivingEntity` 的所有方法放宽成了 public，
  所以实体里的 `getHurtSound` / `getDeathSound` / `getSoundVolume` 覆写必须是 public。
  类里的 `defineSynchedData` 空覆写也是同一原因：直接继承时 javac 会因
  `Mob` 那份 protected 与 `Entity` 那份 public 冲突而编译失败（本类实测），
  删掉之前先重新编译确认。
