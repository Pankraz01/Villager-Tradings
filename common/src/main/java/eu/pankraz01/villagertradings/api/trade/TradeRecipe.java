package eu.pankraz01.villagertradings.api.trade;

import net.minecraft.world.item.ItemStack;

import java.util.List;

/**
 * Simple recipe descriptor for multi-input trades.
 */
public record TradeRecipe(List<ItemStack> inputs, ItemStack result) {
}
