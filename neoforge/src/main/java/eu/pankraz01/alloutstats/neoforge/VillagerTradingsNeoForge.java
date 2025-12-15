package eu.pankraz01.alloutstats.neoforge;

import net.neoforged.fml.common.Mod;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.loading.FMLEnvironment;
import eu.pankraz01.alloutstats.neoforge.client.VillagerTradingsNeoForgeClient;
import eu.pankraz01.villagertradings.VillagerTradings;

@Mod(VillagerTradings.MOD_ID)
public final class VillagerTradingsNeoForge {
    public VillagerTradingsNeoForge() {
        VillagerTradings.init();

        if (FMLEnvironment.dist == Dist.CLIENT) {
            VillagerTradingsNeoForgeClient.init();
        }
    }
}
