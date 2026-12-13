# 07 · Mixin 与 Access Transformer（1.21.1）

> 核验材料：
> - `Spore_1.21.1_neoforge-master\src\main\resources\spore.mixins.json`（真实 1.21.1 mixin 配置）
> - `Spore_1.21.1_neoforge-master\src\main\templates\META-INF\neoforge.mods.toml`（真实 1.21.1 `[[mixins]]` 块）
> - **NeoForge 21.1.212 自带的 `META-INF/accesstransformer.cfg`**（21.1 运行期的 AT 语法就是这个）

---

## 7.1 `mixins.json`：删 `refmap`，`compatibilityLevel` → `JAVA_21`

1.20.1（本项目 `rotten_ruins.mixins.json`）：

```json
{
  "required": true,
  "minVersion": "0.8",
  "package": "org.bytechen.rottenruins.mixin",
  "plugin": "org.bytechen.rottenruins.mixin.ItemGlintMixinPlugin",
  "compatibilityLevel": "JAVA_17",
  "refmap": "rotten_ruins.refmap.json",
  "mixins": [ … ],
  "client": [ … ],
  "injectors": { "defaultRequire": 1 },
  "overwrites": { "requireAnnotations": true }
}
```

1.21.1：

```json
{
  "required": true,
  "minVersion": "0.8",
  "package": "org.bytechen.rottenruins.mixin",
  "plugin": "org.bytechen.rottenruins.mixin.ItemGlintMixinPlugin",
  "compatibilityLevel": "JAVA_21",
  "mixins": [
    "MixinAnimationController",
    "PlayerElytraMixin", "PlayerBlockPoseMixin",
    "SilentDaylightCooldownMixin",
    "FoodDataMixin",
    "PlayerNaturalHealingMixin"
  ],
  "client": [
    "CosmicAfterLevelMixin",
    "GameRendererAccessor",
    "GameRendererMixin",
    "GameRendererOculusMixin",
    "ScreenShakeMixin",
    "ItemInHandRendererMixin",
    "PlayerSlashRenderMixin",
    "ItemSlashThirdPersonMixin",
    "SlashItemCaptureMixin",
    "LevelRendererEmbeddiumMixin",
    "ItemRendererMixin",
    "MixinItemRendererCosmic",
    "MixinItemRendererTwitch",
    "OutlineReplayMixin",
    "CrimsonVowBlockMixin",
    "CreativeModeInventoryScreenMixin",
    "GuiGraphicsTooltipInvoker",
    "LivingEntityRendererEtherealMixin",
    "accessor.AccessorAbstractContainerScreen",
    "accessor.AccessorRenderStateShard",
    "TextEffectStringDecomposerMixin",
    "TextEffectClientLanguageMixin",
    "TextEffectStringRenderOutputMixin"
  ],
  "injectors": { "defaultRequire": 1 },
  "overwrites": { "requireAnnotations": true }
}
```

**改动只有 5 个字面量**：

| 项 | 1.20.1 | 1.21.1 | 原因 |
| --- | --- | --- | --- |
| `refmap` | `"rotten_ruins.refmap.json"` | **整行删除** | NeoForge 21.1 运行期就是 Mojang official 名，编译期与运行期同名，不需要 refmap；写了反而会因为文件不存在/内容过期出问题 |
| `compatibilityLevel` | `JAVA_17` | `JAVA_21` | Java 21 环境 |
| `plugin` | 保留 | 保留 | `ItemGlintMixinPlugin` 走 `IMixinConfigPlugin`，接口未变（`shouldApplyMixin` / `getMixins`），但**类内引用的目标类名要按 1.21 改** |
| `mixins`/`client` 列表 | 保留 | 保留 | 类名不变；但每个 mixin **文件内容**要跟着目标方法改名（见 7.3） |
| `minVersion` | `"0.8"` | `"0.8"` | NeoForge 21.1 捆绑的 Mixin 仍是 0.8.x |

`neoforge.mods.toml` 里声明（**1.20.1 的 `mods.toml` 里 `manifest` 之外手写 mixin 的方式作废**）：

