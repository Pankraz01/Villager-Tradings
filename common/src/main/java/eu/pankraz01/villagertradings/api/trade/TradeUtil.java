package eu.pankraz01.villagertradings.api.trade;

import net.minecraft.core.NonNullList;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

import java.util.Collection;

final class TradeUtil {
    private TradeUtil() {}

    static boolean hasRequiredItems(Player player, Collection<ItemStack> required) {
        Inventory inventory = player.getInventory();
        for (ItemStack needed : required) {
            if (!hasStack(inventory, needed)) {
                return false;
            }
        }
        return true;
    }

    static void consumeRequiredItems(Player player, Collection<ItemStack> required) {
        Inventory inventory = player.getInventory();
        for (ItemStack needed : required) {
            removeStack(inventory, needed);
        }
    }

    private static boolean hasStack(Inventory inventory, ItemStack needed) {
        int remaining = needed.getCount();
        for (ItemStack stack : allSlots(inventory)) {
            if (!stack.isEmpty() && ItemStack.isSameItemSameComponents(stack, needed)) {
                remaining -= stack.getCount();
                if (remaining <= 0) {
                    return true;
                }
            }
        }
        return false;
    }

    private static void removeStack(Inventory inventory, ItemStack needed) {
        int remaining = needed.getCount();
        for (int i = 0; i < inventory.items.size() && remaining > 0; i++) {
            ItemStack stack = inventory.items.get(i);
            remaining = drainStack(needed, stack, remaining);
            inventory.items.set(i, stack.isEmpty() ? ItemStack.EMPTY : stack);
        }

        for (int i = 0; i < inventory.offhand.size() && remaining > 0; i++) {
            ItemStack stack = inventory.offhand.get(i);
            remaining = drainStack(needed, stack, remaining);
            inventory.offhand.set(i, stack.isEmpty() ? ItemStack.EMPTY : stack);
        }
    }

    private static int drainStack(ItemStack needed, ItemStack stack, int remaining) {
        if (remaining <= 0) return 0;
        if (stack.isEmpty()) return remaining;
        if (!ItemStack.isSameItemSameComponents(stack, needed)) return remaining;

        int toRemove = Math.min(stack.getCount(), remaining);
        stack.shrink(toRemove);
        return remaining - toRemove;
    }

    private static Iterable<ItemStack> allSlots(Inventory inventory) {
        NonNullList<ItemStack> combined = NonNullList.create();
        combined.addAll(inventory.items);
        combined.addAll(inventory.offhand);
        return combined;
    }
}
