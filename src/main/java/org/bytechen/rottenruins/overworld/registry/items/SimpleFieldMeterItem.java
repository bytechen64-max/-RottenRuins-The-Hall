package org.bytechen.rottenruins.overworld.registry.items;

import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.Level;
import org.bytechen.rottenruins.overworld.worldgen.HighPotentialChunks;

/** 简易场强计。服务端读数写入物品 NBT，由原版背包同步发送给客户端。 */
public final class SimpleFieldMeterItem extends Item {
    public static final String READING_TAG = "FieldPotential";
    public static final int LOW = 0;
    public static final int MEDIUM = 1;
    public static final int HIGH = 2;
    public static final int DETECTION_RADIUS = 5;

    public SimpleFieldMeterItem() {
        super(new Properties().stacksTo(1));
    }

    @Override
    public void inventoryTick(ItemStack stack, Level level, Entity entity, int slotId, boolean isSelected) {
        if (!(level instanceof ServerLevel serverLevel)) return;
        // 背包与副手也工作；每半秒刷新，只有档位改变时才改 NBT，避免持续同步。
        if (hasReading(stack) && entity.tickCount % 10 != 0) return;
        int reading = measure(serverLevel, entity.chunkPosition().x, entity.chunkPosition().z);
        if (!hasReading(stack) || getReading(stack) != reading) {
            CustomData.update(DataComponents.CUSTOM_DATA, stack, tag -> tag.putByte(READING_TAG, (byte) reading));
        }
    }

    /** 水平区块距离；当前区块优先为高档，半径 5（含边界）内存在高势区则为中档。 */
    public static int measure(ServerLevel level, int chunkX, int chunkZ) {
        if (HighPotentialChunks.isHighPotentialChunk(level, chunkX, chunkZ)) return HIGH;
        for (int dx = -DETECTION_RADIUS; dx <= DETECTION_RADIUS; dx++) {
            for (int dz = -DETECTION_RADIUS; dz <= DETECTION_RADIUS; dz++) {
                if ((dx == 0 && dz == 0) || dx * dx + dz * dz > DETECTION_RADIUS * DETECTION_RADIUS) continue;
                if (HighPotentialChunks.isHighPotentialChunk(level, chunkX + dx, chunkZ + dz)) return MEDIUM;
            }
        }
        return LOW;
    }

    /**
     * 物品自带 CUSTOM_DATA 的标签副本（1.21.1：ItemStack#getTag 已删）。
     * 不存在组件时返回新的空标签，仅用于读取；写入统一走 CustomData#update，
     * 避免"每次读都造一个新 tag 导致组件反复变化"。
     */
    private static CompoundTag customTag(ItemStack stack) {
        return stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
    }

    /** 是否已写过读数（等价于旧 hasTag() && getTag().contains(READING_TAG)）。 */
    private static boolean hasReading(ItemStack stack) {
        return stack.has(DataComponents.CUSTOM_DATA) && customTag(stack).contains(READING_TAG);
    }
    public static int getReading(ItemStack stack) {
        return hasReading(stack) ? Math.max(LOW, Math.min(HIGH, customTag(stack).getByte(READING_TAG))) : LOW;
    }

    @Override
    public boolean shouldCauseReequipAnimation(ItemStack oldStack, ItemStack newStack, boolean slotChanged) {
        return slotChanged || oldStack.getItem() != newStack.getItem();
    }
}
