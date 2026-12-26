# 像素刀光的绘制和替换

正式贴图位于 `src/main/resources/assets/rotten_ruins/textures/effect/`。全部使用透明 RGBA PNG 和最近邻采样，放大示意见 [pixel-guide.png](pixel-guide.png)。

| 文件 | 尺寸 | 用途 |
| --- | --- | --- |
| `true_copper_slash_crescent.png` | 128 × 32 | 纯铜剑和粗制斧的琥珀色刃光 |
| `slash_crescent.png` | 128 × 32 | 可染色的默认银白条带 |
| `slash_spark.png` | 15 × 15 | 碎光粒子的中心高光与十字星芒 |

## 扇面设计稿

[青紫色扇面原图](withered_fan.png)保存在文档目录供参考。凋零之刃在游戏中使用灵魂火、幽匿灵魂和烟雾粒子。

## 绘制锚点条带

条带保持 4:1 的宽高比。左侧为较早的轨迹，右侧为收刀位置。下侧是刀尖，上侧是刀根。亮边靠近下侧，向上绘制反光细丝和碎片。首尾各保留一段透明过渡。弧形由世界空间网格生成，四种挥砍方向共用同一张图。详见 [UV 方向图](texture-directions.md)。

内置武器可通过 `slash_effects/<物品名>.json` 选择 `renderer: "texture"` 和对应的 `texture` 资源 ID。颜色与贴图相乘，保留原色时使用白色。覆盖范围由[物品刀光锚点](../slash-anchor-editor.md)决定。选择 `shader` 时主刀光由 GLSL 绘制，独立碎光仍使用星形贴图。

## 重建与重载

在项目根目录运行 `python tools/generate-slash-texture.py`，需要 Pillow。该命令会重新生成上表三张贴图、扇面设计稿和放大图，手绘修改请先另存。运行 `python tools/annotate-slash-texture.py` 可更新默认条带方向图。

开发客户端可按 F3+T 重载资源。发布版可用相同资源路径的资源包覆盖贴图。
