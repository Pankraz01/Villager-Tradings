package eu.pankraz01.villagertradings;

import dev.architectury.event.events.common.CommandRegistrationEvent;
import dev.architectury.event.events.common.InteractionEvent;
import dev.architectury.event.EventResult;
import dev.architectury.event.events.common.PlayerEvent;
import dev.architectury.event.events.common.EntityEvent;
import dev.architectury.event.events.common.LifecycleEvent;
import dev.architectury.event.events.common.TickEvent;
import dev.architectury.platform.Platform;
import eu.pankraz01.villagertradings.api.trade.TradeNetworking;
import eu.pankraz01.villagertradings.api.trade.TradeStorage;
import eu.pankraz01.villagertradings.api.trade.TradeUiHelper;
import eu.pankraz01.villagertradings.commands.VillagerCommand;
import eu.pankraz01.villagertradings.commands.VillagerDataStorage;
import eu.pankraz01.villagertradings.config.TranslationConfig;
import eu.pankraz01.villagertradings.config.VillagerConfigExporter;
import eu.pankraz01.villagertradings.config.VillagerLookManager;
import eu.pankraz01.villagertradings.config.VillagerSettingsConfig;
import eu.pankraz01.villagertradings.config.VillagerSoundManager;
import eu.pankraz01.villagertradings.config.VillagerSoundsConfig;
import net.fabricmc.api.EnvType;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.tags.DamageTypeTags;

import java.util.UUID;

public final class VillagerTradings {
    public static final String MOD_ID = "villager_tradings";

    public static void init() {
        TranslationConfig.load();
        VillagerSettingsConfig.load();
        VillagerSoundsConfig.load();

        if (Platform.getEnv() == EnvType.SERVER) {
            TradeNetworking.registerServer();
            LifecycleEvent.SERVER_STARTED.register(server ->
                VillagerConfigExporter.exportAll(server)
            );
            TickEvent.SERVER_LEVEL_POST.register(VillagerSoundManager::tick);
            TickEvent.SERVER_LEVEL_POST.register(VillagerLookManager::tick);
        }

        CommandRegistrationEvent.EVENT.register((dispatcher, registryAccess, selection) -> {
            VillagerCommand.register(dispatcher, registryAccess, selection);
        });

        EntityEvent.LIVING_HURT.register((entity, source, amount) -> {
            if (!(entity instanceof Villager villager)) return EventResult.pass();
            if (!(villager.level() instanceof ServerLevel serverLevel)) return EventResult.pass();
            if (VillagerDataStorage.get(serverLevel).find(villager.getUUID()).isEmpty()) return EventResult.pass();

            boolean bypassesInvulnerability = source.is(DamageTypeTags.BYPASSES_INVULNERABILITY);
            return villager.isInvulnerable() && !bypassesInvulnerability
                ? EventResult.interruptFalse()
                : EventResult.pass();
        });

        EntityEvent.LIVING_DEATH.register((entity, source) -> {
            if (!(entity instanceof Villager villager)) return EventResult.pass();
            if (!(villager.level() instanceof ServerLevel serverLevel)) return EventResult.pass();

            UUID villagerId = villager.getUUID();
            TradeStorage tradeStorage = TradeStorage.get(serverLevel);
            if (tradeStorage.get(villagerId).isPresent()) {
                tradeStorage.remove(villagerId);
            }

            VillagerDataStorage villagerStorage = VillagerDataStorage.get(serverLevel);
            villagerStorage.remove(villagerId);
            VillagerConfigExporter.exportAll(serverLevel.getServer());
            return EventResult.pass();
        });

        InteractionEvent.INTERACT_ENTITY.register((player, entity, hand) -> {
            if (!(player instanceof ServerPlayer serverPlayer)) return EventResult.pass();
            if (!(entity instanceof Villager)) return EventResult.pass();

            return TradeStorage.get(serverPlayer.serverLevel())
                .get(entity.getUUID())
                .map(recipe -> {
                    TradeUiHelper.openTrade(serverPlayer, entity, recipe);
                    return EventResult.interruptTrue();
                })
                .orElse(EventResult.pass());
        });

        PlayerEvent.PLAYER_QUIT.register(player -> {
            TradeNetworking.onPlayerQuit(player);
            TradeUiHelper.onPlayerQuit(player);
        });
    }
}
