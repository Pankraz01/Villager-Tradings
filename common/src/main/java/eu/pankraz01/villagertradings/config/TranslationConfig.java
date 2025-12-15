package eu.pankraz01.villagertradings.config;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import dev.architectury.platform.Platform;
import eu.pankraz01.villagertradings.VillagerTradings;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;

import java.io.IOException;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.text.MessageFormat;
import java.util.HashMap;
import java.util.Map;

/**
 * Loads translation strings from a JSON config so server owners can adjust wording.
 */
public final class TranslationConfig {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final Map<String, String> DEFAULTS = Map.ofEntries(
        Map.entry("hint.client_mod_required", "Hinweis: Handels-Villager erfordern die VillagerTradings Client-Mod. https://modrinth.com/mod/villager-trade"),
        Map.entry("trade.none", "Kein Trade vorhanden."),
        Map.entry("trade.villager_missing", "Villager nicht gefunden."),
        Map.entry("trade.too_far", "Du bist zu weit entfernt."),
        Map.entry("trade.missing_items", "Nicht genug Items fuer den Trade."),
        Map.entry("trade.completed", "Trade abgeschlossen."),
        Map.entry("screen.title", "Custom Trade"),
        Map.entry("screen.trade_button", "Handeln"),
        Map.entry("screen.required_label", "Benoetigt"),
        Map.entry("screen.result_label", "Ergebnis"),
        Map.entry("screen.flow_label", "Handel"),
        Map.entry("villager.name_required", "Bitte einen Namen fuer den Villager angeben."),
        Map.entry("villager.name_exists", "Ein Villager mit diesem Namen existiert bereits."),
        Map.entry("villager.requirements_missing", "Bitte mindestens ein Required Item im Format <item>:<anzahl> angeben."),
        Map.entry("villager.invalid_result", "Ungueltiges Ergebnis-Item."),
        Map.entry("villager.spawn_failed", "Villager konnte nicht erzeugt werden."),
        Map.entry("villager.spawn_success", "Custom Villager mit Rezept gespawnt."),
        Map.entry("villager.invalid_required_format", "Ungueltiges Required Item ''{0}''. Erwartetes Format: <namespace:item>:<anzahl>."),
        Map.entry("villager.invalid_item_id", "Ungueltige Item-ID: {0}"),
        Map.entry("villager.invalid_required_count", "Ungueltige Anzahl fuer ''{0}''."),
        Map.entry("villager.required_count_positive", "Anzahl muss groesser als 0 sein fuer ''{0}''."),
        Map.entry("villager.item_not_found", "Item nicht gefunden: {0}"),
        Map.entry("villager.not_found", "Villager nicht gefunden."),
        Map.entry("villager.removed", "Villager ''{0}'' wurde entfernt."),
        Map.entry("villager.data_removed", "Daten fuer ''{0}'' wurden entfernt. Der Villager war nicht geladen."),
        Map.entry("villager.location_prefix", "Villager ''{0}'' befindet sich bei "),
        Map.entry("villager.none", "Keine Villager vorhanden."),
        Map.entry("villager.page_missing", "Seite {0} existiert nicht. Maximal: {1}"),
        Map.entry("villager.list_header", "====== Trading Villager List ======"),
        Map.entry("villager.list_line", "{0} - {1} selling {2}"),
        Map.entry("villager.unknown_item", "unbekannt"),
        Map.entry("villager.list_footer", "====== << {0} / {1} >> ======"),
        Map.entry("villager.default_invulnerable_set", "Standard invulnerable auf {0} gesetzt."),
        Map.entry("villager.default_freeze_set", "Standard freeze auf {0} gesetzt."),
        Map.entry("villager.default_sound_set", "Standard sound auf {0} gesetzt."),
        Map.entry("villager.dimension_not_loaded", "Dimension ist nicht geladen."),
        Map.entry("villager.not_loaded", "Villager ist aktuell nicht geladen."),
        Map.entry("villager.updated", "Villager ''{0}'' aktualisiert."),
        Map.entry("villager.look_set", "Villager ''{0}'' schaut dich jetzt an."),
        Map.entry("villager.look_auto_enabled", "Villager ''{0}'' schaut immer den naechsten Spieler an."),
        Map.entry("villager.look_auto_disabled", "Villager ''{0}'' schaut nicht mehr automatisch; schaut jetzt dich an."),
        Map.entry("villager.teleport_hover", "Klicke fuer /tp")
    );

    private static Map<String, String> translations = DEFAULTS;

    private TranslationConfig() {}

    public static synchronized void load() {
        Path configPath = resolveConfigPath(VillagerTradings.MOD_ID + "-translations.json");

        Map<String, String> merged = new HashMap<>(DEFAULTS);
        try {
            if (Files.notExists(configPath)) {
                writeDefaultConfig(configPath);
            }

            try (Reader reader = Files.newBufferedReader(configPath, StandardCharsets.UTF_8)) {
                JsonObject json = GSON.fromJson(reader, JsonObject.class);
                if (json != null) {
                    for (Map.Entry<String, JsonElement> entry : json.entrySet()) {
                        JsonElement value = entry.getValue();
                        if (value != null && value.isJsonPrimitive()) {
                            merged.put(entry.getKey(), value.getAsString());
                        }
                    }
                }
            }
        } catch (Exception exception) {
            System.err.println("[VillagerTradings] Konnte Uebersetzungs-Config nicht laden: " + exception.getMessage());
        }

        translations = Map.copyOf(merged);
    }

    private static void writeDefaultConfig(Path configPath) throws IOException {
        Files.createDirectories(configPath.getParent());
        JsonObject defaults = new JsonObject();
        DEFAULTS.forEach(defaults::addProperty);
        Files.writeString(configPath, GSON.toJson(defaults), StandardCharsets.UTF_8);
    }

    public static String text(String key) {
        return translations.getOrDefault(key, DEFAULTS.getOrDefault(key, key));
    }

    public static String format(String key, Object... args) {
        try {
            return MessageFormat.format(text(key), args);
        } catch (IllegalArgumentException ignored) {
            return text(key);
        }
    }

    public static MutableComponent component(String key, Object... args) {
        return Component.literal(format(key, args));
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
}
