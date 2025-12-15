package eu.pankraz01.villagertradings.config;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import dev.architectury.platform.Platform;
import eu.pankraz01.villagertradings.VillagerTradings;
import net.minecraft.resources.ResourceLocation;

import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Loads custom villager ambient sound settings.
 */
public final class VillagerSoundsConfig {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final List<ResourceLocation> DEFAULT_SOUNDS = List.of(
        ResourceLocation.fromNamespaceAndPath(VillagerTradings.MOD_ID, "custom_villager")
    );
    private static final int DEFAULT_MIN_INTERVAL = 200; // 10s
    private static final int DEFAULT_MAX_INTERVAL = 600; // 30s
    private static final float DEFAULT_VOLUME = 1.0F;
    private static final float DEFAULT_PITCH_MIN = 0.9F;
    private static final float DEFAULT_PITCH_MAX = 1.1F;

    private static List<ResourceLocation> soundEvents = DEFAULT_SOUNDS;
    private static int minInterval = DEFAULT_MIN_INTERVAL;
    private static int maxInterval = DEFAULT_MAX_INTERVAL;
    private static float volume = DEFAULT_VOLUME;
    private static float pitchMin = DEFAULT_PITCH_MIN;
    private static float pitchMax = DEFAULT_PITCH_MAX;

    private VillagerSoundsConfig() {}

    public static void load() {
        Path path = resolveConfigPath(VillagerTradings.MOD_ID + "-sounds.json");
        try {
            if (Files.notExists(path)) {
                writeDefaults(path);
            }
            try (Reader reader = Files.newBufferedReader(path, StandardCharsets.UTF_8)) {
                JsonObject json = GSON.fromJson(reader, JsonObject.class);
                if (json != null) {
                    soundEvents = parseSoundList(json.getAsJsonArray("sounds"));
                    minInterval = Math.max(40, json.has("minIntervalTicks") ? json.get("minIntervalTicks").getAsInt() : DEFAULT_MIN_INTERVAL);
                    maxInterval = Math.max(minInterval, json.has("maxIntervalTicks") ? json.get("maxIntervalTicks").getAsInt() : DEFAULT_MAX_INTERVAL);
                    volume = json.has("volume") ? json.get("volume").getAsFloat() : DEFAULT_VOLUME;
                    pitchMin = json.has("pitchMin") ? json.get("pitchMin").getAsFloat() : DEFAULT_PITCH_MIN;
                    pitchMax = json.has("pitchMax") ? json.get("pitchMax").getAsFloat() : DEFAULT_PITCH_MAX;
                    if (pitchMax < pitchMin) {
                        float tmp = pitchMin;
                        pitchMin = pitchMax;
                        pitchMax = tmp;
                    }
                }
            }
        } catch (Exception exception) {
            System.err.println("[VillagerTradings] Konnte Villager-Sounds nicht laden: " + exception.getMessage());
            soundEvents = DEFAULT_SOUNDS;
            minInterval = DEFAULT_MIN_INTERVAL;
            maxInterval = DEFAULT_MAX_INTERVAL;
            volume = DEFAULT_VOLUME;
            pitchMin = DEFAULT_PITCH_MIN;
            pitchMax = DEFAULT_PITCH_MAX;
        }
    }

    private static void writeDefaults(Path path) throws java.io.IOException {
        Files.createDirectories(path.getParent());
        JsonObject json = new JsonObject();
        JsonArray sounds = new JsonArray();
        DEFAULT_SOUNDS.forEach(id -> sounds.add(id.toString()));
        json.add("sounds", sounds);
        json.addProperty("minIntervalTicks", DEFAULT_MIN_INTERVAL);
        json.addProperty("maxIntervalTicks", DEFAULT_MAX_INTERVAL);
        json.addProperty("volume", DEFAULT_VOLUME);
        json.addProperty("pitchMin", DEFAULT_PITCH_MIN);
        json.addProperty("pitchMax", DEFAULT_PITCH_MAX);
        Files.writeString(path, GSON.toJson(json), StandardCharsets.UTF_8);
    }

    private static List<ResourceLocation> parseSoundList(JsonArray array) throws JsonParseException {
        if (array == null || array.isEmpty()) return DEFAULT_SOUNDS;
        List<ResourceLocation> result = new ArrayList<>();
        array.forEach(element -> {
            if (element.isJsonPrimitive()) {
                ResourceLocation id = ResourceLocation.tryParse(element.getAsString());
                if (id != null) result.add(id);
            }
        });
        return result.isEmpty() ? DEFAULT_SOUNDS : List.copyOf(result);
    }

    public static ResourceLocation pickRandomSound() {
        if (soundEvents.isEmpty()) return null;
        int index = ThreadLocalRandom.current().nextInt(soundEvents.size());
        return soundEvents.get(index);
    }

    public static int nextInterval(ThreadLocalRandom random) {
        return random.nextInt(minInterval, maxInterval + 1);
    }

    public static float volume() {
        return volume;
    }

    public static float randomPitch(ThreadLocalRandom random) {
        return (float) (pitchMin + random.nextDouble() * (pitchMax - pitchMin));
    }

    private static Path resolveConfigPath(String fileName) {
        Path configDir = Platform.getConfigFolder().resolve("VillagerTradings");
        Path newPath = configDir.resolve(fileName);
        Path legacyPath = Platform.getConfigFolder().resolve(fileName);

        if (Files.notExists(newPath) && Files.exists(legacyPath)) {
            try {
                Files.createDirectories(configDir);
                Files.copy(legacyPath, newPath);
                return newPath;
            } catch (java.io.IOException ignored) {
                return legacyPath;
            }
        }

        return newPath;
    }
}
