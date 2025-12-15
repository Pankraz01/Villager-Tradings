package eu.pankraz01.villagertradings.config;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;
import dev.architectury.platform.Platform;
import eu.pankraz01.villagertradings.VillagerTradings;

import java.io.IOException;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * Stores default villager settings in a JSON config so they persist across restarts.
 */
public final class VillagerSettingsConfig {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final String KEY_DEFAULT_INVULNERABLE = "defaultInvulnerable";
    private static final String KEY_DEFAULT_FROZEN = "defaultFrozen";
    private static final String KEY_DEFAULT_SOUND = "defaultSound";

    private static boolean defaultInvulnerable;
    private static boolean defaultFrozen;
    private static boolean defaultSound = true;

    private VillagerSettingsConfig() {}

    public static synchronized void load() {
        Path configPath = resolveConfigPath(VillagerTradings.MOD_ID + "-settings.json");

        // Defaults if no file exists yet.
        boolean invulnerable = false;
        boolean frozen = false;
        boolean sound = true;

        try {
            if (Files.notExists(configPath)) {
                write(configPath, invulnerable, frozen, sound);
            }

            try (Reader reader = Files.newBufferedReader(configPath, StandardCharsets.UTF_8)) {
                JsonObject json = GSON.fromJson(reader, JsonObject.class);
                if (json != null) {
                    if (json.has(KEY_DEFAULT_INVULNERABLE)) {
                        invulnerable = json.get(KEY_DEFAULT_INVULNERABLE).getAsBoolean();
                    }
                    if (json.has(KEY_DEFAULT_FROZEN)) {
                        frozen = json.get(KEY_DEFAULT_FROZEN).getAsBoolean();
                    }
                    if (json.has(KEY_DEFAULT_SOUND)) {
                        sound = json.get(KEY_DEFAULT_SOUND).getAsBoolean();
                    }
                }
            }
        } catch (Exception exception) {
            System.err.println("[VillagerTradings] Konnte Villager-Settings nicht laden: " + exception.getMessage());
        }

        defaultInvulnerable = invulnerable;
        defaultFrozen = frozen;
        defaultSound = sound;
    }

    public static synchronized void updateDefaults(boolean invulnerable, boolean frozen, boolean sound) {
        if (defaultInvulnerable == invulnerable && defaultFrozen == frozen && defaultSound == sound) return;

        defaultInvulnerable = invulnerable;
        defaultFrozen = frozen;
        defaultSound = sound;

        Path configPath = resolveConfigPath(VillagerTradings.MOD_ID + "-settings.json");
        try {
            write(configPath, defaultInvulnerable, defaultFrozen, defaultSound);
        } catch (IOException exception) {
            System.err.println("[VillagerTradings] Konnte Villager-Settings nicht speichern: " + exception.getMessage());
        }
    }

    private static void write(Path configPath, boolean invulnerable, boolean frozen, boolean sound) throws IOException {
        Files.createDirectories(configPath.getParent());
        JsonObject json = new JsonObject();
        json.addProperty(KEY_DEFAULT_INVULNERABLE, invulnerable);
        json.addProperty(KEY_DEFAULT_FROZEN, frozen);
        json.addProperty(KEY_DEFAULT_SOUND, sound);
        Files.writeString(configPath, GSON.toJson(json), StandardCharsets.UTF_8);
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
            } catch (IOException ignored) {
                return legacyPath;
            }
        }

        return newPath;
    }

    public static boolean defaultInvulnerable() {
        return defaultInvulnerable;
    }

    public static boolean defaultFrozen() {
        return defaultFrozen;
    }

    public static boolean defaultSound() {
        return defaultSound;
    }
}
