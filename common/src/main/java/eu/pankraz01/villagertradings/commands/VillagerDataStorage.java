package eu.pankraz01.villagertradings.commands;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.datafix.DataFixTypes;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.network.chat.Component;

import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import eu.pankraz01.villagertradings.config.VillagerSettingsConfig;

/**
 * Stores persistent villager metadata and default settings for new spawns.
 */
public final class VillagerDataStorage extends SavedData {
    private static final String STORAGE_ID = "villager_tradings_villagers";
    private static final String KEY_ENTRIES = "villagers";
    private static final String KEY_DEFAULT_INVULNERABLE = "defaultInvulnerable";
    private static final String KEY_DEFAULT_FROZEN = "defaultFrozen";
    private static final String KEY_DEFAULT_SOUND = "defaultSound";
    private static final String KEY_UUID = "id";
    private static final String KEY_NAME = "name";
    private static final String KEY_DIMENSION = "dimension";
    private static final String KEY_X = "x";
    private static final String KEY_Y = "y";
    private static final String KEY_Z = "z";
    private static final String KEY_LOOK_AUTO = "lookAtNearest";
    private static final String KEY_SOUND = "soundEnabled";

    private boolean defaultInvulnerable;
    private boolean defaultFrozen;
    private boolean defaultSound;
    private final Map<UUID, TrackedVillager> villagers = new HashMap<>();

    public static SavedData.Factory<VillagerDataStorage> factory() {
        return new SavedData.Factory<>(
            () -> new VillagerDataStorage(
                VillagerSettingsConfig.defaultInvulnerable(),
                VillagerSettingsConfig.defaultFrozen(),
                VillagerSettingsConfig.defaultSound()
            ),
            VillagerDataStorage::load,
            (DataFixTypes) null
        );
    }

    public static VillagerDataStorage get(ServerLevel level) {
        ServerLevel overworld = level.getServer().overworld();
        if (overworld == null) {
            throw new IllegalStateException("Overworld is not available for villager data storage.");
        }
        return overworld.getDataStorage().computeIfAbsent(factory(), STORAGE_ID);
    }

    public static VillagerDataStorage load(CompoundTag tag, HolderLookup.Provider lookup) {
        VillagerDataStorage storage = new VillagerDataStorage(false, false, true);
        storage.defaultInvulnerable = tag.getBoolean(KEY_DEFAULT_INVULNERABLE);
        storage.defaultFrozen = tag.getBoolean(KEY_DEFAULT_FROZEN);
        storage.defaultSound = tag.contains(KEY_DEFAULT_SOUND) ? tag.getBoolean(KEY_DEFAULT_SOUND) : true;

        if (tag.contains(KEY_ENTRIES, Tag.TAG_LIST)) {
            ListTag entries = tag.getList(KEY_ENTRIES, Tag.TAG_COMPOUND);
            for (Tag element : entries) {
                if (!(element instanceof CompoundTag entry)) continue;
                if (!entry.hasUUID(KEY_UUID)) continue;

                UUID id = entry.getUUID(KEY_UUID);
                String name = entry.getString(KEY_NAME);
                ResourceLocation dimensionId = ResourceLocation.tryParse(entry.getString(KEY_DIMENSION));
                if (dimensionId == null) continue;

                ResourceKey<Level> dimension = ResourceKey.create(Registries.DIMENSION, dimensionId);
                double x = entry.getDouble(KEY_X);
                double y = entry.getDouble(KEY_Y);
                double z = entry.getDouble(KEY_Z);
                boolean lookAtNearest = entry.contains(KEY_LOOK_AUTO) && entry.getBoolean(KEY_LOOK_AUTO);
                boolean soundEnabled = !entry.contains(KEY_SOUND) || entry.getBoolean(KEY_SOUND);

                storage.villagers.put(id, new TrackedVillager(id, name, dimension, x, y, z, lookAtNearest, soundEnabled));
            }
        }
        return storage;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider lookup) {
        tag.putBoolean(KEY_DEFAULT_INVULNERABLE, defaultInvulnerable);
        tag.putBoolean(KEY_DEFAULT_FROZEN, defaultFrozen);
        tag.putBoolean(KEY_DEFAULT_SOUND, defaultSound);

        ListTag entries = new ListTag();
        for (TrackedVillager villager : villagers.values()) {
            CompoundTag entry = new CompoundTag();
            entry.putUUID(KEY_UUID, villager.id());
            entry.putString(KEY_NAME, villager.name());
            entry.putString(KEY_DIMENSION, villager.dimension().location().toString());
            entry.putDouble(KEY_X, villager.x());
            entry.putDouble(KEY_Y, villager.y());
            entry.putDouble(KEY_Z, villager.z());
            entry.putBoolean(KEY_LOOK_AUTO, villager.lookAtNearest());
            entry.putBoolean(KEY_SOUND, villager.soundEnabled());
            entries.add(entry);
        }
        tag.put(KEY_ENTRIES, entries);
        return tag;
    }

