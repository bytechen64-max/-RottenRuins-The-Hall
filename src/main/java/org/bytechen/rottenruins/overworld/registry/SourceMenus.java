package org.bytechen.rottenruins.overworld.registry;

import net.minecraft.world.inventory.MenuType;
import net.minecraftforge.common.extensions.IForgeMenuType;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;
import org.bytechen.rottenruins.HallMod;
import org.bytechen.rottenruins.content.item.IndexQueryMenu;
import org.bytechen.rottenruins.overworld.inventory.PotentialCraftingMenu;
import org.bytechen.rottenruins.overworld.inventory.SourceMachineMenu;

public final class SourceMenus {
    public static final DeferredRegister<MenuType<?>> MENUS=DeferredRegister.create(ForgeRegistries.MENU_TYPES,HallMod.MODID);
    public static final RegistryObject<MenuType<SourceMachineMenu>> SOURCE_MACHINE=MENUS.register("source_machine",()->IForgeMenuType.create(SourceMachineMenu::new));

    /** 势能合成台的界面：16 格环形材料位 + 圆心产物位。 */
    public static final RegistryObject<MenuType<PotentialCraftingMenu>> POTENTIAL_CRAFTING=
            MENUS.register("potential_crafting",()->IForgeMenuType.create(PotentialCraftingMenu::new));

    /** 索引查询阵列的界面：没有槽位，只有开机校验动画与查询列表（条目待接入）。 */
    public static final RegistryObject<MenuType<IndexQueryMenu>> INDEX_QUERY=
            MENUS.register("index_query",()->IForgeMenuType.create(IndexQueryMenu::new));

    private SourceMenus() {}
}
