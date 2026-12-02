package com.abyssitems;

import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;

@Mod(AbyssItems.MODID)
public class AbyssItems {
    public static final String MODID = "abyssitems";

    public AbyssItems(IEventBus modBus) {
        ModItems.ARMOR_MATERIALS.register(modBus);
        ModItems.ITEMS.register(modBus);
        ModItems.TABS.register(modBus);
    }
}
