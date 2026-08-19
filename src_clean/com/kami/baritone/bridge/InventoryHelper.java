package com.kami.baritone.bridge;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.block.ShulkerBoxBlock;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.item.BlockItem;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.registry.Registries;

public final class InventoryHelper {
    private static final int MAIN_INVENTORY_SLOTS = 36;

    public int getFreeSlotCount(ClientPlayerEntity player) {
        if (player == null) {
            return 0;
        }
        int free = 0;
        for (int slot = 0; slot < MAIN_INVENTORY_SLOTS; slot++) {
            if (player.getInventory().getStack(slot).isEmpty()) {
                free++;
            }
        }
        return free;
    }

    public List<String> getSellableItemIds(ClientPlayerEntity player, List<Item> keepItems, List<Item> orderItems, boolean sellOrderLeftovers, boolean autoProtect) {
        if (player == null) {
            return List.of();
        }
        Set<String> itemIds = new LinkedHashSet<>();
        for (int slot = 0; slot < MAIN_INVENTORY_SLOTS; slot++) {
            ItemStack stack = player.getInventory().getStack(slot);
            if (!stack.isEmpty()
                    && !this.containsItem(keepItems, stack.getItem())
                    && (sellOrderLeftovers || !this.containsItem(orderItems, stack.getItem()))
                    && (!autoProtect || !this.isProtected(stack))) {
                itemIds.add(Registries.ITEM.getId(stack.getItem()).toString());
            }
        }
        return List.copyOf(itemIds);
    }

    private boolean containsItem(List<Item> items, Item item) {
        return items != null && items.contains(item);
    }

    private boolean isProtected(ItemStack stack) {
        if (stack.isDamageable()) {
            return true;
        }
        if (stack.isOf(Items.SPAWNER) || stack.isOf(Items.ENDER_CHEST)) {
            return true;
        }
        if (stack.isOf(Items.BUNDLE) || stack.isOf(Items.ENCHANTED_BOOK)) {
            return true;
        }
        if (stack.getItem() instanceof BlockItem blockItem && blockItem.getBlock() instanceof ShulkerBoxBlock) {
            return true;
        }
        if (stack.contains(DataComponentTypes.CUSTOM_NAME) || stack.contains(DataComponentTypes.CUSTOM_DATA)) {
            return true;
        }
        return stack.hasEnchantments();
    }
}
