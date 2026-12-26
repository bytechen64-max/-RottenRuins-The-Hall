# 创造物品栏亮色候选

![四套方案](creative_inventory_options.png)

初选对照图左边为改版前的资源，右边为候选。上排看材料与武器，下排看魔法物品。快捷栏第八格展示悬停。

| 对照图 | 主标题 | 分区标题 | 分区文字阴影 |
| --- | --- | --- | --- |
| [A 珍珠银](compare-A.png) | #303E4C | #303E4C | 关 |
| [B 石榴红](compare-B.png) | #563328 | #FFEAC0 | 开 |
| [C 林间绿](compare-C.png) | #254B3A | #214635 | 关 |
| [D 星辉紫](compare-D.png) | #39315F | #FFF3DC | 开 |

四套预览使用白色悬停高亮 `0x55FFFFFF`。主标题按预览工具支持的英文字体和固定颜色展示。图标取自当前工作区，按对比需要排列，包含异常金属。实际注册顺序、物品模型和发光层以游戏为准。

在仓库根目录重新生成，输出仅写入候选目录和预览工具的构建目录。

```powershell
python docs/proposals/creative-inventory/options/render.py
cmd /c "tools\gui-preview\gui_preview.cmd -Scene creative_inventory_options -Width 423 -Height 354 -Scale 3 -OutDir docs/proposals/creative-inventory/options"
```

每套目录里的三张 PNG 沿用正式资源的尺寸和 UV。A1 已接入正式资源。重新生成初选对照图时左边将读取当前正式资源。

## 珍珠银细化稿

[材料与武器](pearl.png) · [魔法物品](pearl-magic.png)

[A1 缎银](compare-A1.png)、[A2 银翼](compare-A2.png)、[A3 青金镶边](compare-A3.png) 沿用 A 的标题和悬停配色。每张对照图左边为原 A，右边为细化稿。在上述基础上追加运行以下命令即可更新细化稿及对照图。

```powershell
python -B docs/proposals/creative-inventory/options/pearl.py
cmd /c "tools\gui-preview\gui_preview.cmd -Scene creative_inventory_options -Time 1 -Width 423 -Height 354 -Scale 3 -OutDir docs/proposals/creative-inventory/options"
```
