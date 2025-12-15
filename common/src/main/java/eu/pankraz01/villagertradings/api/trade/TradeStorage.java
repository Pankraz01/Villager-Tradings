package eu.pankraz01.villagertradings.api.trade;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.core.HolderLookup;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.util.datafix.DataFixTypes;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * World-persistent storage for custom villager trade recipes keyed by entity UUID.
 */
public final class TradeStorage extends SavedData {
    private static final String STORAGE_ID = "villager_tradings_trades";
    private static final String KEY_ENTRIES = "entries";
    private static final String KEY_UUID = "uuid";
    private static final String KEY_INPUTS = "inputs";
    private static final String KEY_RESULT = "result";

    private final Map<UUID, TradeRecipe> recipes = new HashMap<>();

    public static SavedData.Factory<TradeStorage> factory() {
        return new SavedData.Factory<>(TradeStorage::new, TradeStorage::load, (DataFixTypes) null);
    }

    public static TradeStorage get(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(factory(), STORAGE_ID);
    }

    public static TradeStorage load(CompoundTag tag, HolderLookup.Provider lookup) {
        TradeStorage storage = new TradeStorage();
        if (tag.contains(KEY_ENTRIES, Tag.TAG_LIST)) {
            ListTag list = tag.getList(KEY_ENTRIES, Tag.TAG_COMPOUND);
            for (Tag element : list) {
                if (!(element instanceof CompoundTag entry)) continue;
                if (!entry.hasUUID(KEY_UUID)) continue;
                UUID id = entry.getUUID(KEY_UUID);

                List<ItemStack> inputs = new ArrayList<>();
                if (entry.contains(KEY_INPUTS, Tag.TAG_LIST)) {
                    ListTag inputTags = entry.getList(KEY_INPUTS, Tag.TAG_COMPOUND);
                    for (Tag inputTag : inputTags) {
                        if (inputTag instanceof CompoundTag compound) {
                            inputs.add(ItemStack.parseOptional(lookup, compound));
                        }
                    }
                }

                ItemStack result = ItemStack.parseOptional(lookup, entry.getCompound(KEY_RESULT));
                if (!inputs.isEmpty() && !result.isEmpty()) {
                    storage.recipes.put(id, new TradeRecipe(inputs, result));
                }
            }
        }
        return storage;
    }

    @Override
    public CompoundTag save(CompoundTag tag, net.minecraft.core.HolderLookup.Provider lookup) {
        ListTag list = new ListTag();
        recipes.entrySet().removeIf(entry -> isInvalid(entry.getValue()));

        recipes.forEach((uuid, recipe) -> {
            CompoundTag entry = new CompoundTag();
            entry.putUUID(KEY_UUID, uuid);
            ListTag inputs = new ListTag();
            for (ItemStack stack : recipe.inputs()) {
                inputs.add(stack.save(lookup, new CompoundTag()));
            }
            entry.put(KEY_INPUTS, inputs);
            entry.put(KEY_RESULT, recipe.result().save(lookup));
            list.add(entry);
        });
        tag.put(KEY_ENTRIES, list);
        return tag;
    }

    public void put(UUID villagerId, TradeRecipe recipe) {
        recipes.put(villagerId, recipe);
        setDirty();
    }

    public void remove(UUID villagerId) {
        if (recipes.remove(villagerId) != null) {
            setDirty();
        }
    }

    public Optional<TradeRecipe> get(UUID villagerId) {
        return Optional.ofNullable(recipes.get(villagerId));
    }

    private static boolean isInvalid(TradeRecipe recipe) {
        if (recipe == null) return true;
        if (recipe.result().isEmpty()) return true;
        if (recipe.inputs() == null || recipe.inputs().isEmpty()) return true;
        for (ItemStack stack : recipe.inputs()) {
            if (stack == null || stack.isEmpty()) {
                return true;
            }
        }
        return false;
    }
}
