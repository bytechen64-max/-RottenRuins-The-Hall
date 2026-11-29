package org.bytechen.rottenruins.client.entity.render.impl;

import org.bytechen.rottenruins.HallMod;
import org.bytechen.rottenruins.overworld.registry.entities.population.hall.skills.CollapseEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 渲染所有活跃的坍缩实体。
 * <p>
 * 使用 {@link RenderLevelStageEvent.Stage#AFTER_ENTITIES} 阶段（在光影后处理之前），
 * 并通过 {@link MultiBufferSource.BufferSource} 接入光影渲染管道，
 * 确保与 OptiFine / Iris 等光影模组兼容。
 * <p>
 * <b>区块预算</b>：每个区块（16×16 柱）最多只渲染 {@link #MAX_PER_CHUNK} 个坍缩实体。
 * 坍缩几何是纯 CPU 生成的三角形（正十二面体 12 个五边形 = 60 个三角形），
 * 多个叠在一起时填充率涨得很快；超出预算的实体按"离相机更远"淘汰，
 * 保证玩家眼前的那两个永远在。
 */
@Mod.EventBusSubscriber(modid = HallMod.MODID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.FORGE)
public class CollapseRenderHandler {

    /** 每个区块最多同时渲染几个坍缩实体。 */
    private static final int MAX_PER_CHUNK = 2;

    private static final Map<Long, Integer> CHUNK_BUDGET = new HashMap<>();

    @SubscribeEvent
    public static void onRenderLevel(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_ENTITIES) return;

        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;

        PoseStack ps = event.getPoseStack();
        Vec3 camera = mc.gameRenderer.getMainCamera().getPosition();
        float pt = event.getPartialTick();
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

        CHUNK_BUDGET.clear();
        List<CollapseEntity> accepted = new ArrayList<>(Math.min(all.size(), 8));
        for (CollapseEntity collapse : all) {
            long key = ChunkPos.asLong(collapse.getBlockX() >> 4, collapse.getBlockZ() >> 4);
            int used = CHUNK_BUDGET.getOrDefault(key, 0);
            if (used >= MAX_PER_CHUNK) continue;
            CHUNK_BUDGET.put(key, used + 1);
            accepted.add(collapse);
        }
        return accepted;
    }
}
