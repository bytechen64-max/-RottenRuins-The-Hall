# 08 · 经验与模式（增补卷）

> 本卷不重复 01–07 的"怎么改"，只记录 **2026-12-08 这一天用错误换来的东西**：
> 哪些数字不可信、哪些形态可照抄、脚本改 java 会在哪里咬人、哪些坑在 1.20.1 就已经存在。
> 写给"明天接手、没有上下文"的人。每条都带**文件:行**或**可复现命令**，没有空话。
>
> 签名核对源统一为 `%TEMP%\rr-apiref\nf212\`（NeoForge 21.1.212 + Minecraft 1.21.1 全部 `.java`，6315 文件）。

---

## A. 测量可信性（今天最贵的一课）

### A.1 三种假数字

| 类型 | 症状 | 怎么识别 | 现在的防护 |
| --- | --- | --- | --- |
| **坏 jar → 假 0** | `javac` 直接**退出**（非 0 码或异常终止），扫描器把"没输出"当成"没错误"；报告 `errors = 0` 但 `classes = 0` | ① 看 `class` 文件数是否为 0；② 看扫描器有没有 `exit code`；③ 手工跑同一命令比对 | 扫描器输出必须同时给 `sources / classpath entries / exit code / error lines`；**`error lines: 0` 且 `classes: 0` 一律视为"没跑起来"** |
| **错 stub → 假多** | 正常跑完，但报出一大片"不存在"的错。今天实例：`libs-scan` 的 `Event` 被写成 `interface`，于是所有 `class XxxEvent extends Event` 报 `no interface expected here`，并派生出成片 `@Override` 失败 | ① 报错集中在某个**第三方/基础类型**的用法上；② 同一个错误在 1.20.1 侧完全不存在；③ `javap -cp <stub.jar> <那个类>` 看 stub 与真实是否同形 | stub 只用于**补 `import` 解析**，凡是"某个基类/接口形状不对"导致的错，**先去 `%TEMP%\rr-apiref\nf212\` 或真实 jar 里核形状**，不要按报错去改继承关系 |
| **源码转义 → 假少** | 解析中止，后面文件的错根本没被报出来；总数比预期少得离谱 | ① `parse phase reached: yes/no`；② 只有前几个文件有错、后面全 "clean" | 见 A.3 |

**这轮的真实教训**：我据 `javap` 读**stub** 得出"`Event` 是接口"，于是把 6 个 api 事件类的 `extends Event` 改成 `implements Event` —— 改完才被告知 stub 有缺陷、全部回滚。**先验证"你看的那个类来自哪个 jar"**，再改代码。

### A.2 模板表的读法（第一人称，我犯的）

扫描器的模板汇总长这样：

```
  80  method does not override or implement a method from a supertype  @ api/infection/event/BlockSpreadEvent.java:63
