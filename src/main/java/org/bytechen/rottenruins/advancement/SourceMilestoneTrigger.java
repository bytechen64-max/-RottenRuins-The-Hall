package org.bytechen.rottenruins.advancement;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.advancements.Criterion;
import net.minecraft.advancements.critereon.ContextAwarePredicate;
import net.minecraft.advancements.critereon.EntityPredicate;
import net.minecraft.advancements.critereon.SimpleCriterionTrigger;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.StringRepresentable;
import org.bytechen.rottenruins.HallMod;

import java.util.Locale;
import java.util.Optional;

/**
 * 源荷生产线中需要实际勘测或操作、无法单凭持有物品判定的里程碑。
 *
 * <p><b>1.21.1 迁移要点</b>：与 {@link FirstJoinTrigger} 同一套改造 ——
 * {@code codec()} 返回 {@code Codec<Instance>}、实例实现 {@code SimpleInstance}、
 * 旧的 JSON 反序列化入口（{@code createInstance(JsonObject, ...)} / {@code serializeToJson}）
 * 全部删除。{@code milestone} 字段改由 {@code StringRepresentable.fromEnum} 的 codec 承载，
 * 序列化出来仍是小写名（与 1.20.1 生成的进度 JSON 一致，协议/存档格式不变）。</p>
 */
public final class SourceMilestoneTrigger extends SimpleCriterionTrigger<SourceMilestoneTrigger.Instance> {

    public static final ResourceLocation ID = ResourceLocation.fromNamespaceAndPath(HallMod.MODID, "source_milestone");
    public static final SourceMilestoneTrigger INSTANCE = new SourceMilestoneTrigger();

    public enum Milestone implements StringRepresentable {
        HIGH_POTENTIAL, TUNED_FILTER, VOID_TUNING, POWERED_CIRCUIT;

        public static final Codec<Milestone> CODEC = StringRepresentable.fromEnum(Milestone::values);

        @Override
        public String getSerializedName() {
            return name().toLowerCase(Locale.ROOT);
        }
    }

    private SourceMilestoneTrigger() {
    }

    @Override
    public Codec<Instance> codec() {
        return Instance.CODEC;
    }

    /** 数据生成用：指定里程碑的判据实例。 */
    public static Criterion<Instance> criterion(Milestone milestone) {
        return INSTANCE.createCriterion(new Instance(Optional.empty(), milestone));
    }

    public void trigger(ServerPlayer player, Milestone milestone) {
        this.trigger(player, instance -> instance.milestone() == milestone);
    }

    public record Instance(Optional<ContextAwarePredicate> player, Milestone milestone)
            implements SimpleCriterionTrigger.SimpleInstance {

        public static final Codec<Instance> CODEC = RecordCodecBuilder.create(
                instance -> instance.group(
                        EntityPredicate.ADVANCEMENT_CODEC.optionalFieldOf("player").forGetter(Instance::player),
                        Milestone.CODEC.fieldOf("milestone").forGetter(Instance::milestone)
                ).apply(instance, Instance::new));
    }
}