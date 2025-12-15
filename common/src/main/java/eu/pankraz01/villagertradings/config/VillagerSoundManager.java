package eu.pankraz01.villagertradings.config;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.npc.Villager;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ThreadLocalRandom;

import eu.pankraz01.villagertradings.commands.VillagerDataStorage;

/**
 * Plays random ambient sounds for custom villagers only.
 */
public final class VillagerSoundManager {
    private static final Map<UUID, Long> nextPlayTick = new ConcurrentHashMap<>();

    private VillagerSoundManager() {}

    public static void tick(ServerLevel level) {
        ThreadLocalRandom random = ThreadLocalRandom.current();
        VillagerDataStorage storage = VillagerDataStorage.get(level);

        storage.list().forEach(tracked -> {
            if (!tracked.dimension().equals(level.dimension())) return;

            Entity entity = level.getEntity(tracked.id());
            if (!(entity instanceof Villager villager)) {
                return;
            }

            // Always silence vanilla sounds; our custom sounds are handled here.
            if (!villager.isSilent()) {
                villager.setSilent(true);
            }

            if (!tracked.soundEnabled()) {
                return;
            }

            long gameTime = level.getGameTime();
            long next = nextPlayTick.getOrDefault(villager.getUUID(), 0L);
            if (gameTime < next) {
                return;
            }

            ResourceLocation soundId = VillagerSoundsConfig.pickRandomSound();
            if (soundId == null) return;

            SoundEvent event = SoundEvent.createVariableRangeEvent(soundId);
            float volume = VillagerSoundsConfig.volume();
            float pitch = VillagerSoundsConfig.randomPitch(random);
            level.playSound(null, villager.blockPosition(), event, SoundSource.NEUTRAL, volume, pitch);

            long delay = VillagerSoundsConfig.nextInterval(random);
            nextPlayTick.put(villager.getUUID(), gameTime + delay);
        });
    }

}
