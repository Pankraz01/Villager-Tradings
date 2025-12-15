package eu.pankraz01.villagertradings.config;

import eu.pankraz01.villagertradings.commands.VillagerDataStorage;
import net.minecraft.commands.arguments.EntityAnchorArgument;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.entity.player.Player;

/**
 * Makes auto-look villagers face the nearest player.
 */
public final class VillagerLookManager {
    private static final double MAX_DISTANCE = 64.0D;

    private VillagerLookManager() {}

    public static void tick(ServerLevel level) {
        VillagerDataStorage storage = VillagerDataStorage.get(level);
        storage.list().forEach(tracked -> {
            if (!tracked.lookAtNearest()) return;
            if (!tracked.dimension().equals(level.dimension())) return;

            Entity entity = level.getEntity(tracked.id());
            if (!(entity instanceof Villager villager)) return;

            Player nearest = level.getNearestPlayer(villager, MAX_DISTANCE);
            if (nearest != null) {
                villager.lookAt(EntityAnchorArgument.Anchor.EYES, nearest.position());
            }
        });
    }
}
