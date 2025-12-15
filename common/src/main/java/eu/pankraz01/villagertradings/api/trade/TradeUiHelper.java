package eu.pankraz01.villagertradings.api.trade;

import dev.architectury.networking.NetworkManager;
import eu.pankraz01.villagertradings.config.TranslationConfig;
import io.netty.buffer.Unpooled;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;

import java.util.List;
import java.util.UUID;

/** Opens the trade UI; requires client-side mod, no fallback. */
public final class TradeUiHelper {
    private TradeUiHelper() {}

    public static void openTrade(ServerPlayer player, Entity villager, TradeRecipe recipe) {
        if (hasClientTradeSupport(player)) {
            openClientTrade(player, villager.getUUID(), recipe);
            return;
        }

        maybeWarnMissingClient(player);
    }

    private static boolean hasClientTradeSupport(ServerPlayer player) {
        return TradeNetworking.hasClientSupport(player);
    }

    private static void openClientTrade(ServerPlayer player, UUID villagerId, TradeRecipe recipe) {
        RegistryFriendlyByteBuf buffer = new RegistryFriendlyByteBuf(
            Unpooled.buffer(), player.registryAccess());

        buffer.writeUUID(villagerId);
        List<ItemStack> inputs = recipe.inputs();
        buffer.writeVarInt(inputs.size());
        for (ItemStack stack : inputs) {
            ItemStack.STREAM_CODEC.encode(buffer, stack);
        }
        ItemStack.STREAM_CODEC.encode(buffer, recipe.result());

        NetworkManager.sendToPlayer(player, TradeNetworking.TRADE_UI_CHANNEL, buffer);
    }

    private static void maybeWarnMissingClient(ServerPlayer player) {
        player.displayClientMessage(TranslationConfig.component("hint.client_mod_required"), false);
    }

    public static void onPlayerQuit(ServerPlayer player) {
        // no-op, message is per interaction
    }
}
