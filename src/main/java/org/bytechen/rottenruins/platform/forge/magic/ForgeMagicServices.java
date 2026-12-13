package org.bytechen.rottenruins.platform.forge.magic;

import net.minecraft.core.Holder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import org.bytechen.rottenruins.core.magic.model.MagicType;
import org.bytechen.rottenruins.core.magic.rules.MagicMath;
import org.bytechen.rottenruins.overworld.registry.RegisterAttributes;
import org.bytechen.rottenruins.overworld.registry.RegisterItem;
import org.bytechen.rottenruins.overworld.registry.WandEnchantments;
import net.neoforged.neoforge.common.NeoForge;
import org.bytechen.rottenruins.api.magic.MagicCastEvent;
import org.bytechen.rottenruins.api.magic.ManaRestoreEvent;
import org.bytechen.rottenruins.gameplay.magic.MagicRuntime;
import org.bytechen.rottenruins.gameplay.magic.inventory.SpellInventory;
import org.bytechen.rottenruins.gameplay.magic.state.ManaAccount;
import org.bytechen.rottenruins.platform.forge.infection.attachment.Attachments;

/**
 * {@link MagicRuntime.Services} 的 1.21.1 实现。
 *
 * <h3>玩家状态 = 附件（2026-12 修复「重登/换维度后法力与法术槽丢失」）</h3>
 * <ul>
 *   <li>{@code inventory(player)} → {@code player.getData(Attachments.SPELL_INVENTORY)}，
 *       即附件 {@code rotten_ruins:spell_inventory}（{@code SpellInventory}，{@code copyOnDeath()}）；</li>
 *   <li>{@code mana(player)} → {@code player.getData(Attachments.MANA)}
 *       （{@code ManaAccount}，{@code copyOnDeath()}）；</li>
 *   <li>两者都由 {@link Attachments} 用 {@code IAttachmentSerializer}（holder 感知）序列化，
 *       存档字节复用 {@code MagicStorage}，与 1.20.1 能力存档一致。</li>
 * </ul>
 *
 * <p><b>⚠ 修掉一个我自己引入的递归</b>：上一轮这里写成了
 * {@code MagicHandle.getPool(player)} / {@code getMana(player)}，而
 * {@code MagicHandle.getPool} 的实现正是 {@code MagicRuntime.services().inventory(player)} ——
 * 即 <b>无限递归 → StackOverflowError</b>（首次访问法力/法术槽必崩）。现在改为直接读附件，
 * 调用链变成 {@code MagicHandle → services().inventory → getData(SPELL_INVENTORY)}，单向、可终止。</p>
 *
 * <h3>{@code efficiencyLevel(ItemStack)} —— 无上下文也能解析附魔</h3>
 * <p>registry 把 {@code WandEnchantments} 改成数据驱动后（{@code Registries.ENCHANTMENT} 是
 * data-pack registry，{@code DeferredRegister} 在 1.21.1 不生效），{@code EFFICIENCY} 只剩
 * {@code ResourceKey<Enchantment>}，而 {@code EnchantmentHelper.getItemEnchantmentLevel} 要 {@code Holder}。
 * 解法是反查：附魔就存在物品的 {@code DataComponents.ENCHANTMENTS} 里、内容本身就是
 * {@code Holder<Enchantment>}，于是遍历 {@code staff.getEnchantments().keySet()} 比
 * {@code unwrapKey()} 即可，<b>不需要 registry 上下文</b>，接口签名也不用变。</p>
 */
public final class ForgeMagicServices implements MagicRuntime.Services {

    @Override public boolean hasSchoolAccessory(Player player, org.bytechen.rottenruins.core.magic.model.MagicTypes types) {
        return org.bytechen.rottenruins.content.magic.curios.ICuriosBase.isSchoolEquipped(player, types);
    }

    @Override public double generalPower(Player player) {
        return RegisterAttributes.valueOf(player, RegisterAttributes.SPELL_POWER, MagicMath.BASE_SPELL_POWER);
    }

    @Override public double schoolPower(Player player, MagicType type) {
        return RegisterAttributes.valueOf(player, RegisterAttributes.spellPowerOf(type), 0.0d);
    }

    /**
     * 法杖「法力效率」附魔等级；无该附魔 → 0。
     *
     * <p>只读物品自身的 {@code ENCHANTMENTS} 组件，按 {@link Holder#unwrapKey()} 与
     * {@link WandEnchantments#EFFICIENCY}（{@code ResourceKey}）比对，不依赖 registry。
     * 等价 1.20.1 的 {@code EnchantmentHelper.getItemEnchantmentLevel(WandEnchantments.EFFICIENCY, staff)}。</p>
     */
    @Override public int efficiencyLevel(ItemStack staff) {
        if (staff == null || staff.isEmpty()) return 0;
        var enchantments = staff.getEnchantments();
        for (Holder<Enchantment> holder : enchantments.keySet()) {
            if (holder.unwrapKey().filter(WandEnchantments.EFFICIENCY::equals).isPresent()) {
                return enchantments.getLevel(holder);
            }
        }
        return 0;
    }

    @Override public Item emptyWand() { return RegisterItem.WAND.get(); }

    /** 玩家法术槽（附件，随玩家持久化；{@code copyOnDeath}）。 */
    @Override public SpellInventory inventory(Player player) {
        return player.getData(Attachments.SPELL_INVENTORY);
    }

    /** 玩家法力账户（附件，随玩家持久化；{@code copyOnDeath}）。 */
    @Override public ManaAccount mana(Player player) {
        return player.getData(Attachments.MANA);
    }

    @Override public boolean beforeCast(MagicCastEvent event) { return NeoForge.EVENT_BUS.post(event).isCanceled(); }

    @Override public void afterCast(MagicCastEvent.Post event) { NeoForge.EVENT_BUS.post(event); }

    @Override public boolean beforeRestore(ManaRestoreEvent event) { return NeoForge.EVENT_BUS.post(event).isCanceled(); }

    @Override public void afterRestore(ManaRestoreEvent.Post event) { NeoForge.EVENT_BUS.post(event); }
}