```

`80` 是**全仓该模板的总数**，`@ 文件:行` 只是**示例位置**（取第一次出现处）。
**我把它读成了"这个文件有 80 条"**，于是向上汇报"单文件 92 条、占全仓 14%"，lead 据此错派了一轮活。

真实情况（`Select-String -Path build\rr-javac\javac.log -Pattern 'BlockSpreadEvent\.java:\d+: error:'` 逐块数）：
该文件只有 **3 条**（`L24` 1 条 + `L63`/`L80` 各 1 条）。

> **纪律**：模板表的 `count` 永远只用来排序**模板**，不能用它判断**文件**的严重程度；
> 要判断文件，必须回日志按文件名 grep 并逐块计数。

> **补充（今天新增）**：summary 里的 **`Real errors by package`（按包聚合）是常驻节，派活先看它**。
> 它第一次出现就暴露了"49% 集中在 overworld"这个事实——**比 Top 15 模板更能决定派活方向**：
> 模板告诉你"这类错怎么改"，包聚合告诉你"该把人力放哪"。
> 两者配合：先按包排人力，再按模板定改法。

**我自己的第二次踩坑（同一节）**：清理 `javax.annotation` 后我跑等价 javac 得到 `datagen 0 / api 0`，正要汇报"两包清零"，
才发现 `class files = 0` —— **那就是 A.1 的"假 0"**：javac 中途退出、没有输出任何 class，错误列表为空。
所以每份扫描结果都必须同时看 **`error lines` 与 `classes produced`**；只有错误数、没有产物数，等于没有证据。


### A.3 `parse phase reached: yes/no` 是什么

扫描器在 javac 跑完后自证一句：

- `yes` = javac **走完了整个编译流程**（解析 → 符号 → 属性 → 生成），此时 `error lines` 才可用于比较；
- `no` = 解析期就中止（语法错、编码错、源码被正在写），**后面的数字全部无效**（会偏少）。

判断基线是否可信，先看这一行；`no` 时不要做 before/after 比较，先把解析期错误清零。

### A.4 `-XDshould-stop.ifError=GENERATE` 会污染后续所有测量

写进 `javac` argfile（`@argfile`）后，javac 遇到第一个错误就停止后续阶段，**没有任何提示**：
表现是"错误数突然变少、且集中在文件列表靠前的部分"。builder 踩过一次，找了两轮才发现是 argfile 里多了一行。

> 检查命令：`Select-String -Path build\rr-javac\*.txt,build\rr-javac\*.log -Pattern 'should-stop'`，命中即说明测量被截断。

---

## B. 今天验证过的"正确形态"（可直接照抄）

### B.1 伤害链：`LivingHurtEvent` 的 1.21.1 形态（importer 与 platformer 各自独立验证）

```java
// 1.20.1
onLivingHurt(LivingHurtEvent e) { e.setAmount(...); }         // 可取消、可改量

// 1.21.1：拆成两个事件，共用同一个 DamageContainer
onIncoming(LivingIncomingDamageEvent e)   // extends LivingEvent implements ICancellableEvent
    e.getContainer().setNewDamage(x);     // 取消用 e.setCanceled(true)
onDamagePre(LivingDamageEvent.Pre e)      // Pre 不可取消
    float cur = e.getNewDamage();         // 只能改量
```

核验点（`nf212`）：
- `LivingIncomingDamageEvent(LivingEntity entity, DamageContainer container)`，`public class ... extends LivingEvent implements ICancellableEvent`
- `LivingDamageEvent.Pre(LivingEntity entity, DamageContainer container)`，`private final DamageContainer container`
- `DamageContainer#getNewDamage()/setNewDamage(float)/getOriginalDamage()/setPostAttackInvulnerabilityTicks(int)`

**等价替代**：`LivingDamageEvent.Pre` 不可取消 → 用 `if (e.getNewDamage() <= 0) return;`（或置 0）表达"取消"，与 1.20.1 里 `setCanceled(true)` 后的效果等价（不触发 hurt 结算）。
**两事件必须操作同一个 `container`**，否则改量会被后一个事件覆盖（这是最容易写错的点）。

### B.2 `ItemAttributeModifiers.builder()`

```java
public static final ItemAttributeModifiers WAND_MODIFIERS = ItemAttributeModifiers.builder()
        .add(RegisterAttributes.MAX_MANA,                          // Holder<Attribute>
             new AttributeModifier(MANA_ID, 20.0D, AttributeModifier.Operation.ADD_VALUE),
             EquipmentSlotGroup.MAINHAND)
        .build();
```

**禁止**"先填 original（`getDefaultAttributeModifiers()` 的结果）再循环 add 自己的"：
`ItemAttributeModifiers` 是不可变 record，`builder()` 每次都从空列表起算，把 original 预填进去再 add 会导致**同一条修饰符翻倍叠加**（registry 自伤过一次：数值正好 ×2）。
正确做法：`builder()` 只 add 本项目要加的项，或先 `ItemAttributeModifiers.EMPTY` 再 `withModifierAdded(...)`。

### B.3 `IMenuTypeExtension.create(reader)` + `IPlayerExtension#openMenu(provider, pos)`

1.21.1 里 `NetworkHooks.openScreen(...)` 已整体移除，官方 1:1 替身是：