```toml
# 1.21.1：src/main/templates/META-INF/neoforge.mods.toml（本项目用 generateModMetadata，所以写 templates）
modLoader="javafml"
loaderVersion="${loader_version_range}"
license="${mod_license}"

[[mods]]
modId="rotten_ruins"
version="${mod_version}"
displayName="RottenRuins"
description='''…'''
authors="${mod_authors}"

# ← 新增：mixin 配置必须在这里声明，否则不会被加载
[[mixins]]
config="rotten_ruins.mixins.json"

# AT 文件默认从 META-INF/accesstransformer.cfg 自动加载；显式声明也行：
#[[accessTransformers]]
#file="META-INF/accesstransformer.cfg"

[[dependencies.rotten_ruins]]
modId="neoforge"
type="required"
versionRange="[${neo_version},)"
ordering="NONE"
side="BOTH"

[[dependencies.rotten_ruins]]
modId="minecraft"
type="required"
versionRange="${minecraft_version_range}"
ordering="NONE"
side="BOTH"
```

文件改名：`src/main/resources/META-INF/mods.toml` → **`src/main/templates/META-INF/neoforge.mods.toml`**（本项目走 `generateModMetadata`）。
若不走模板展开，则放 `src/main/resources/META-INF/neoforge.mods.toml`。

---

## 7.2 Access Transformer：**名字全变**（SRG → official）

1.20.1（本项目 `accesstransformer.cfg`，SRG 名）：

```
public-f net.minecraft.world.entity.LivingEntity *()
public-f net.minecraft.world.entity.projectile.Projectile m_7380_(Lnet/minecraft/nbt/CompoundTag;)V
public-f net.minecraft.world.inventory.Slot f_40220_      # SRG = x
public-f net.minecraft.world.inventory.Slot f_40221_      # SRG = y
```

1.21.1（official 名；下面是 **NeoForge 21.1.212 自己的 AT 文件原文**，语法与命名风格的权威样例）：

```
public net.minecraft.advancements.CriteriaTriggers register(Ljava/lang/String;Lnet/minecraft/advancements/CriterionTrigger;)Lnet/minecraft/advancements/CriterionTrigger; # register
default net.minecraft.client.KeyMapping isDown # isDown
public-f net.minecraft.client.Options keyMappings # keyMappings
protected net.minecraft.client.gui.components.AbstractButton SPRITES
protected net.minecraft.client.gui.components.AbstractSelectionList$Entry list # list
protected net.minecraft.client.gui.components.AbstractSliderButton getSprite()Lnet/minecraft/resources/ResourceLocation; # getSprite
```

所以本项目那份要改成：

```
# 全字段/全方法放开（保留 *() 与 * 语法）
public-f net.minecraft.world.entity.LivingEntity *()
public-f net.minecraft.world.entity.LivingEntity *
public-f net.minecraft.world.entity.Entity *()
public-f net.minecraft.world.entity.Entity *

# 方法：用 official 名（SRG m_7380_ -> load，m_7378_ -> load，m_8097_ -> shoot）
public-f net.minecraft.world.entity.projectile.Projectile load(Lnet/minecraft/nbt/CompoundTag;)V
public-f net.minecraft.world.entity.projectile.Fireball shoot()V
public-f net.minecraft.world.entity.projectile.AbstractHurtingProjectile shoot()V

# 字段：f_40220_ = x，f_40221_ = y
public-f net.minecraft.world.inventory.Slot x
public-f net.minecraft.world.inventory.Slot y
```

### AT 语法速查（NeoForge 21.1 支持的前缀）

| 前缀 | 含义 |
| --- | --- |
| `public` | 只把成员改 public |
| `protected` | 改 protected |
| `default` | 去掉 `final` |
| `public-f` | public + 去 final（**1.20.1 本项目大量使用，语法未变**） |
| `protected-f` | protected + 去 final |
| 后缀 `*` | 该类**所有成员** |
| 后缀 `*()` | 该类**所有方法** |
| `# 注释` | 行尾注释（用 `#`，不要用 `//`） |
| 方法描述符 | `official 名 + (参数)L返回;`，**描述符里的类名也是 official**（`net/minecraft/nbt/CompoundTag`，不是 `net/minecraft/nbt/CompoundTag;` 之外的 SRG） |

