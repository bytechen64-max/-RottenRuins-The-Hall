package org.bytechen.rottenruins.content.item;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import org.bytechen.rottenruins.HallMod;
import org.bytechen.rottenruins.api.mask.MaskLayerProvider;
import org.bytechen.rottenruins.api.mask.MaskLayerSpec;

import java.util.List;

/**
 * 编译赤粉尘 —— 普通可堆叠材料，额外挂一层 mask 泛光，让贴图中间那圈「编译纹」自己发亮。
 *
 * <h3>为什么走物品接口，而不是模型 JSON 的 {@code "loader": "rotten_ruins:mask_layers"}</h3>
 * <p>两种接法效果完全一样（见 {@code docs/mask-layers.md} 第 2 节），这里选接口版是因为
 * 这件物品的模型<b>不是</b> datagen 生成的：它的贴图在 {@code textures/item/corrupted/} 子目录，
 * {@code ItemGenData.basicItem} 只会去引用 {@code item/compiled_redstone_dust}（不存在），
 * 而 {@code compiled_redstone_dust} 又不在 {@code MANUAL_WHITELIST} 里 —— 一旦跑
 * {@code runData}，{@code src/generated} 下会多出一份「只有 layer0」的模型，与手写的那份
 * 内容不同，谁生效取决于资源顺序。{@link MaskLayerProvider} 是自描述的、与 loader 无关，
 * 所以不管最后哪份模型生效，泛光层都还在。</p>
 *
 * <h3>两张图的分工（{@code glow} 效果）</h3>
 * <table border="1">
 *   <tr><th>作用</th><th>来自哪张图</th></tr>
 *   <tr><td>光源（发光是什么颜色、多亮）</td>
 *       <td>本体贴图 {@code compiled_redstone_dust.png}</td></tr>
 *   <tr><td>范围（哪里发光，<b>白 = 发光</b>）</td>
 *       <td>遮罩 {@code compiled_redstone_dust_mask_glow.png}</td></tr>
 * </table>
 * <p>两张都是 16×16、同对齐（第 4 节第 ② 条硬约束）：遮罩里 18 个白像素<b>全部</b>落在本体
 * 89 个不透明像素上，正好盖住那九颗 {@code #FF003D} 的亮红与它们的过渡色 —— 所以发出来的
 * 是红石自己的红，不是另指定的一种发光色。</p>
 *
 * <h3>自发光</h3>
 * <p>{@code mask_glow.vsh} 里 {@code vertexColor = Color}，<b>不乘光照贴图</b>：这一层在夜里、
 * 洞穴里和物品栏里一样亮，本体其它像素照常受光照影响，两者的亮度差就是「会亮」的观感。</p>
 */
public final class CompiledRedstoneDustItem extends Item implements MaskLayerProvider {

    /**
     * 泛光遮罩（方块图集里的 sprite 名）。
     *
     * <p>{@code textures/item/} 整棵子树都会被 {@code minecraft:blocks} 图集的 directory 源
     * 递归收进去，所以放在 {@code corrupted/} 子目录里同样能按
     * {@code rotten_ruins:item/corrupted/compiled_redstone_dust_mask_glow} 取到
     * （第 4 节第 ③ 条：遮罩必须在方块图集里）。</p>
     */
    private static final ResourceLocation GLOW_MASK = ResourceLocation.fromNamespaceAndPath(
            HallMod.MODID, "item/corrupted/compiled_redstone_dust_mask_glow");

    /**
     * 编译赤粉尘的泛光参数。
     *
     * <ul>
     *   <li>{@code color} 白 —— 完全交给本体贴图自己的颜色（亮红），想偏色只改这一个 int。</li>
     *   <li>{@code intensity 1.2} —— 比法力板（1.0）略高一点：这件物品的不透明像素只有 89 个，
     *       亮区更集中，同样的强度在物品栏里会显得偏暗。</li>
     *   <li>{@code speed 0} —— <b>常亮</b>（{@code pulse} 恒为 1.0），不呼吸。红石粉的语义是
     *       「通电/被编译」，闪反而像故障；要呼吸感就填正数，周期约 {@code 126 / speed} tick。</li>
     *   <li>{@code width 2.0} —— 光晕外扩半径。对这件物品基本是空转的：{@code mask_glow.fsh}
     *       的 {@code spill} 要乘本体 {@code coverage}，而遮罩外一圈是透明像素，
     *       {@code coverage} 为 0（与法力板同样的已知限制，见第 10 节）。所以观感是
     *       「纹路本身发亮」，不会在轮廓外糊一圈。</li>
     *   <li>{@code opacity 1.0} —— 与 {@code intensity} 相乘，一起就是暗处看到的亮度。</li>
     * </ul>
     */
    public static final MaskLayerSpec GLOW = MaskLayerSpec.glow(GLOW_MASK)
            .color(0xFFFFFFFF)
            .intensity(1.2f)
            .width(2.0f)
            // 0 = 常亮。填正数会变成"一会亮一会不亮"的呼吸（见上面 speed 那一条）。
            .speed(0.0f)
            .opacity(1.0f)
            .build();

    /**
     * 层列表存成常量：{@link MaskLayerProvider#maskLayers} 在渲染热路径上每帧每物品都会被
     * 调用，那里不该有分配。
     */
    private static final List<MaskLayerSpec> LAYERS = List.of(GLOW);

    /**
     * @param properties 物品属性。堆叠数由注册处决定（与 {@code registerSimpleItem} 保持一致：64）。
     */
    public CompiledRedstoneDustItem(Properties properties) {
        super(properties);
    }

    @Override
    public List<MaskLayerSpec> maskLayers(ItemStack stack) {
        return LAYERS;
    }
}
