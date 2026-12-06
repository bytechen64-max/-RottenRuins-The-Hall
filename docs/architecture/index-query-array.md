# 索引查询阵列与缄默索引系统

右键「索引查询阵列」打开一个终端界面：左上角是所属组织格物院的「六分」徽记，
先跑一段开机校验动画（进度条 + 校验日志 + 扫描带 + 徽记刻度追光），
进度条满后换成欢迎语，然后进入查询列表；点一条**打开现成的 Markdown 阅读器**，
关掉阅读器回到列表。

条目是**静态内容**：编号、标题键、状态键、正文文档 id 都在
`content/index/IndexCatalog` 里排好。列表文字走语言文件，正文走
`assets/rotten_ruins/markdown/<语言>/<document>.md`——复用 `client/gui/markdown` 那套解析器，
所以不需要网络同步，也不需要在本界面里再写一套折行排版。

## 入口链路

| 层 | 文件 | 职责 |
| --- | --- | --- |
| 物品 | `content/item/IndexQueryArrayItem.java` | `use()` 里由服务端 `openMenu`，客户端不自己弹窗 |
| 菜单 | `content/item/IndexQueryMenu.java` | 无槽位的 `AbstractContainerMenu`，`stillValid` 恒真（不是方块容器） |
| 注册 | `overworld/registry/SourceMenus.java` | `MenuType` `rotten_ruins:index_query`，走 `IForgeMenuType.create` |
| 界面 | `client/gui/IndexQueryScreen.java` | 开机动画、通过态、查询列表；几何绘制 + 一张组织徽记贴图 |
| 客户端注册 | `event/ClientModEventHandler#onClientSetup` | `MenuScreens.register` |
| 耦合清单 | `tools/architecture/reviewed-coupling.txt` | `ClientModEventHandler -> IndexQueryScreen` 一条，仅在屏幕注册处构造 |

物品本身只做一件事：让服务端开菜单。所以打开时机由服务端决定，客户端没有"自己弹窗"的分支；
和服务端数据的对接点也留在菜单里，而不是散在物品或界面。

## 组织徽记

`textures/gui/index_query/emblem_gewuyuan.png`：格物院 · 六分（反白），44×44，界面里 1:1 贴出。
矢量源在同目录的 `tools/gui/emblem_gewuyuan.svg`（外盘 #14161A、纹样 #EDE7DA，
几何只有三个圆、一个六边形和六根刻度线），`tools/gui/gen_emblem.py` 按 4× 超采样重画后
LANCZOS 缩到目标尺寸，改尺寸时两边的 `EMBLEM_SIZE` 要一起改。

徽记的动画分三层，全部由 `IndexQueryScreen` 算，不新建任何渲染管线：

| 动画 | 触发 | 做法 |
| --- | --- | --- |
| 上电淡入 | 开屏 0~380 ms | shader color 的 alpha 从 0 到 1，慢于面板本身 180 ms 的淡入 |
| 六向刻度追光 | 全程循环，2.8 s 一圈 | 按 6 个刻度角度算距离，在刻度中段半径 13.5 px 画一个 2×2 亮斑，越近越亮 |
| 通过爆白 | 通过段前 260 ms | 亮度倍率最高 2.8（纹样先烧到纯白、外盘一起抬亮），同时绕中心放大到 1.07 再落回 |

中心实点另有一层随 `sin` 呼吸的亮斑，让列表页的徽记不至于死板。
徽记的外盘只比面板亮一点点（#14161A vs #0A0A0A），所以它在黑白界面里靠纹样和追光立住，
不靠底色。

## 界面时间轴

整块界面按 `Util.getMillis()` 计算经过时间，不按帧累加 —— 掉帧只影响画面，不会拖长动画。
面板 320×200，标题栏 52 px：徽记（44）+ 组织名 + 系统名，右侧一个 `RRS // IX-01` 小标。

