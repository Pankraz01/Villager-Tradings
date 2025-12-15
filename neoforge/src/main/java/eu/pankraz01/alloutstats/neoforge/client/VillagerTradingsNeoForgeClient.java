package eu.pankraz01.alloutstats.neoforge.client;

import eu.pankraz01.villagertradings.api.trade.TradeNetworking;

public final class VillagerTradingsNeoForgeClient {
    private VillagerTradingsNeoForgeClient() {}

    public static void init() {
        TradeNetworking.registerClient();
    }
}
