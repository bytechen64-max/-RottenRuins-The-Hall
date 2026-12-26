# 掉落表工作台：可视化编辑生物掉落

双击 `tools/start-loot-workbench.cmd`，浏览器打开本机 `http://127.0.0.1:8766`。只依赖 Python 3.10+ 标准库；服务只监听 `127.0.0.1`，每次启动生成一次性 token，写回请求必须同源并带 token。

## 三步操作

1. 左侧选生物。列表由 `LootTableData.ModEntityLoot` 解析得来：独立声明的生物显示掉落池数量与所在行，`hostTypes()` / `degenerateTypes()` / `refactoredTypes()` 批量赋予的显示模板名。
2. 中栏编辑掉落池。每张卡片对应一个 `.withPool(...)`；右侧按名称或 ID 搜物品，点图标即可新建池；点卡片里的物品图标进入“替换”状态，再点右侧物品即可换物品；自定义池还能点“＋ 条目”往同一个池里加条目。
3. 点“保存到 LootTableData.java”。写回成功后，在项目根目录运行 `gradlew.bat runData --offline --console=plain`，再点右上“重新读取”；“生成产物概率”会按 `src/generated/resources/data/rotten_ruins/loot_tables/entities/*.json` 重新计算期望与至少掉一个的概率。

## 池的三种形态

| 形态 | 界面可改 | 生成的代码 |
|---|---|---|
| `materialDrop` | 物品、数量区间 | `.withPool(materialDrop(X.get(), 0, 2))` |
| `rareDrop` | 物品、概率、每级抢夺加成 | `.withPool(rareDrop(X.get(), 0.25F, 0.05F))`；概率留默认时仍写 `rareDrop(X.get())` |
| 显式池（自定义） | 投掷次数（固定／区间）、仅玩家击杀、概率、每级抢夺加成、条目的权重／数量／抢夺倍数 | `LootPool.lootPool().setRolls(...)` + `.when(...)` + 多个 `.add(LootItem.lootTableItem(...)…)` |
| 无参 helper | 只读（可删除） | 复用文件里的 `heatMaterialDrop()` 等 builder，改它会波及所有引用者 |

`materialDrop` / `rareDrop` 卡片上的“转为可编辑的显式池”会把当前语义翻译成显式池：`material` 变成“1 次投掷 + 均匀数量 + 抢夺倍数 0–1”，`rare` 变成“概率 + 每级抢夺加成”。显式池不再自动折叠回 helper，改完长什么样就是什么样。

## 写回边界

工具只改一个生物的 `this.add(...)` 第二个实参，其余文本逐字不动：

- **没改动过的池直接复用原文**，一个字符都不重排——只改一个数字，`git diff` 就只有那一行；
- 改过的池按语义重新生成：条件类名会先看文件头有没有 `import`，没有就写全限定名（与 `death_hunter` 现有写法一致），避免编译不过；
- 认不出的池（未知 builder、`ApplyBonusCount` 之类）以原文保留，界面标 `原文`，可删除、不可改写；
- 语句的基底（`hallDrops()`、`ulceratedDrops()`、`LootTable.lootTable()` 等）不通过界面更换；
- 批量赋予的生物首次保存时，会从对应的 `Stream.of(...)` 里摘出该实体再生成独立语句——`git diff` 里能看到两处变化；
- 保存前比对文件哈希，页面内容过期会拒绝写入；写盘前留 `.bak`，用临时文件原子替换，保留原文件的 CRLF 与 BOM。

## 不会做的事

不调用 Gradle、git 或任何构建；不启动客户端或 GameTest；不修改注册表、语言文件与生成产物。掉落 JSON 永远由 `runData` 产出，工具只读它来算概率。

## 自检

```
python tools/loot-workbench/server.py --check
```

解析当前 `LootTableData.java`，把每条语句的池列表按界面格式读入再写回，逐字比对原文；顺便打印池类型分布、物品／实体常量数与图标命中率。--check 不写任何文件。

## 文件位置

- 写回目标：`src/main/java/org/bytechen/rottenruins/datagen/gen/LootTableData.java`，可用 `--loot-file` 指向副本做试验。
- 工具代码：`tools/loot-workbench/`（`server.py` 解析与写回，`index.html` / `app.js` / `style.css` 前端，无构建步骤）。