```java
// 注册侧（nf212: IMenuTypeExtension）
static <T extends AbstractContainerMenu> MenuType<T> create(IContainerFactory<T> factory)
// IContainerFactory#create(int windowId, Inventory playerInv, RegistryFriendlyByteBuf extraData)

// 打开侧（nf212: IPlayerExtension）
default OptionalInt openMenu(MenuProvider menuProvider, BlockPos pos)          // ← 直接用它
default OptionalInt openMenu(MenuProvider menuProvider, Consumer<RegistryFriendlyByteBuf> extraDataWriter)
```

**别自己写 `buf -> buf.writeBlockPos(pos)` 闭包**：`openMenu(provider, pos)` 已经是官方封装，且保证 `RegistryFriendlyByteBuf` 类型正确。

### B.4 附魔是 data-pack 注册表，盔甲材质是普通注册表 —— 一眼怎么判断

判断方法：**去 `%TEMP%\rr-apiref\nf212\net\minecraft\core\RegistryDataLoader.java` 里 grep 那个 `Registries.XXX`**

```java
public static final List<RegistryDataLoader.RegistryData<?>> WORLDGEN_REGISTRIES = List.of(
    new RegistryDataLoader.RegistryData<>(Registries.ENCHANTMENT, Enchantment.DIRECT_CODEC),
    new RegistryDataLoader.RegistryData<>(Registries.ENCHANTMENT_PROVIDER, EnchantmentProvider.DIRECT_CODEC),
    ...);
```

- 命中 → **data-pack 注册表**：只能由 `data/<ns>/<registry>/<name>.json` 填充，`DeferredRegister` 注册的条目**不会生效**（`WandEnchantments` 就是这么失效的：编译通过、运行期永远拿不到）。
- 未命中（如 `Registries.ARMOR_MATERIAL`：`RegistryDataLoader` 里搜不到，而 `ArmorMaterials.java` 里是 `register("iron", ...)` 的静态初始化）→ **普通注册表**，代码注册合法。

> 反查命令：`Select-String -Path "%TEMP%\rr-apiref\nf212\net\minecraft\core\RegistryDataLoader.java" -Pattern 'ARMOR_MATERIAL'` → 无输出即普通注册表。

### B.5 附件序列化：要 `IAttachmentSerializer`，不要"快照 Codec"

```java
public interface IAttachmentSerializer<T extends Tag, A> {
    A read(IAttachmentHolder holder, T tag, HolderLookup.Provider provider);   // ← 能拿到 holder
    T write(A attachment, HolderLookup.Provider provider);
}
```

`ManaState` / `SpellInventory` 是**绑定 owner 的活对象**（内部持有 player / 回调），用 `Codec<T>` 只能反序列化出一个"没人认领的快照"。
正确形态：`AttachmentType.builder(...).serialize(new IAttachmentSerializer<CompoundTag, X>() { read(holder, tag, provider) { /* 用 holder 把对象重新绑定到 owner */ } })`。

### B.6 `Holder` 比较三分 + `Holder.direct` 盲区

| 形态 | 语义 | 判定 |
| --- | --- | --- |
| `holder == DeferredHolder.Y` | 引用比较：只有同一个 `DeferredHolder` 实例才相等 | 用于"是不是我注册的那个常量" |
| `holder.equals(otherHolder)` | NeoForge 的 `Holder` 按 **key + kind** 比较（`Kind.REFERENCE` 时 key 相同即等） | 用于"是不是同一个注册表条目" |
| `holder.value() == someInstance` | 值比较：`Holder.direct(x)` 与注册表 holder 可能指向同一个对象，也可能不是 | 只在确认是 direct holder 时用 |

盲区：`Holder.direct(...)` 造出来的 holder 与注册表里的 holder **key 不同、kind 不同**，`.equals()` 返回 false，但 `.value()` 可能相等。
今天实际命中的写法：`ModArmorItem:70` 的 `.equals(material)` —— 两侧都来自注册表时**是正确的**；换成 `Holder.direct` 就会恒假。

### B.7 `isCancelable()` 覆写在 NeoForge 不存在

1.20.1 表达可取消性有**两种**写法：
1. `@Cancelable` 注解；
2. **覆写 `Event#isCancelable()` 返回 true**（Forge 的 `Event#setCanceled` 就是查它）。

