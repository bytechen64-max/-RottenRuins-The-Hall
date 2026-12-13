package org.bytechen.rottenruins.client.entity.render.impl;

import org.bytechen.rottenruins.HallMod;
import org.bytechen.rottenruins.config.ConfigHelper;
import org.bytechen.rottenruins.overworld.registry.entities.population.hall.skills.CollapseEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.Mod;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.neoforged.fml.common.EventBusSubscriber;

/**
 * 渲染所有活跃的坍缩实体。
 * <p>
 * 使用 {@link RenderLevelStageEvent.Stage#AFTER_ENTITIES} 阶段（在光影后处理之前），
 * 并通过 {@link MultiBufferSource.BufferSource} 接入光影渲染管道，
 * 确保与 OptiFine / Iris 等光影模组兼容。
 * <p>
 * <b>区块预算（可配置）</b>：每个区块（16×16 柱）最多渲染几个坍缩实体由
 * {@code SplendidingConfig.collapseRenderPerChunk} 决定：{@code -1}（默认）= 无限，
 * 正数 = 按"离相机更远"淘汰。坍缩几何是纯 CPU 生成的三角形，
 * 多个叠在一起时填充率涨得很快，卡的时候把它调成 1~2 即可。
 */
@EventBusSubscriber(modid = HallMod.MODID, value = Dist.CLIENT, bus = EventBusSubscriber.Bus.GAME)
public class CollapseRenderHandler {

    private static final Map<Long, Integer> CHUNK_BUDGET = new HashMap<>();

    /** 读配置：{@code -1}（或任何 ≤0 的值）= 不限制；配置未加载时同样按不限制处理。 */
    private static int perChunkLimit() {
        if (ConfigHelper.configHolder == null) return -1;
        var holder = ConfigHelper.configHolder.get();
        return holder == null ? -1 : holder.collapseRenderPerChunk;
    }

    @SubscribeEvent
    public static void onRenderLevel(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_ENTITIES) return;

        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;

        PoseStack ps = event.getPoseStack();
        Vec3 camera = mc.gameRenderer.getMainCamera().getPosition();
        float pt = event.getPartialTick().getGameTimeDeltaPartialTick(false);
        MultiBufferSource.BufferSource bufferSource = mc.renderBuffers().bufferSource();

        List<CollapseEntity> visible = collectVisible(mc, camera);
        if (visible.isEmpty()) return;

        ps.pushPose();
        ps.translate(-camera.x, -camera.y, -camera.z);
        for (CollapseEntity collapse : visible) {
            CollapseRenderer.renderOne(collapse, pt, ps, bufferSource);
        }
        ps.popPose();

        bufferSource.endBatch(CollapseRenderType.DODECAHEDRON_FILL);
        bufferSource.endBatch(CollapseRenderType.COLLAPSE);
    }

    /**
     * 收集本帧要渲染的坍缩实体：先按距离由近到远排序，再按区块配额截断。
     * <p>配额来自 {@code SplendidingConfig.collapseRenderPerChunk}；{@code -1}（默认）= 无限，
     * 直接返回按距离排好序的全部实体。</p>
     */
    private static List<CollapseEntity> collectVisible(Minecraft mc, Vec3 camera) {
        List<CollapseEntity> all = new ArrayList<>();
        for (Entity entity : mc.level.entitiesForRendering()) {
            if (entity instanceof CollapseEntity collapse) {
                all.add(collapse);
            }
        }
        if (all.isEmpty()) return all;

        all.sort(Comparator.comparingDouble(e -> e.distanceToSqr(camera)));

        int limit = perChunkLimit();
        if (limit <= 0) {
            return all;
        }

        CHUNK_BUDGET.clear();
        List<CollapseEntity> accepted = new ArrayList<>(Math.min(all.size(), 8));
        for (CollapseEntity collapse : all) {
            long key = ChunkPos.asLong(collapse.getBlockX() >> 4, collapse.getBlockZ() >> 4);
            int used = CHUNK_BUDGET.getOrDefault(key, 0);
            if (used >= limit) continue;
            CHUNK_BUDGET.put(key, used + 1);
            accepted.add(collapse);
        }
        return accepted;
    }
}
