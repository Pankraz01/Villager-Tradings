package eu.pankraz01.villagertradings.api.trade;

import dev.architectury.networking.NetworkManager;
import eu.pankraz01.villagertradings.VillagerTradings;
import eu.pankraz01.villagertradings.config.TranslationConfig;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.Minecraft;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.item.ItemStack;
import io.netty.buffer.Unpooled;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Shared networking hooks for custom villager trades.
 */
public final class TradeNetworking {
    public static final ResourceLocation TRADE_UI_CHANNEL =
        ResourceLocation.fromNamespaceAndPath(VillagerTradings.MOD_ID, "trade_ui");
    public static final ResourceLocation TRADE_CONFIRM_CHANNEL =
        ResourceLocation.fromNamespaceAndPath(VillagerTradings.MOD_ID, "trade_confirm");
    private static final ResourceLocation TRADE_HELLO_CHANNEL =
        ResourceLocation.fromNamespaceAndPath(VillagerTradings.MOD_ID, "trade_hello");

    private static final java.util.Set<UUID> supportedClients = java.util.concurrent.ConcurrentHashMap.newKeySet();
    @SuppressWarnings("unused")
    private static boolean helloSent = false;

    private TradeNetworking() {}

    public static void registerServer() {
        // Ensure the S2C payload type is registered on the server side.
        NetworkManager.registerReceiver(NetworkManager.Side.S2C, TRADE_UI_CHANNEL, (buf, context) -> {});

        NetworkManager.registerReceiver(NetworkManager.Side.C2S, TRADE_HELLO_CHANNEL, (buf, context) -> {
            if (context.getPlayer() != null) {
                supportedClients.add(context.getPlayer().getUUID());
            }
        });

        NetworkManager.registerReceiver(NetworkManager.Side.C2S, TRADE_CONFIRM_CHANNEL, (buf, context) -> {
            UUID villagerId = buf.readUUID();
            context.queue(() -> {
                if (context.getPlayer() instanceof ServerPlayer serverPlayer) {
                    handleTradeRequest(serverPlayer, villagerId);
                }
            });
        });
    }

    @Environment(EnvType.CLIENT)
    public static void registerClient() {
        // Ensure client knows outgoing C2S payload types.
        NetworkManager.registerReceiver(NetworkManager.Side.C2S, TRADE_HELLO_CHANNEL, (buf, context) -> {});
        NetworkManager.registerReceiver(NetworkManager.Side.C2S, TRADE_CONFIRM_CHANNEL, (buf, context) -> {});

        NetworkManager.registerReceiver(NetworkManager.Side.S2C, TRADE_UI_CHANNEL, (buf, context) -> {
            Minecraft minecraft = Minecraft.getInstance();
            var registryAccess = context.getPlayer() != null
                ? context.getPlayer().registryAccess()
                : minecraft.level != null ? minecraft.level.registryAccess() : null;

            RegistryFriendlyByteBuf registryBuf = buf instanceof RegistryFriendlyByteBuf rf
                ? rf
                : new RegistryFriendlyByteBuf(buf, registryAccess);

            UUID villagerId = registryBuf.readUUID();
            int inputCount = registryBuf.readVarInt();
            List<ItemStack> inputs = new ArrayList<>(inputCount);
            for (int i = 0; i < inputCount; i++) {
                inputs.add(ItemStack.STREAM_CODEC.decode(registryBuf));
            }
            ItemStack result = ItemStack.STREAM_CODEC.decode(registryBuf);

            context.queue(() -> TradeScreen.open(new TradeRecipe(List.copyOf(inputs), result), villagerId));
        });

        dev.architectury.event.events.client.ClientPlayerEvent.CLIENT_PLAYER_JOIN.register(player -> {
            RegistryFriendlyByteBuf buffer = new RegistryFriendlyByteBuf(
                Unpooled.buffer(), player.registryAccess());
            NetworkManager.sendToServer(TRADE_HELLO_CHANNEL, buffer);
            helloSent = true;
        });
        dev.architectury.event.events.client.ClientPlayerEvent.CLIENT_PLAYER_QUIT.register(player -> {
            helloSent = false;
        });
    }

    @Environment(EnvType.CLIENT)
    public static void requestTrade(UUID villagerId) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.player == null) return;

        RegistryFriendlyByteBuf buffer = new RegistryFriendlyByteBuf(
            Unpooled.buffer(), minecraft.player.registryAccess());
        buffer.writeUUID(villagerId);
        NetworkManager.sendToServer(TRADE_CONFIRM_CHANNEL, buffer);
    }

    public static boolean hasClientSupport(ServerPlayer player) {
        return supportedClients.contains(player.getUUID());
    }

    public static void onPlayerQuit(ServerPlayer player) {
        supportedClients.remove(player.getUUID());
    }

    private static void handleTradeRequest(ServerPlayer player, UUID villagerId) {
        if (player == null) return;

        ServerLevel level = player.serverLevel();
        TradeStorage storage = TradeStorage.get(level);

        TradeRecipe recipe = storage.get(villagerId).orElse(null);
        if (recipe == null) {
            player.displayClientMessage(TranslationConfig.component("trade.none"), true);
            return;
        }

        Entity entity = level.getEntity(villagerId);
        if (!(entity instanceof Villager villager)) {
            player.displayClientMessage(TranslationConfig.component("trade.villager_missing"), true);
            storage.remove(villagerId);
            return;
        }

        if (player.distanceToSqr(villager) > 64.0D) {
            player.displayClientMessage(TranslationConfig.component("trade.too_far"), true);
            return;
        }

        if (!TradeUtil.hasRequiredItems(player, recipe.inputs())) {
            player.displayClientMessage(TranslationConfig.component("trade.missing_items"), true);
            return;
        }

        TradeUtil.consumeRequiredItems(player, recipe.inputs());

        ItemStack reward = recipe.result().copy();
        if (!player.addItem(reward)) {
            player.drop(reward, false);
        }

        player.displayClientMessage(TranslationConfig.component("trade.completed"), true);
    }
}
