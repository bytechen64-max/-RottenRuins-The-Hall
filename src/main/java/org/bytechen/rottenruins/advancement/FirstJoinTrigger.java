package org.bytechen.rottenruins.advancement;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.advancements.Criterion;
import net.minecraft.advancements.critereon.ContextAwarePredicate;
import net.minecraft.advancements.critereon.EntityPredicate;
import net.minecraft.advancements.critereon.SimpleCriterionTrigger;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import org.bytechen.rottenruins.utils.ModUtils;

import java.util.Optional;

/**
 * 「玩家初次进入世界」判据触发器。
 *
 * <p>原版没有「登录即触发」的进度判据：{@code minecraft:tick} 语义上是每 tick 都在判定，
 * 与「第一次进入世界」不是一回事。所以这里按原版 {@link SimpleCriterionTrigger} 的写法
 * 自建一个最小判据：</p>
 * <ul>
 *   <li>数据侧：进度的 criterion 写成 {@code "trigger": "rotten_ruins:first_join"}，不带额外条件；</li>
 *   <li>运行侧：{@code PlayerEvent.PlayerLoggedInEvent} 里调用 {@link #trigger(ServerPlayer)}；</li>
 *   <li>数据生成侧：用 {@link #criterion()} 取一个 {@code Criterion} 填进进度。</li>
 * </ul>
 *
 * <p><b>1.21.1 迁移要点（逐条对 nf212 核过）</b>：</p>
 * <ul>
 *   <li>{@code CriterionTrigger#codec()} 成了抽象方法，返回 {@code Codec<T>}；旧的
 *       {@code getId()} / {@code createInstance(JsonObject, ContextAwarePredicate, DeserializationContext)}
 *       整套 JSON 反序列化入口已删除（{@code SerializationContext}/{@code DeserializationContext}
 *       在 1.21.1 都不存在了）。</li>
 *   <li>判据实例必须是 {@code SimpleCriterionTrigger.SimpleInstance} 的实现，唯一要求是
 *       {@code Optional<ContextAwarePredicate> player()}；原版把它写成 record +
 *       {@code EntityPredicate.ADVANCEMENT_CODEC.optionalFieldOf("player")}。</li>
 *   <li>{@code AbstractCriterionTriggerInstance} 类已删除 → 直接实现 {@code SimpleInstance}。</li>
 * </ul>
 *
 * <p>进度是「每个玩家 / 每个存档」只发放一次的数据，重复登录时原版的 award 天然是 no-op，
 * 不需要额外记录「这个玩家是否已经登录过」。</p>
 */
public class FirstJoinTrigger extends SimpleCriterionTrigger<FirstJoinTrigger.TriggerInstance> {

    /** 判据 id；成就 JSON 里 criterion 的 trigger 字段写这个。 */
    public static final ResourceLocation ID = ModUtils.modLoc("first_join");

    /** 单例：注册与触发都走它。 */
    public static final FirstJoinTrigger INSTANCE = new FirstJoinTrigger();

    private FirstJoinTrigger() {
    }

    @Override
    public Codec<TriggerInstance> codec() {
        return TriggerInstance.CODEC;
    }

    /** 数据生成用：不带任何条件的判据。 */
    public static Criterion<TriggerInstance> criterion() {
        return INSTANCE.createCriterion(new TriggerInstance(Optional.empty()));
    }

    /** 对指定玩家发放一次触发；没有监听该进度的监听者 / 进度已完成时静默无副作用。 */
    public void trigger(ServerPlayer player) {
        this.trigger(player, instance -> true);
    }

    /** 判据实例：不携带任何条件（只有可选的 player 谓词）。 */
    public record TriggerInstance(Optional<ContextAwarePredicate> player)
            implements SimpleCriterionTrigger.SimpleInstance {

        public static final Codec<TriggerInstance> CODEC = RecordCodecBuilder.create(
                instance -> instance.group(
                        EntityPredicate.ADVANCEMENT_CODEC.optionalFieldOf("player")
                                .forGetter(TriggerInstance::player)
                ).apply(instance, TriggerInstance::new));
    }
}