    private VillagerDataStorage(boolean defaultInvulnerable, boolean defaultFrozen, boolean defaultSound) {
        this.defaultInvulnerable = defaultInvulnerable;
        this.defaultFrozen = defaultFrozen;
        this.defaultSound = defaultSound;
    }

    public boolean defaultInvulnerable() {
        return defaultInvulnerable;
    }

    public boolean defaultFrozen() {
        return defaultFrozen;
    }

    public boolean defaultSound() {
        return defaultSound;
    }

    public void setDefaultInvulnerable(boolean value) {
        if (defaultInvulnerable != value) {
            defaultInvulnerable = value;
            setDirty();
        }
    }

    public void setDefaultFrozen(boolean value) {
        if (defaultFrozen != value) {
            defaultFrozen = value;
            setDirty();
        }
    }

    public void setDefaultSound(boolean value) {
        if (defaultSound != value) {
            defaultSound = value;
            setDirty();
        }
    }

    public TrackedVillager track(Villager villager) {
        String name = resolveVillagerName(villager);
        TrackedVillager existing = villagers.get(villager.getUUID());
        boolean lookAtNearest = existing != null && existing.lookAtNearest();
        boolean soundEnabled = existing != null ? existing.soundEnabled() : defaultSound;
        TrackedVillager tracked = new TrackedVillager(
            villager.getUUID(),
            name,
            villager.level().dimension(),
            villager.getX(),
            villager.getY(),
            villager.getZ(),
            lookAtNearest,
            soundEnabled
        );
        villagers.put(tracked.id(), tracked);
        setDirty();
        return tracked;
    }

    public void remove(UUID id) {
        if (villagers.remove(id) != null) {
            setDirty();
        }
    }

    public Optional<TrackedVillager> findByName(String rawName) {
        String name = rawName.trim().toLowerCase(Locale.ROOT);
        if (name.isEmpty()) return Optional.empty();

        return villagers.values().stream()
            .filter(v -> v.name().toLowerCase(Locale.ROOT).equals(name))
            .findFirst();
    }

    public Optional<TrackedVillager> find(UUID id) {
        return Optional.ofNullable(villagers.get(id));
    }

    public List<TrackedVillager> list() {
        return villagers.values().stream()
            .sorted(Comparator.comparing(TrackedVillager::name, String.CASE_INSENSITIVE_ORDER))
            .toList();
    }

    public List<String> listNames() {
        return villagers.values().stream()
            .map(TrackedVillager::name)
            .sorted(String.CASE_INSENSITIVE_ORDER)
            .toList();
    }

    public void updatePosition(UUID id, ResourceKey<Level> dimension, BlockPos pos) {
        TrackedVillager existing = villagers.get(id);
        if (existing == null) return;

        TrackedVillager updated = new TrackedVillager(
            id,
            existing.name(),
            dimension,
            pos.getX() + 0.5D,
            pos.getY(),
            pos.getZ() + 0.5D,
            existing.lookAtNearest(),
            existing.soundEnabled()
        );
        villagers.put(id, updated);
        setDirty();
    }

    public void updateName(Villager villager) {
        TrackedVillager existing = villagers.get(villager.getUUID());
        if (existing == null) return;

        String name = resolveVillagerName(villager);
        villagers.put(existing.id(), new TrackedVillager(
            existing.id(), name, existing.dimension(), existing.x(), existing.y(), existing.z(), existing.lookAtNearest(), existing.soundEnabled()));
        setDirty();
    }

    public Optional<TrackedVillager> setLookAtNearest(UUID id, boolean value) {
        TrackedVillager existing = villagers.get(id);
        if (existing == null) return Optional.empty();
        if (existing.lookAtNearest() == value) return Optional.of(existing);

        TrackedVillager updated = new TrackedVillager(
            existing.id(),
            existing.name(),
            existing.dimension(),
            existing.x(),
            existing.y(),
            existing.z(),
            value,
            existing.soundEnabled()
        );
        villagers.put(id, updated);
        setDirty();
        return Optional.of(updated);
    }

    public Optional<TrackedVillager> setSoundEnabled(UUID id, boolean value) {
        TrackedVillager existing = villagers.get(id);
        if (existing == null) return Optional.empty();
        if (existing.soundEnabled() == value) return Optional.of(existing);

        TrackedVillager updated = new TrackedVillager(
            existing.id(),
            existing.name(),
            existing.dimension(),
            existing.x(),
            existing.y(),
            existing.z(),
            existing.lookAtNearest(),
            value
        );
        villagers.put(id, updated);
        setDirty();
        return Optional.of(updated);
    }

    private static String resolveVillagerName(Villager villager) {
        Component displayName = villager.getCustomName() != null ? villager.getCustomName() : villager.getName();
        return displayName.getString().trim();
    }

    public record TrackedVillager(UUID id, String name, ResourceKey<Level> dimension, double x, double y, double z, boolean lookAtNearest, boolean soundEnabled) {}
}
