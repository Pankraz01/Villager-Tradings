package eu.pankraz01.alloutstats.fabric;

import eu.pankraz01.villagertradings.VillagerTradings;
import net.fabricmc.api.ModInitializer;

public final class VillagerTradingsFabric implements ModInitializer {
    @Override
    public void onInitialize() {
        VillagerTradings.init();
    }
}
