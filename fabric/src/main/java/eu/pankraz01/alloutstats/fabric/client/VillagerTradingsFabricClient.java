package eu.pankraz01.alloutstats.fabric.client;

import eu.pankraz01.villagertradings.api.trade.TradeNetworking;
import net.fabricmc.api.ClientModInitializer;

public final class VillagerTradingsFabricClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        TradeNetworking.registerClient();
    }
}
