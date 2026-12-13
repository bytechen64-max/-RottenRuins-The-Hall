package org.bytechen.rottenruins.overworld.registry;

import net.minecraft.world.inventory.MenuType;
import net.neoforged.neoforge.common.extensions.IMenuTypeExtension;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.minecraft.core.registries.BuiltInRegistries;
import net.neoforged.neoforge.registries.DeferredHolder;
import org.bytechen.rottenruins.HallMod;
import org.bytechen.rottenruins.content.item.IndexQueryMenu;
import org.bytechen.rottenruins.overworld.inventory.PotentialCraftingMenu;
import org.bytechen.rottenruins.overworld.inventory.SourceMachineMenu;

public final class SourceMenus {
    public static final DeferredRegister<MenuType<?>> MENUS=DeferredRegister.create(BuiltInRegistries.MENU,HallMod.MODID);
    public static final DeferredHolder<MenuType<?>, MenuType<SourceMachineMenu>> SOURCE_MACHINE=MENUS.register("source_machine",()->IMenuTypeExtension.create(SourceMachineMenu::new));

    /** 势能合成台的界面：16 格环形材料位 + 圆心产物位。 */
    public static final DeferredHolder<MenuType<?>, MenuType<PotentialCraftingMenu>> POTENTIAL_CRAFTING=
            MENUS.register("potential_crafting",()->IMenuTypeExtension.create(PotentialCraftingMenu::new));

    /** 索引查询阵列的界面：没有槽位，只有开机校验动画与查询列表（条目待接入）。 */
    public static final DeferredHolder<MenuType<?>, MenuType<IndexQueryMenu>> INDEX_QUERY=
            MENUS.register("index_query",()->IMenuTypeExtension.create(IndexQueryMenu::new));

    private SourceMenus() {}
}