> **怎样把 SRG 名换成 official 名**：本机**没有**可用的映射表 —— `neoforge-21.1.212-sources.jar` 里虽然有
> `forge.srg` 文件，但实测 **0 字节**（moddev 21.1 不再随包发 SRG 映射；`mcp/` 目录只剩 `Start.java`）。
> 所以只能按**语义定位**，三步：
>
> 1. 打开解包后的 official 源码目录（`%TEMP%\rr-apiref\nf212\net\minecraft\...`），直接读目标类的字段/方法列表；
> 2. 按 1.20.1 那份的**用途**认名字。例：`Slot` 里的 `f_40220_`/`f_40221_` 是界面坐标 → official 就是 `x`/`y`；
>    `Projectile.m_7380_(CompoundTag)` 是读盘 → `load(CompoundTag)`；`m_8097_()` 是发射 → `shoot()`。
> 3. 拿不准就写**描述符**（`load(Lnet/minecraft/nbt/CompoundTag;)V`），比裸方法名更能被 mixin 精确定位。
>
> 顺手的查找命令（在解包目录里搜公开成员）：
>
> ```powershell
> Select-String -Path "$env:TEMP\rr-apiref\nf212\net\minecraft\world\inventory\Slot.java" -Pattern '^\s+(public|protected|private)?\s*(final\s+)?int\s+\w+;'
> ```
>
> 反面教材：网上抄 SRG（`m_xxxxx_`）到 1.21.1 的 AT/mixin 里，编译能过（AT 不校验），运行期直接
> `Invalid AT entry` / `No method found`。

AT 也能在 `build.gradle` 里显式加多条路径（默认已自动加载 `META-INF/accesstransformer.cfg`）：

```groovy
neoForge {
    // 本项目这一行默认注释掉即可
    // accessTransformers.add('src/main/resources/META-INF/accesstransformer.cfg')
}
```

---

## 7.3 Mixin 文件内容的迁移（24 个文件）

`mixins.json` 只是名单，真正的活在这里。三类高频改动：

### (1) 方法签名按 official 名改

```java
// 1.20.1：@Inject(method = "m_8119_", at = @At("HEAD"))
// 1.21.1：
@Inject(method = "tick", at = @At("HEAD"), cancellable = true)
private void rottenruins$onTick(CallbackInfo ci) { … }
```

`@Inject` 的 `method` 可以写 official 名，也可以写描述符 `tick()V`。**建议写描述符**（重载多时不出错）：

```java
@Inject(method = "setHealth(F)V", at = @At("HEAD"), cancellable = true)
```

### (2) `@Redirect` / `@ModifyVariable` 的目标方法名同样要改

本项目 `PlayerNaturalHealingMixin`、`FoodDataMixin`、`PlayerBlockPoseMixin` 都是这一类。
方法名错了的表现是**启动期 mixin 报错**（`No method found`），不是编译错误 —— 所以这一节只能靠实机验收。

### (3) `@Shadow` / `@Accessor` 字段名

```java
// 1.20.1
@Shadow @Final private static ResourceLocation f_110145_;   // 例

// 1.21.1：直接用 official 名
@Shadow @Final private static ResourceLocation WIDGETS_LOCATION;
```

`@Shadow` 的字段**在 1.21.1 必须存在且名字正确**，否则启动期报 `Shadow field was not found`。

> 渲染类 mixin（`ItemRendererMixin`、`MixinItemRendererCosmic`、`GameRendererMixin`、`LevelRendererEmbeddiumMixin`、
> `CosmicAfterLevelMixin`）在 1.21 的渲染管线（`RenderType`/`VertexConsumer`/`PoseStack`→`Matrix4f` 混用、
> `RenderStateShard` 的变化）里改动极大，**归渲染 wave**，本节不承诺"照抄能编译"。

---

## 7.4 MixinExtras（NeoForge 自带，别再打包一份）

NeoForge 21.1 已内置 MixinExtras，可直接用：

```java
import com.llamalad7.mixinextras.injector.ModifyReturnValue;   // 无需额外依赖
```

**不要再**在 `build.gradle` 里加 `annotationProcessor` / `implementation` 的 MixinExtras —— 会与 NeoForge 内置版本冲突。

---

## 7.5 检查清单

- [ ] `mixins.json` 删 `refmap`、`JAVA_17` → `JAVA_21`
- [ ] `mods.toml` → `neoforge.mods.toml`（本项目路径：`src/main/templates/META-INF/`）
- [ ] `neoforge.mods.toml` 里加 `[[mixins]] config="rotten_ruins.mixins.json"`
- [ ] `accesstransformer.cfg` 里所有 SRG 名（`f_*` / `m_*`）用 `forge.srg` 反查换成 official 名
- [ ] `accesstransformer.cfg` 里描述符 `Lnet/minecraft/...` 的类名同样是 official（本来就是）
- [ ] 24 个 mixin 文件的 `method = "m_xxx_"` 全换 official 名/描述符
- [ ] `@Shadow` 字段名换 official
- [ ] 删掉自带的 MixinExtras 依赖声明