NeoForge 21.1 里 `Event` 没有这个虚方法，取消能力由 `ICancellableEvent`（`setCanceled(boolean)` / `isCanceled()`）提供。
⇒ 所有 `public boolean isCancelable()` 覆写都是 `@Override` 编译错，必须删；删的同时**把 1.20.1 的意图记成注释**，今天定的三形态：

```java
// 1.20.1: isCancelable()=true（本意可取消）；21.1 未实现 ICancellableEvent —— 见 pending-todos §4 待决策
// 1.20.1: isCancelable()=true（本意可取消）；21.1 由 implements ICancellableEvent 承接
// 1.20.1: isCancelable()=false（本意不可取消）；21.1 无取消 API，语义一致
```

移植期**不补** `implements ICancellableEvent`（改契约属行为变更，另开一轮）。

---

## C. 脚本改 java 的坑（今天出了 4 次事故）

| # | 事故 | 症状 | 正确做法 |
| --- | --- | --- | --- |
| 1 | **单引号里的反引号是字面量** | `$t.Replace('...`r`n...', ...)` 把反引号原样写进源码，编译报 `illegal character` | 在**双引号**串里用 `` "`r`n" ``，或直接用 `[Environment]::NewLine`；写完 grep 字面量 `` `r `` |
| 2 | **捕获组没写进替换串** | `-replace 'EventBusSubscriber\.', ''` 之类把 `EventBusSubscriber.` 当整体吃掉，留下 `Bus.MOD` | 替换串里用 `'$1'`/`"`$1"`；**替换后立刻 grep 特征串**（如 `Select-String -SimpleMatch 'Bus.MOD'`） |
| 3 | **引入新类型没补 import** | `cannot find symbol: class ResourceLocation`（全限定写法被批量正则改成短名后） | 改完立刻编该文件；或写"改前/改后 import 差异"自检 |
| 4 | **插 import 重复 N 次** | 同一 `import` 出现 10+ 次（锚点不唯一，每次插入都命中） | **两段式**：先删所有该 import 行，再在 `package` 行后插一次；插完数一遍 `^import ...$` 的条数 |
| 5 | **换行风格 CRLF vs LF** | 按 `\r\n` 切行时，LF 文件被当成 **1 行**，锚点 `^` 失效 → 静默漏改（今天 `ManaRestoreEvent` 漏删 1 处） | 按 `\n` 切 + 每行 `TrimEnd([char]13)`，回写时用**原文件的换行风格**；先探测：`$t.Contains("\`r\`n")` |
| 6 | **插入的代码片段引用了它不拥有的上下文** | 把 `this.registries` / `this.looting()` 插进 `private static LootPool.Builder` 方法 → `non-static variable this cannot be referenced from a static context`；**而且改 `static`→实例 后还留下 5 个 `private static LootTable.Builder` 调用点 → 又冒出 12 条**（`LootTableData.java:205`） | ① 插入前看清目标方法的 `static` 属性；② 改成员的 `static` 属性时**两边都扫**：声明侧 + **调用侧**（`grep 成员名 → 逐个看所在方法是否 static`）；③ 跑下面的静态上下文审计 |
| 7 | **同名不同路径：grep 到了"这个文件"，但抓错了文件** | `Get-ChildItem -Filter 'Items.java' \| Select-Object -First 1` 命中 `net/minecraft/references/Items.java`（569 B，里面是 `ResourceKey<Item>` 常量），于是断言"1.21.1 没有 `SCUTE`"——**真身在 `net/minecraft/world/item/Items.java`（168,717 B，1333 条 `public static final Item`），`TURTLE_SCUTE`/`ARMADILLO_SCUTE` 都在那儿** | ① grep nf212 **一律用完整相对路径**（`Join-Path $ref 'net\minecraft\world\item\Items.java'`）；② 禁止"按文件名取第一个"（`-Filter X.java \| Select -First 1`）；③ 命中 0 条时**先看规模 + 抽 3 行真实内容**再下结论 |

> **C.6 的完整案例（2026-12-08，我自己踩的，12 条错）**：
> 为拿到 `registries` 我把 6 个 `private static LootPool.Builder` 改成实例方法，自检只查了
> `private static LootPool.Builder` 残留 = 0（**声明侧**），没查调用侧；
> 于是 `hallDrops/ulceratedDrops/hostDrops/degenerateDrops/refactoredDrops` 这 5 个
> `private static LootTable.Builder` 仍在静态方法里调 `materialDrop(...)` → 12 条
> `non-static method materialDrop(ItemLike,int,int) cannot be referenced from a static context`。
> **规律：改声明是"一改多"，调用点是"多对一"，只有两边都扫才算改完。**

> **C.7 的现场（importer 交接，2026-12-08）**：这不是"文件是空的"，而是**同名但内容完全不同的另一个类**：
> `net/minecraft/references/Items.java` 里全是 `public static final ResourceKey<Item> PUMPKIN_SEEDS = createKey("pumpkin_seeds");`
> —— 它**存在、合法、可 grep**，所以"0 命中"看起来理直气壮。
> 规模差 **296 倍**（569 B vs 168,717 B）是唯一显眼的线索。
>
> **已知同名坑清单**（`nf212` 实测）：`references/Items.java` 与 `world/item/Items.java`；
> `references/Blocks.java`（926 B）与 `world/level/blocks/Blocks.java`。
> 除 `package-info.java`（452 处）外，**还有 31 组同名文件**，其中高危的有：
> `Condition.java`×2、`Main.java`×3、`Blocks.java`×2、`Items.java`×2、`AdvancementProvider.java`×2、
> `BlockStateProvider.java`×2、`ModelProvider.java`×2、`SoundEvent.java`×2、`Keyframe.java`×2、`Unit.java`×2。
>
> **判据（可直接抄）**：**凡断言"某符号不存在/被删除"，先证明你读的是真身文件。**
> 1. grep nf212 用完整相对路径，或 `Where-Object { $_.FullName -match 'world/item/Items\.java$' }`；
> 2. 读之前先看规模（`(Get-Item $p).Length`）；
> 3. 抽 3 行目标类型的声明（如 `public static final Item`）确认内容形态匹配；
> 4. 只有"规模合理 + 内容形态匹配 + 0 命中"三条同时成立，才可以下"不存在"的结论。

### 静态上下文审计（C.6 的可执行检查，覆盖三种形态）

```powershell
# 形态①：static 方法体内调用实例成员 —— 花括号平衡逐方法扫描 + 成员名 grep
# 形态②：static 方法体内出现 this.
# 形态③：静态字段初始化表达式调用实例成员（不在任何方法体内，花括号扫描抓不到！）
#        private static final X Y = materialDrop(...);   ← 这种必须按行正则扫
$members = @('materialDrop','rareDrop','heatMaterialDrop','coldMaterialDrop','acidMaterialDrop',
             'hallDrops','ulceratedDrops','hostDrops','degenerateDrops','refactoredDrops')
