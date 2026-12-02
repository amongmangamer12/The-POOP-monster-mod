package com.abyssitems;

import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;

/** Tiny helpers for storing counters on an ItemStack. */
public final class ItemData {
    private ItemData() {}

    public static int getInt(ItemStack s, String k) {
        return s.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag().getInt(k);
    }

    public static void setInt(ItemStack s, String k, int v) {
        CustomData.update(DataComponents.CUSTOM_DATA, s, t -> t.putInt(k, v));
    }

    public static String getStr(ItemStack s, String k) {
        return s.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag().getString(k);
    }

    public static void setStr(ItemStack s, String k, String v) {
        CustomData.update(DataComponents.CUSTOM_DATA, s, t -> t.putString(k, v));
    }
}