---

## 7.6 本节"待编译验证"

1. `refmap` 缺失时是否仍需要 `"minVersion"`；NeoForge 21.1 是否要求 `mixins.json` 里显式 `"plugin"` 指向的类实现新接口（`IMixinConfigPlugin` 未变，但 `select` 之外的钩子有变动）。
2. **没有 SRG→official 映射表可查**（`forge.srg` 为 0 字节，见 7.2）。SRG 名一律按语义重写；
   若某处语义认不出来（例如 `ScreenShakeMixin` 里的私有字段），先 `runClient` 让 mixin 报错，再按报错里的
   "expected method/field not found + 描述符" 反推 official 名，是更快的路径。
3. 启动期验证才是 mixin 的真验收：`./gradlew.bat runClient` 会打印 `Mixin apply failed` / `No method found`。
   **编译通过 ≠ mixin 生效**，这一条必须写进交付说明。

---

## 7.x AT 复核与两条原则（2026-12-08 实测补充）

### 现状核对（我们用 `javap -p` 直接读字节码，不靠猜）

`build/moddev/artifacts/neoforge-21.1.212-merged.jar`（从 Spore 工程复制）**没有应用 AT**：

```
Entity:      protected abstract void readAdditionalSaveData(CompoundTag)
             protected abstract void addAdditionalSaveData(CompoundTag)
             public Vec3 getDeltaMovement()
Projectile:  protected void addAdditionalSaveData(CompoundTag)
             protected void readAdditionalSaveData(CompoundTag)
Slot:        public final int x;  public final int y;      ← 仍是 final，说明 public-f 未生效
```

佐证：Spore 工程**没有** `src/main/resources/META-INF/accesstransformer.cfg`，它的 artifacts 天然不含 AT 变换；
`~/.gradle/caches/neoformruntime` 里也没有"已 AT"的 intermediate jar。
MDG 的 AT 是构建/运行时对 classpath 的**一次变换**，不产出可离线复用的 jar。

**因此 `rrJavacScan` 会把 `protected/private access in <被 AT 覆盖的类>` 单列为 `at-dependent` 桶，不计入 `real`。**
这桶条目在真实构建里会自动消失——**不是工作项，不要派给人修**。

### 原则 1：AT 写错不会报错，只会静默失效

cfg 里混用 SRG 名（`m_7380_` / `f_40220_` 等）在 official/mojmap 下**不会报任何错**，只是那条 AT 什么都不做。
所以每次改 cfg 之后必须用 `javap -p` 复核目标成员的可访问性/`final` 标志是否真的变了。

### 原则 2：**无法核实的条目宁可删掉，也不要保留一个猜的名字**

典型：`Fireball m_8097_()` / `AbstractHurtingProjectile m_8097_()`。
- `Entity.getDeltaMovement()` 在 1.21.1 已经是 `public`（`javap` 实测），根本不需要 AT；
- 本机**没有 SRG→mojmap 映射表**，`m_8097_` 到底对应哪个方法无法核实。

保留一个猜错的 SRG 名，比删掉它更危险：它看起来"有配置"，实际什么都不做，
下一个人会以为"AT 覆盖了"而不再检查。**宁可删掉，让缺失暴露出来。**

### 待办（交 AT owner，勿顺手改）

```cfg
# 应改为 mojmap（Projectile 自身仍是 protected，确实需要 AT）：
public-f net.minecraft.world.entity.projectile.Projectile readAdditionalSaveData(Lnet/minecraft/nbt/CompoundTag;)V
public-f net.minecraft.world.entity.projectile.Projectile addAdditionalSaveData(Lnet/minecraft/nbt/CompoundTag;)V

# 建议直接删除（getDeltaMovement 已 public + SRG 名无法核实）：
public-f net.minecraft.world.entity.projectile.Fireball m_8097_()
public-f net.minecraft.world.entity.projectile.AbstractHurtingProjectile m_8097_()

# 应改为 mojmap 字段名（AT 的真正作用是去掉 final）：
public-f net.minecraft.world.inventory.Slot x
public-f net.minecraft.world.inventory.Slot y
```

另：通配 `public-f ... LivingEntity *()` / `*`、`Entity *()` / `*` **不会影响子类**（字节码 access flags 按类存），
子类特有成员（如 `Projectile` 的上述两条）必须单独列。