foreach ($f in (Get-ChildItem -Recurse -File -Filter *.java $root)) {
    $lines = ([System.IO.File]::ReadAllText($f.FullName, (New-Object System.Text.UTF8Encoding($false,$true)))) -split "`n"
    for ($i = 0; $i -lt $lines.Count; $i++) {
        # 形态③
        if ($lines[$i] -match '^\s*(?:private|public|protected)?\s*static\s+(?:final\s+)?[\w<>\[\]., ?]+\s+\w+\s*=') {
            foreach ($m in $members) { if ($lines[$i] -match ('\b' + $m + '\(')) { "STATIC-FIELD: $($f.Name):$($i+1) $m" } }
        }
        # 形态①/②
        if ($lines[$i] -match '^\s*(?:private|public|protected)?\s*static\s+[^;=]*\(') {
            $depth = 0; $started = $false
            for ($k = $i; $k -lt [Math]::Min($lines.Count, $i + 40); $k++) {
                if ($lines[$k] -match '\{') { $started = $true }
                $depth += ([regex]::Matches($lines[$k],'\{')).Count - ([regex]::Matches($lines[$k],'\}')).Count
                if ($k -gt $i -and $lines[$k] -match '\bthis\.') { "THIS-IN-STATIC: $($f.Name):$($k+1)" }
                if ($k -gt $i) { foreach ($m in $members) { if ($lines[$k] -match ('\b' + $m + '\(')) { "INSTANCE-CALL-IN-STATIC: $($f.Name):$($k+1) $m" } } }
                if ($started -and $depth -le 0) { break }
            }
        }
    }
}
# 期望输出为空
```

> 实测（2026-12-08）：`LootTableData.java` **没有任何静态字段**（只有 2 个静态内部类 + 3 个返回 `Stream` 的静态方法），
> 全 `datagen/**` 扫描形态③ 命中 **0**。审计仍然值得留着——**形态③ 是花括号扫描的盲区**。

### 字节差自证（**强制项**，比"同量级"硬）

> **强制**：每一次写盘前先算"预期字节差"，写完后比对实际值。**不核对字节差 = 没有验证。**
> 理由：脚本的**静默 no-op**（锚点没命中、替换串写错、编码把字符吃掉）不会报错，只会让文件"看起来改过了"。

改动前后记一次 `bytes`，**把差值算成"预期差值"再比对**：

| 改动 | 预期字节差 | 实测 |
| --- | --- | --- |
| 删 5 处 `static `（每处 7 字节：`static `） | −35 | `20218 → 20183` = **−35** ✅ |
| 补 `import net.minecraft.core.Holder;` + 2 个 CRLF + 空行 | +37 | `20179 → 20216` = **+37** ✅ |
| `getEntries()`(10) → `entrySet()`(8) ×2 | −4 | `20183 → 20179` = **−4** ✅ |
| `getValues()`(9) → `stream()`(6) | −3 | `7110 → 7107` = **−3** ✅ |
| 删 `.orElseThrow()`(13) ×2 | −26 ~ −28 | `13174 → 13146` = **−28** ✅ |
| `hasEnchantment` 链 → `withSubPredicate` + 两个全限定类名 | ≈ +180 | `4065 → 4232` = **+167**（差 16） |

**最后一行是"中等差异"的处置范例**：+167 与推算 ≈183 差 16 字节，说不清但不大 ——
按 lead 的判据：**这种中等差异不许放过，直接贴改后那几行做逐字符核对**（本项目当时贴出的 `:43-44` 逐字符确认了括号 6 个、两个 FQCN 拼写正确、`List.of(` 只有一处）。
判别口径：
- 差值 = 预期 → 通过；
- 差值 = 0 但应有变化 → **锚点没命中**（静默 no-op），必须重做；
- 差值中等偏差 → **贴改后原文逐字符核**，不要用"量级一致"糊过去。


> **C.2 的第二个实例（2026-12-08，我自己踩的）**：批量把 `new ResourceLocation(` → `ResourceLocation.parse(`
> 时，把**双参构造**也一起换了 —— `new ResourceLocation(ns, path)` 应映射到 `ResourceLocation.fromNamespaceAndPath(ns, path)`，
> 结果留下 `ResourceLocation.parse(rl.getNamespace(), rl.getPath() + suffix)`，报
> `method parse in class ResourceLocation cannot be applied to given types`
> （`datagen/gen/corruption/CorruptionBlockStateData.java:232`）。
> **第一个实例**是同一次替换漏掉了全限定写法 `new net.minecraft.resources.ResourceLocation(...)`。
> ⇒ 规则：**替换前先 grep 出该构造器的所有形态**（短名 / 全限定 / 单参 / 双参），每种形态各写一条替换，别用一条正则通吃。

### 每批替换后的验收动作（三连自检，缺一不可）

```powershell
# ① 字面反引号 / 特征串形态
Select-String -Path <files> -SimpleMatch '`r'                    # 应为 0
# ② 严格 UTF-8（不用 Select-String 判编码！它按 ANSI 读，会假阴性）
$u=New-Object System.Text.UTF8Encoding($false,$true); foreach($f in $files){ [void]$u.GetString([System.IO.File]::ReadAllBytes($f)) }  # 不抛异常即合法
# ③ 花括号配平 + import 唯一
$t=$u.GetString([System.IO.File]::ReadAllBytes($f)); ([regex]::Matches($t,'\{')).Count - ([regex]::Matches($t,'\}')).Count   # 应为 0
([regex]::Matches($t,'(?m)^import .*Nullable;[ \t]*\r?$')).Count                                                              # 应为 1 或 0
```

---

## D. 已知设计债（非迁移引入）

### D.1 `pending-todos.md §4` 的 4 处死分支（判据恒 false）

| # | 位置 | 代码 | 说明 |
| --- | --- | --- | --- |
| 1 | `platform/forge/infection/capability/KillCountCapability.java:89` | `if (NeoForge.EVENT_BUS.post(event)) return;` | 事件不可取消 → 分支恒不执行 |
| 2 | `platform/forge/infection/capability/KillCountCapability.java:121` | 同上 | 同上（带实体引用的重载） |
| 3 | `platform/forge/infection/difficulty/GlobalDifficultyData.java:63` | `if (NeoForge.EVENT_BUS.post(preEvent)) { … }` | 1.20.1 里 `DifficultyChangeEvent.Pre` 曾用 `isCancelable()=true` 声明可取消；21.1 未实现 `ICancellableEvent` → 目前恒 false |
| 4 | `utils/SpellDamageUtil.java:132` | `if (post(magic) \|\| magic.isCanceled()) { … }` | 同上：`MagicDamageEvent` 1.20.1 是 `isCancelable()=true` |

**注意 3/4 的性质**：这两处**不是"从来没打算生效"**——1.20.1 明确写了 `isCancelable()=true`（见 D.2 清单）。它们现在是死分支，纯粹因为移植期不补 `ICancellableEvent`。激活 = 加 `implements`，属行为变更，另开一轮。

### D.2 "1.20.1 本意可取消、21.1 未实现"清单（今天删覆写时逐一登记）

| 类 | 1.20.1 依据 | 21.1 现状 |
| --- | --- | --- |
| `api/infection/event/BlockSpreadEvent.Pre` | `isCancelable() { return true; }`（1.20.1 该文件 L63） | 未实现 `ICancellableEvent`，仅注释记录 |
| `api/infection/event/DifficultyChangeEvent.Pre` | 同上（1.20.1 L73） | 同上 |
| `api/magic/MagicDamageEvent`（本体） | 同上（1.20.1 L66） | 同上 |
| `api/magic/MagicCastEvent`（本体） | 同上（1.20.1 L107） | **已实现** `ICancellableEvent`（eventer 早期迁移时补的） |
| `api/magic/ManaRestoreEvent`（本体） | 同上（1.20.1 L108） | **已实现** `ICancellableEvent` |
| `BlockSpreadEvent.Post` / `DifficultyChangeEvent.Post` | `isCancelable() { return false; }` | 不可取消（语义一致，无需处理） |

> 六个类的完整判定证据：1.20.1 侧**无任何 `@Cancelable` 注解**，也没有 `setCanceled/isCanceled` 调用方 —— 可取消性**只**由 `isCancelable()` 覆写表达。这也是为什么"只 grep `@Cancelable`"会得出"1.20.1 也不可取消"的错误结论（我犯过一次）。

### D.3 复现今天的核查（可直接跑）

```powershell
# 1) 谁还残留 isCancelable 覆写（api/** 应为 0）
Select-String -Path (Get-ChildItem -Recurse -File -Filter *.java src\main\java\org\bytechen\rottenruins\api).FullName -Pattern 'boolean\s+isCancelable'
# 2) 1.20.1 侧的可取消意图（含 @Cancelable 与 isCancelable 两种写法）
Select-String -Path (Get-ChildItem -Recurse -File -Filter *.java RottenRuins1.20.1forge\src\main\java).FullName -Pattern '@Cancelable|isCancelable'
# 3) 附加件的序列化路线是不是 IAttachmentSerializer
Select-String -Path src\main\java\org\bytechen\rottenruins\platform\forge\infection\attachment\*.java -Pattern 'IAttachmentSerializer|serialize\('
```

---

## E. 一句话总结

**"编译通过"只证明符号能解析，不证明语义没变。**
今天真正花时间的都不是"改不动"，而是"改动了但看不出来"：
判据恒 false（D.1）、可取消性丢失（D.2）、编号/字段顺序漂移（见 `02-networking.md`）、
以及**测量本身失真**（A 章）——最后这一类最贵，因为它会让人朝错误方向改一整轮。
