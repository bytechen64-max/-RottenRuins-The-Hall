package org.bytechen.rottenruins.datagen;

import org.bytechen.rottenruins.HallMod;
import org.bytechen.rottenruins.datagen.gen.*;
import org.bytechen.rottenruins.datagen.gen.corruption.CorruptionBlockStateData;
import org.bytechen.rottenruins.datagen.gen.corruption.CorruptionBlockSpreadDataProvider;
import org.bytechen.rottenruins.datagen.gen.lang.LangDataCN;
import org.bytechen.rottenruins.datagen.gen.lang.LangDataEN;
import net.minecraft.data.PackOutput;
import net.neoforged.neoforge.data.event.GatherDataEvent;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;

/**
 * 数据生成入口。
 * <p>NeoForge 21.1 的事件类名是 {@link GatherDataEvent}（位于 {@code net.neoforged.neoforge.data.event}），
 * 不是 {@code DataGatherEvent}；它的 {@code getLookupProvider()} 返回
 * {@code CompletableFuture<HolderLookup.Provider>}，1.21 的 provider 构造器普遍要吃这个参数。
 */
@EventBusSubscriber(modid = HallMod.MODID, bus = EventBusSubscriber.Bus.MOD)
public class DataGenEvent {

    @SubscribeEvent
    public static void gatherData(GatherDataEvent event) {
        var efh = event.getExistingFileHelper();
        PackOutput out = event.getGenerator().getPackOutput();
        var lp = event.getLookupProvider();

        // ── 客户端资源 ──
        event.getGenerator().addProvider(event.includeClient(), new BlockStateData(out, efh));
        event.getGenerator().addProvider(event.includeClient(), new PotentialBlockData(out, efh));
        // 腐化系特殊方块（残骸 / 血肉温床 / 腐染矮草 / 腐染经络）的 blockstate+model
        event.getGenerator().addProvider(event.includeClient(), new CorruptionBlockStateData(out, efh));
        event.getGenerator().addProvider(event.includeClient(), new ItemGenData(out, efh));
        event.getGenerator().addProvider(event.includeClient(), new LangDataCN(out, "zh_cn"));
        event.getGenerator().addProvider(event.includeClient(), new LangDataEN(out, "en_us"));
        event.getGenerator().addProvider(event.includeClient(), new SoundData(out, efh));
        event.getGenerator().addProvider(event.includeClient(), new ParticleData(out, efh));
        event.getGenerator().addProvider(event.includeClient(), new EffectSpriteData(out, lp, efh));
        event.getGenerator().addProvider(event.includeClient(), new EvolutionDataProvider(out));
        event.getGenerator().addProvider(event.includeClient(), new BlockSpreadDataProvider(out));
        event.getGenerator().addProvider(event.includeClient(), new CorruptionBlockSpreadDataProvider(out));

        // ── 服务端数据 ──
        HallWorldGenData registryData = new HallWorldGenData(out, lp);
        event.getGenerator().addProvider(event.includeServer(), registryData);
        event.getGenerator().addProvider(event.includeServer(),
                new DamageTypeTagData(out, registryData.getRegistryProvider(), efh));
        // 成就树（根节点 = 首次进入世界；见 AdvancementProviderData）
        event.getGenerator().addProvider(event.includeServer(), new AdvancementProviderData(out, lp, efh));

        // 方块标签与物品标签是两张独立的表 —— 物品标签必须由 BlockTagsProvider
        // 的 contentsGetter() 喂给 ItemTagsProvider，否则王庭木/石在原版配方里认不出来。
        BlockTagData blockTags = new BlockTagData(out, lp, efh);
        event.getGenerator().addProvider(event.includeServer(), blockTags);
        event.getGenerator().addProvider(event.includeServer(),
                new ItemTagData(out, blockTags.contentsGetter(), lp, efh));

        // 1.21：RecipeProvider / LootTableProvider / GlobalLootModifierProvider 都要 HolderLookup.Provider
        event.getGenerator().addProvider(event.includeServer(), new RecipeProviderData(out, lp));
        // 势能合成台的配方（data/rotten_ruins/recipes/*.json，格式见 exampleRepice 的样例）
        event.getGenerator().addProvider(event.includeServer(), new PotentialCraftingRecipeData(out));
        event.getGenerator().addProvider(event.includeServer(), new LootTableData(out, lp));
        event.getGenerator().addProvider(event.includeServer(), new GlobalLootModifierData(out, lp));
    }

    private DataGenEvent() {}
}