| 段 | 时长 | 内容 |
| --- | --- | --- |
| 校验 | 1900 ms | 顶部「正在进行校验」；进度条按两段可见停顿爬升（`BOOT_TIME` / `BOOT_RATIO`）；下方逐行吐三条校验日志 + 闪烁光标；一条扫描带从上往下扫；徽记刻度追光 |
| 通过 | 1250 ms | 进度条满格拉成纯白、整块闪白一次；徽记爆白并弹一下；文字换成「校验成功，欢迎进入缄默索引系统」；条上一道亮带继续扫 |
| 列表 | 常驻 | 「查询索引」分区 + 列头（编号 / 条目 / 状态）+ 条目行（每行 18 px，最多三行）+ 底栏；徽记保持追光与呼吸 |
| 阅读 | 换屏 | 点条目时 `setScreen(new MarkdownScreen(this, doc))`；阅读器自带标题、列表、引用、插图与滚动，关掉它把本界面顶回来 |

点击依次跳过当前段（校验 → 通过 → 列表）；列表里点行打开阅读器；
阅读器关闭走它自己的 `onClose`（回到 parent，也就是本界面），本界面的 `openedAt` 不重置，回来仍是列表态。

## 条目数据

| 层 | 位置 | 说明 |
| --- | --- | --- |
| 单条 | `content/index/IndexEntry` | record：`code`（列表编号）、`titleKey`、`stateKey`、`document`（正文 md 的 id） |
| 全表 | `content/index/IndexCatalog` | 静态列表；界面读 `IndexCatalog.entries()` |
| 列表文案 | `datagen/gen/lang/LangDataCN|EN` | 键前缀 `gui.rotten_ruins.index_query.entry.<id>.` |
| 正文 | `assets/rotten_ruins/markdown/<语言>/index/<id>.md` | 复用 Markdown 解析器；插图放 `markdown/images/`，md 里写 `rotten_ruins:markdown/images/xxx.png` 绝对路径即可跨语言共用 |
| 插图 | `assets/rotten_ruins/markdown/images/` | 资源路径只能是小写 ASCII，中文文件名加载不出来 |

条目是静态内容，所以不走菜单同步：客户端自己就能读表。将来改成"查到才解锁"时，
把 `IndexCatalog.entries()` 换成菜单同步的可变列表即可，界面侧的调用点不用动。

**加一条新条目**：

1. 在 `IndexCatalog.ENTRIES` 里追加一条 `IndexEntry(code, titleKey, stateKey, ResourceLocation)`；
2. 中英两份 lang 里补齐 `entry.<id>.title / .state`；
3. 写两份正文：`markdown/zh_cn/index/<id>.md` 与 `markdown/en_us/index/<id>.md`
   （英文缺失时会回退到 `en_us`；两边都缺则阅读器显示「找不到文档」）；
4. 跑一次 `runData`（只为 lang）。

## 排版约束

- 列表固定三行，`MAX_ROWS = 3`；条目多于三条时先只显示前三条（还没有滚动）。
- 正文排版完全交给 `MarkdownView`：标题、列表、引用、代码块、插图、滚动都是现成的，
  **不要**在 `IndexQueryScreen` 里再写一套折行。
- 面板最宽 416 px（`MarkdownScreen.MAX_PANEL_WIDTH`），插图按 720 px 宽导出即可，
  再宽只是白占包体。

## 注意

- 界面没有任何槽位，也不渲染玩家背包；将来若要放搜索框、滚动列表，直接在 `IndexQueryScreen` 里加，
  不要为了"看起来像容器"硬塞无用槽位。
- 菜单类型挂在 `SourceMenus`（本模组唯一的菜单注册表）下，名字里的 `Source` 是历史遗留，
  新菜单仍从这里注册，避免再开一个 DeferredRegister。
- 客户端注册保持 `event.enqueueWork` 包裹，和另外两个界面同一条路径；跨版本迁移时这里是唯一改动点。
- 徽记贴图是从 `tools/gui/emblem_gewuyuan.svg` 烘出来的，不要直接在 PNG 上手改；
  改矢量稿后重跑 `tools/gui/gen_emblem.py`，并确认 `IndexQueryScreen.EMBLEM_SIZE` 与导出的像素尺寸一致。
- 视觉与动画节奏未经实机验收：`BOOT_MS`、`ACK_MS`、调色板、进度分段、徽记追光速度
  （`SWEEP_MS` / `SWEEP_RADIUS`）都集中在 `IndexQueryScreen` 顶部。
