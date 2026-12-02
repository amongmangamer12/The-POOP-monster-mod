package com.abyssitems;

import com.abyssitems.item.*;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.*;
import net.minecraft.world.item.component.Unbreakable;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.Enchantments;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

import net.minecraft.Util;
import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.item.crafting.Ingredient;
import net.neoforged.neoforge.registries.DeferredHolder;

import java.util.EnumMap;
import java.util.List;
import java.util.function.Supplier;

public class ModItems {
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(AbyssItems.MODID);
    public static final DeferredRegister<CreativeModeTab> TABS =
            DeferredRegister.create(Registries.CREATIVE_MODE_TAB, AbyssItems.MODID);

    public static final DeferredRegister<ArmorMaterial> ARMOR_MATERIALS =
            DeferredRegister.create(Registries.ARMOR_MATERIAL, AbyssItems.MODID);

    /** No armor points of its own (Scarlet Vow gets its power from enchants and perks); only supplies the worn texture. */
    public static final DeferredHolder<ArmorMaterial, ArmorMaterial> SCARLET_MATERIAL =
            ARMOR_MATERIALS.register("scarlet_vow", () -> new ArmorMaterial(
                    Util.make(new EnumMap<>(ArmorItem.Type.class), m -> {
                        for (ArmorItem.Type t : ArmorItem.Type.values()) m.put(t, 0);
                    }),
                    15,
                    SoundEvents.ARMOR_EQUIP_NETHERITE,
                    () -> Ingredient.of(Items.NETHERITE_INGOT),
                    List.of(new ArmorMaterial.Layer(ResourceLocation.fromNamespaceAndPath(AbyssItems.MODID, "scarlet_vow"))),
                    0.0f,
                    0.0f));

    private static Item.Properties mythic() {
        return new Item.Properties().rarity(Rarity.EPIC).fireResistant()
                .component(DataComponents.UNBREAKABLE, new Unbreakable(true));
    }

    // Netherite sword stats: 8 attack damage, 1.6 attack speed
    public static final DeferredItem<Item> REAPERS_SCYTHE = ITEMS.register("reapers_scythe",
            () -> new ReapersScytheItem(false, mythic().attributes(SwordItem.createAttributes(Tiers.NETHERITE, 3, -2.4f))));

    public static final DeferredItem<Item> ENVY = ITEMS.register("envy",
            () -> new ReapersScytheItem(true, mythic().attributes(SwordItem.createAttributes(Tiers.NETHERITE, 3, -2.4f))));

    public static final DeferredItem<Item> MAZEHEART = ITEMS.register("mazeheart",
            () -> new MazeheartItem(mythic().stacksTo(1)
                    .component(DataComponents.TOOL, MaceItem.createToolProperties())
                    .attributes(MaceItem.createAttributes())
                    .component(DataComponents.ENCHANTMENT_GLINT_OVERRIDE, true)));

    public static final DeferredItem<Item> SCARLET_VOW = ITEMS.register("scarlet_vow",
            () -> new ScarletVowItem(SCARLET_MATERIAL, mythic().stacksTo(1)));

    public static final DeferredItem<Item> WINGS_OF_DAEDALUS = ITEMS.register("wings_of_daedalus",
            () -> new WingsOfDaedalusItem(mythic().stacksTo(1).attributes(WingsOfDaedalusItem.attributes())));

    public static final DeferredItem<Item> HERETIC_GEM = ITEMS.register("heretic_gem",
            () -> new HereticGemItem(new Item.Properties().rarity(Rarity.EPIC).stacksTo(1)));

    @SuppressWarnings("unchecked")
    private static ItemStack ench(HolderLookup.Provider lookup, Item item, Object... spec) {
        ItemStack stack = new ItemStack(item);
        HolderLookup.RegistryLookup<Enchantment> reg = lookup.lookupOrThrow(Registries.ENCHANTMENT);
        for (int i = 0; i < spec.length; i += 2) {
            stack.enchant(reg.getOrThrow((ResourceKey<Enchantment>) spec[i]), (Integer) spec[i + 1]);
        }
        return stack;
    }

    public static final Supplier<CreativeModeTab> TAB = TABS.register("abyssal_items",
            () -> CreativeModeTab.builder()
                    .title(Component.translatable("itemGroup.abyssitems"))
                    .icon(() -> new ItemStack(REAPERS_SCYTHE.get()))
                    .displayItems((params, out) -> {
                        HolderLookup.Provider h = params.holders();
                        out.accept(ench(h, REAPERS_SCYTHE.get(), Enchantments.SHARPNESS, 5,
                                Enchantments.SWEEPING_EDGE, 3, Enchantments.LOOTING, 3));
                        out.accept(ench(h, ENVY.get(), Enchantments.SHARPNESS, 5,
                                Enchantments.SWEEPING_EDGE, 3, Enchantments.LOOTING, 3));
                        out.accept(ench(h, MAZEHEART.get(), Enchantments.DENSITY, 5, Enchantments.WIND_BURST, 1));
                        out.accept(ench(h, SCARLET_VOW.get(), Enchantments.PROTECTION, 4,
                                Enchantments.FIRE_PROTECTION, 4, Enchantments.BLAST_PROTECTION, 4,
                                Enchantments.PROJECTILE_PROTECTION, 4, Enchantments.AQUA_AFFINITY, 1,
                                Enchantments.RESPIRATION, 3));
                        out.accept(ench(h, WINGS_OF_DAEDALUS.get(), Enchantments.PROTECTION, 4));
                        out.accept(new ItemStack(HERETIC_GEM.get()));
                    })
                    .build());
}
