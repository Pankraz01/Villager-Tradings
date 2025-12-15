package eu.pankraz01.villagertradings.config;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import dev.architectury.platform.Platform;
import eu.pankraz01.villagertradings.VillagerTradings;
import eu.pankraz01.villagertradings.api.trade.TradeRecipe;
import eu.pankraz01.villagertradings.api.trade.TradeStorage;
import eu.pankraz01.villagertradings.commands.VillagerDataStorage;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Optional;

/**
 * Exports villager trade data and metadata into a config JSON for persistence/inspection.
 */
public final class VillagerConfigExporter {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final String FILE_NAME = VillagerTradings.MOD_ID + "-villagers.json";

    private VillagerConfigExporter() {}

    public static void exportAll(MinecraftServer server) {
        if (server == null) return;
        ServerLevel overworld = server.overworld();
        if (overworld == null) return;

        VillagerDataStorage villagerStorage = VillagerDataStorage.get(overworld);
        JsonArray villagers = new JsonArray();

        villagerStorage.list().forEach(tracked -> {
            JsonObject entry = new JsonObject();
            entry.addProperty("id", tracked.id().toString());
            entry.addProperty("name", tracked.name());
            entry.addProperty("dimension", tracked.dimension().location().toString());

            JsonObject pos = new JsonObject();
            pos.addProperty("x", tracked.x());
            pos.addProperty("y", tracked.y());
            pos.addProperty("z", tracked.z());
            entry.add("position", pos);
            entry.addProperty("lookAtNearest", tracked.lookAtNearest());

            entry.addProperty("soundEnabled", resolveSound(server, tracked.id()));

            Optional<TradeRecipe> recipe = findRecipe(server, tracked.id());
            recipe.ifPresent(value -> entry.add("recipe", serializeRecipe(value)));

            villagers.add(entry);
        });

        JsonObject root = new JsonObject();
        root.add("villagers", villagers);

        Path configDir = Platform.getConfigFolder().resolve("VillagerTradings");
        Path configPath = configDir.resolve(FILE_NAME);
        try {
            Files.createDirectories(configPath.getParent());
            Files.writeString(configPath, GSON.toJson(root), StandardCharsets.UTF_8);
        } catch (Exception exception) {
            System.err.println("[VillagerTradings] Konnte Villager-Config nicht schreiben: " + exception.getMessage());
        }
    }

    private static Optional<TradeRecipe> findRecipe(MinecraftServer server, java.util.UUID villagerId) {
        for (ServerLevel level : server.getAllLevels()) {
            Optional<TradeRecipe> recipe = TradeStorage.get(level).get(villagerId);
            if (recipe.isPresent()) {
                return recipe;
            }
        }
        return Optional.empty();
    }

    private static boolean resolveSound(MinecraftServer server, java.util.UUID villagerId) {
        VillagerDataStorage storage = VillagerDataStorage.get(server.overworld());
        return storage.find(villagerId)
            .map(VillagerDataStorage.TrackedVillager::soundEnabled)
            .orElse(VillagerSettingsConfig.defaultSound());
    }

    private static JsonObject serializeRecipe(TradeRecipe recipe) {
        JsonObject obj = new JsonObject();
        JsonArray inputs = new JsonArray();
        for (ItemStack stack : recipe.inputs()) {
            inputs.add(serializeStack(stack));
        }
        obj.add("inputs", inputs);
        obj.add("result", serializeStack(recipe.result()));
        return obj;
    }

    private static JsonObject serializeStack(ItemStack stack) {
        JsonObject json = new JsonObject();
        json.addProperty("item", BuiltInRegistries.ITEM.getKey(stack.getItem()).toString());
        json.addProperty("count", stack.getCount());
        return json;
    }
}
