package eu.pankraz01.villagertradings.commands;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.BoolArgumentType;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.suggestion.Suggestions;
import com.mojang.brigadier.suggestion.SuggestionsBuilder;

import eu.pankraz01.villagertradings.api.trade.TradeRecipe;
import eu.pankraz01.villagertradings.api.trade.TradeStorage;
import eu.pankraz01.villagertradings.config.TranslationConfig;
import eu.pankraz01.villagertradings.config.VillagerConfigExporter;
import eu.pankraz01.villagertradings.config.VillagerSettingsConfig;
import net.minecraft.commands.CommandBuildContext;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.EntityAnchorArgument;
import net.minecraft.commands.arguments.item.ItemArgument;
import net.minecraft.commands.arguments.item.ItemInput;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponentPredicate;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.entity.npc.VillagerProfession;
import net.minecraft.world.entity.npc.VillagerType;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.trading.ItemCost;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.item.trading.MerchantOffers;
import net.minecraft.world.level.Level;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

/**
 * Registers /villager commands for custom trade villagers.
 */
public final class VillagerCommand {
    private static final int LIST_PAGE_SIZE = 6;
    private static final String PERMISSION_NODE = "villager_tradings.command.villager";
    private static final int DEFAULT_PERMISSION_LEVEL = 3;

    private enum Setting {
        INVULNERABLE,
        FROZEN,
        SOUND
    }

    private VillagerCommand() {}

    private static boolean hasVillagerPermission(CommandSourceStack source) {
        if (!(source.getEntity() instanceof ServerPlayer)) return false;
        return source.hasPermission(DEFAULT_PERMISSION_LEVEL)
            || checkFabricPermissions(source);
    }

    private static boolean checkFabricPermissions(CommandSourceStack source) {
        // Optional Fabric Permissions API (v0 or v1) without a hard dependency.
        try {
            Class<?> permissions = Class.forName("me.lucko.fabric.api.permissions.v0.Permissions");
            Method check = permissions.getMethod("check", CommandSourceStack.class, String.class, int.class);
            Object result = check.invoke(null, source, PERMISSION_NODE, DEFAULT_PERMISSION_LEVEL);
            if (Boolean.TRUE.equals(result)) return true;
        } catch (Exception ignored) {}

        try {
            Class<?> permissions = Class.forName("net.fabricmc.fabric.api.permission.v1.Permissions");
            Method check = permissions.getMethod("check", CommandSourceStack.class, String.class, int.class);
            Object result = check.invoke(null, source, PERMISSION_NODE, DEFAULT_PERMISSION_LEVEL);
            return Boolean.TRUE.equals(result);
        } catch (Exception ignored) {}

        return false;
    }
    public static void register(CommandDispatcher<CommandSourceStack> dispatcher, CommandBuildContext registryAccess, Commands.CommandSelection selection) {
        dispatcher.register(
            Commands.literal("villager")
                .requires(VillagerCommand::hasVillagerPermission)
                .then(Commands.literal("spawn")
                    .then(Commands.argument("name", StringArgumentType.string())
                        .then(Commands.argument("outcome_item", ItemArgument.item(registryAccess))
                            .then(Commands.argument("required_items", StringArgumentType.greedyString())
                                .suggests((ctx, builder) -> SharedSuggestionProvider.suggest(
                                    buildRequirementSuggestions(builder), builder))
                                .executes(ctx -> spawnCustomVillager(
                                    ctx,
                                    StringArgumentType.getString(ctx, "name"),
                                    ItemArgument.getItem(ctx, "outcome_item"),
                                    StringArgumentType.getString(ctx, "required_items")))
                            )
                        )
                    )
                )
                .then(Commands.literal("delete")
                    .then(Commands.argument("name", StringArgumentType.greedyString())
                        .suggests(VillagerCommand::suggestVillagerNames)
                        .executes(ctx -> deleteVillager(ctx, StringArgumentType.getString(ctx, "name")))
                    )
                )
                .then(Commands.literal("find")
                    .then(Commands.argument("name", StringArgumentType.greedyString())
                        .suggests(VillagerCommand::suggestVillagerNames)
                        .executes(ctx -> findVillager(ctx, StringArgumentType.getString(ctx, "name")))
                    )
                )
                .then(Commands.literal("lookatme")
                    .then(Commands.argument("villager", StringArgumentType.greedyString())
                        .suggests(VillagerCommand::suggestVillagerNames)
                        .executes(ctx -> lookAtMe(ctx, StringArgumentType.getString(ctx, "villager"), false))
                        .then(Commands.literal("auto")
                            .executes(ctx -> lookAtMe(ctx, StringArgumentType.getString(ctx, "villager"), true))
                        )
                    )
                )
                .then(Commands.literal("list")
                    .executes(ctx -> listVillagers(ctx, 1))
                    .then(Commands.argument("page", IntegerArgumentType.integer(1))
                        .executes(ctx -> listVillagers(ctx, IntegerArgumentType.getInteger(ctx, "page")))
                    )
                )
                .then(Commands.literal("settings")
                    .then(Commands.literal("invulnerable")
                        .then(Commands.argument("value", BoolArgumentType.bool())
                            .executes(ctx -> updateSetting(ctx, Setting.INVULNERABLE, BoolArgumentType.getBool(ctx, "value"), null))
                            .then(Commands.argument("villager", StringArgumentType.greedyString())
                                .suggests(VillagerCommand::suggestVillagerNames)
                                .executes(ctx -> updateSetting(ctx, Setting.INVULNERABLE, BoolArgumentType.getBool(ctx, "value"), StringArgumentType.getString(ctx, "villager")))
                            )
                        )
                    )
                    .then(Commands.literal("freeze")
                        .then(Commands.argument("value", BoolArgumentType.bool())
                            .executes(ctx -> updateSetting(ctx, Setting.FROZEN, BoolArgumentType.getBool(ctx, "value"), null))
                            .then(Commands.argument("villager", StringArgumentType.greedyString())
                                .suggests(VillagerCommand::suggestVillagerNames)
                                .executes(ctx -> updateSetting(ctx, Setting.FROZEN, BoolArgumentType.getBool(ctx, "value"), StringArgumentType.getString(ctx, "villager")))
                            )
                        )
                    )
                    .then(Commands.literal("sound")
                        .then(Commands.argument("value", BoolArgumentType.bool())
                            .executes(ctx -> updateSetting(ctx, Setting.SOUND, BoolArgumentType.getBool(ctx, "value"), null))
                            .then(Commands.argument("villager", StringArgumentType.greedyString())
                                .suggests(VillagerCommand::suggestVillagerNames)
                                .executes(ctx -> updateSetting(ctx, Setting.SOUND, BoolArgumentType.getBool(ctx, "value"), StringArgumentType.getString(ctx, "villager")))
                            )
                        )
                    )
                )
        );
    }

    private static int spawnCustomVillager(CommandContext<CommandSourceStack> context, String name, ItemInput resultInput, String rawRequirements) throws CommandSyntaxException {
        CommandSourceStack source = context.getSource();
        ServerPlayer player = source.getPlayerOrException();
        String trimmedName = name.trim();
        if (trimmedName.isEmpty()) {
            source.sendFailure(TranslationConfig.component("villager.name_required"));
            return 0;
        }

        ServerLevel level = player.serverLevel();
        VillagerDataStorage villagerData = VillagerDataStorage.get(level);
        if (villagerData.findByName(trimmedName).isPresent()) {
            source.sendFailure(TranslationConfig.component("villager.name_exists"));
            return 0;
        }

        List<ItemStack> costs = parseRequirements(rawRequirements, source);
        if (costs == null) {
            return 0;
        }
        if (costs.isEmpty()) {
            source.sendFailure(TranslationConfig.component("villager.requirements_missing"));
            return 0;
        }

        ItemStack result = resultInput.createItemStack(1, false);
        if (result.isEmpty()) {
            source.sendFailure(TranslationConfig.component("villager.invalid_result"));
            return 0;
        }

        Villager villager = EntityType.VILLAGER.create(level);
        if (villager == null) {
            source.sendFailure(TranslationConfig.component("villager.spawn_failed"));
            return 0;
        }

        villager.setVillagerData(
            villager.getVillagerData()
                .setProfession(VillagerProfession.NONE)
                .setType(VillagerType.PLAINS)
                .setLevel(1)
        );
        villager.setPersistenceRequired();
        villager.moveTo(player.getX(), player.getY(), player.getZ(), player.getYRot(), player.getXRot());
        villager.setCustomName(Component.literal(trimmedName));
        villager.setCustomNameVisible(true);
        villager.setInvulnerable(villagerData.defaultInvulnerable());
        villager.setNoAi(villagerData.defaultFrozen());
        villager.setNoGravity(villagerData.defaultFrozen());
        villager.setSilent(true); // silence vanilla sounds; custom sounds handled in VillagerSoundManager

        MerchantOffers offers = new MerchantOffers();
        if (!costs.isEmpty()) {
            ItemCost primary = toCost(costs.getFirst());
            Optional<ItemCost> secondary = costs.size() > 1 ? Optional.of(toCost(costs.get(1))) : Optional.empty();
            offers.add(new MerchantOffer(primary, secondary, result.copy(), 0, 9999, 0, 0.0F, 0));
        }
        villager.setOffers(offers);

        // Persist multi-input recipe for custom UI handling on interaction.
        TradeStorage.get(level).put(villager.getUUID(), new TradeRecipe(List.copyOf(costs), result.copy()));

        level.addFreshEntity(villager);
        villagerData.track(villager);
        source.sendSuccess(() -> TranslationConfig.component("villager.spawn_success"), true);
        VillagerConfigExporter.exportAll(player.server);
        return 1;
    }

    private static Iterable<String> buildRequirementSuggestions(SuggestionsBuilder builder) {
        String remaining = builder.getRemaining();
        int lastSpace = remaining.lastIndexOf(' ');
        String prefix = lastSpace >= 0 ? remaining.substring(0, lastSpace + 1) : "";
        return BuiltInRegistries.ITEM.keySet().stream()
            .map(id -> prefix + id.toString() + ":1")
            .toList();
    }

    private static List<ItemStack> parseRequirements(String raw, CommandSourceStack source) {
        String trimmed = raw.trim();
        if (trimmed.isEmpty()) {
            source.sendFailure(TranslationConfig.component("villager.requirements_missing"));
            return null;
        }

        String[] tokens = trimmed.split("\\s+");
        List<ItemStack> result = new ArrayList<>();
        for (String token : tokens) {
            int lastColon = token.lastIndexOf(':');
            if (lastColon <= 0 || lastColon >= token.length() - 1) {
                source.sendFailure(TranslationConfig.component("villager.invalid_required_format", token));
                return null;
            }

            String idPart = token.substring(0, lastColon);
            String countPart = token.substring(lastColon + 1);

            ResourceLocation id = ResourceLocation.tryParse(idPart.toLowerCase(Locale.ROOT));
            if (id == null) {
                source.sendFailure(TranslationConfig.component("villager.invalid_item_id", idPart));
                return null;
            }

            int count;
            try {
                count = Integer.parseInt(countPart);
            } catch (NumberFormatException exception) {
                source.sendFailure(TranslationConfig.component("villager.invalid_required_count", token));
                return null;
            }
            if (count <= 0) {
                source.sendFailure(TranslationConfig.component("villager.required_count_positive", token));
                return null;
            }

            Item item = BuiltInRegistries.ITEM.getOptional(id).orElse(null);
            if (item == null || item == Items.AIR) {
                source.sendFailure(TranslationConfig.component("villager.item_not_found", id));
                return null;
            }

            result.add(new ItemStack(item, count));
        }

        return result;
    }

    private static ItemCost toCost(ItemStack stack) {
        return new ItemCost(stack.getItemHolder(), stack.getCount(), DataComponentPredicate.EMPTY, stack);
    }

    private static int deleteVillager(CommandContext<CommandSourceStack> context, String villagerName) throws CommandSyntaxException {
        ServerPlayer player = context.getSource().getPlayerOrException();
        VillagerDataStorage storage = VillagerDataStorage.get(player.serverLevel());
        Optional<VillagerDataStorage.TrackedVillager> trackedOpt = storage.findByName(villagerName);
        if (trackedOpt.isEmpty()) {
            context.getSource().sendFailure(TranslationConfig.component("villager.not_found"));
            return 0;
        }

        VillagerDataStorage.TrackedVillager tracked = trackedOpt.get();
        boolean removedEntity = false;
        for (ServerLevel level : player.server.getAllLevels()) {
            TradeStorage.get(level).remove(tracked.id());
            if (removedEntity) continue;

            Villager villager = findVillager(level, tracked);
            if (villager != null) {
                villager.remove(Entity.RemovalReason.KILLED);
                removedEntity = true;
            }
        }

        storage.remove(tracked.id());
        if (removedEntity) {
            context.getSource().sendSuccess(() -> TranslationConfig.component("villager.removed", tracked.name()), true);
        } else {
            context.getSource().sendSuccess(() -> TranslationConfig.component("villager.data_removed", tracked.name()), true);
        }
        VillagerConfigExporter.exportAll(player.server);
        return 1;
    }

    private static int findVillager(CommandContext<CommandSourceStack> context, String villagerName) throws CommandSyntaxException {
        ServerPlayer player = context.getSource().getPlayerOrException();
        VillagerDataStorage storage = VillagerDataStorage.get(player.serverLevel());
        Optional<VillagerDataStorage.TrackedVillager> trackedOpt = storage.findByName(villagerName);
        if (trackedOpt.isEmpty()) {
            context.getSource().sendFailure(TranslationConfig.component("villager.not_found"));
            return 0;
        }

        VillagerDataStorage.TrackedVillager tracked = trackedOpt.get();
        VillagerDataStorage.TrackedVillager resolvedTracked = tracked;
        ServerLevel level = resolveLevel(player, tracked.dimension());
        if (level != null) {
            Villager villager = findVillager(level, tracked);
            if (villager != null) {
                resolvedTracked = storage.track(villager);
            }
        }

        VillagerDataStorage.TrackedVillager finalTracked = resolvedTracked;
        Component coords = buildTeleportComponent(player, finalTracked);
        MutableComponent message = TranslationConfig.component("villager.location_prefix", finalTracked.name());
        message.append(coords);
        context.getSource().sendSuccess(() -> message, false);
        return 1;
    }

    private static int lookAtMe(CommandContext<CommandSourceStack> context, String villagerName, boolean auto) throws CommandSyntaxException {
        ServerPlayer player = context.getSource().getPlayerOrException();
        VillagerDataStorage storage = VillagerDataStorage.get(player.serverLevel());
        Optional<VillagerDataStorage.TrackedVillager> trackedOpt = storage.findByName(villagerName);
        if (trackedOpt.isEmpty()) {
            context.getSource().sendFailure(TranslationConfig.component("villager.not_found"));
            return 0;
        }

        VillagerDataStorage.TrackedVillager tracked = trackedOpt.get();
        ServerLevel level = resolveLevel(player, tracked.dimension());
        if (level == null) {
            context.getSource().sendFailure(TranslationConfig.component("villager.dimension_not_loaded"));
            return 0;
        }

        Villager villager = findVillager(level, tracked);
        if (villager == null) {
            context.getSource().sendFailure(TranslationConfig.component("villager.not_loaded"));
            return 0;
        }

        villager.lookAt(EntityAnchorArgument.Anchor.EYES, player.position());

        boolean previousAuto = tracked.lookAtNearest();
        VillagerDataStorage.TrackedVillager updated = storage
            .setLookAtNearest(tracked.id(), auto)
            .orElse(tracked);

        String key;
        if (auto) {
            key = "villager.look_auto_enabled";
        } else if (previousAuto) {
            key = "villager.look_auto_disabled";
        } else {
            key = "villager.look_set";
        }

        context.getSource().sendSuccess(() -> TranslationConfig.component(key, updated.name()), true);
        return 1;
    }

    private static int listVillagers(CommandContext<CommandSourceStack> context, int page) throws CommandSyntaxException {
        ServerPlayer player = context.getSource().getPlayerOrException();
        VillagerDataStorage storage = VillagerDataStorage.get(player.serverLevel());
        List<VillagerDataStorage.TrackedVillager> villagers = new ArrayList<>(storage.list());

        if (villagers.isEmpty()) {
            context.getSource().sendSuccess(() -> TranslationConfig.component("villager.none"), false);
            return 1;
        }

        int totalPages = Math.max(1, (int) Math.ceil(villagers.size() / (double) LIST_PAGE_SIZE));
        if (page > totalPages) {
            context.getSource().sendFailure(TranslationConfig.component("villager.page_missing", page, totalPages));
            return 0;
        }

        int start = (page - 1) * LIST_PAGE_SIZE;
        int end = Math.min(start + LIST_PAGE_SIZE, villagers.size());

        context.getSource().sendSuccess(() -> TranslationConfig.component("villager.list_header"), false);
        for (int i = start; i < end; i++) {
            VillagerDataStorage.TrackedVillager tracked = villagers.get(i);
            VillagerDataStorage.TrackedVillager resolvedTracked = tracked;
            ServerLevel level = resolveLevel(player, tracked.dimension());
            if (level != null) {
                Villager villager = findVillager(level, tracked);
                if (villager != null) {
                    resolvedTracked = storage.track(villager);
                }
            }

            VillagerDataStorage.TrackedVillager finalTracked = resolvedTracked;
            String coords = formatCoords(finalTracked);
            String selling = findRecipe(player, finalTracked).map(recipe ->
                BuiltInRegistries.ITEM.getKey(recipe.result().getItem()).toString()
            ).orElse(TranslationConfig.text("villager.unknown_item"));

            context.getSource().sendSuccess(() -> TranslationConfig.component(
                "villager.list_line", finalTracked.name(), coords, selling), false);
        }
        context.getSource().sendSuccess(() -> TranslationConfig.component("villager.list_footer", page, totalPages), false);
        return 1;
    }

    private static int updateSetting(CommandContext<CommandSourceStack> context, Setting setting, boolean value, String villagerName) throws CommandSyntaxException {
        ServerPlayer player = context.getSource().getPlayerOrException();
        VillagerDataStorage storage = VillagerDataStorage.get(player.serverLevel());

        if (villagerName == null) {
            if (setting == Setting.INVULNERABLE) {
                storage.setDefaultInvulnerable(value);
                VillagerSettingsConfig.updateDefaults(value, VillagerSettingsConfig.defaultFrozen(), VillagerSettingsConfig.defaultSound());
                context.getSource().sendSuccess(() -> TranslationConfig.component("villager.default_invulnerable_set", value), true);
            } else if (setting == Setting.FROZEN) {
                storage.setDefaultFrozen(value);
                VillagerSettingsConfig.updateDefaults(VillagerSettingsConfig.defaultInvulnerable(), value, VillagerSettingsConfig.defaultSound());
                context.getSource().sendSuccess(() -> TranslationConfig.component("villager.default_freeze_set", value), true);
            } else {
                storage.setDefaultSound(value);
                VillagerSettingsConfig.updateDefaults(VillagerSettingsConfig.defaultInvulnerable(), VillagerSettingsConfig.defaultFrozen(), value);
                context.getSource().sendSuccess(() -> TranslationConfig.component("villager.default_sound_set", value), true);
            }
            return 1;
        }

        Optional<VillagerDataStorage.TrackedVillager> trackedOpt = storage.findByName(villagerName);
        if (trackedOpt.isEmpty()) {
            context.getSource().sendFailure(TranslationConfig.component("villager.not_found"));
            return 0;
        }

        VillagerDataStorage.TrackedVillager tracked = trackedOpt.get();
        ServerLevel level = resolveLevel(player, tracked.dimension());
        if (level == null) {
            context.getSource().sendFailure(TranslationConfig.component("villager.dimension_not_loaded"));
            return 0;
        }

        Villager villager = findVillager(level, tracked);
        if (villager == null) {
            context.getSource().sendFailure(TranslationConfig.component("villager.not_loaded"));
            return 0;
        }

        if (setting == Setting.INVULNERABLE) {
            villager.setInvulnerable(value);
        } else if (setting == Setting.FROZEN) {
            villager.setNoAi(value);
            villager.setNoGravity(value);
        } else {
            villager.setSilent(true);
            storage.setSoundEnabled(tracked.id(), value);
        }
        storage.track(villager);
        context.getSource().sendSuccess(() -> TranslationConfig.component("villager.updated", tracked.name()), true);
        return 1;
    }

    private static CompletableFuture<Suggestions> suggestVillagerNames(CommandContext<CommandSourceStack> context, SuggestionsBuilder builder) {
        Entity entity = context.getSource().getEntity();
        if (entity instanceof ServerPlayer player) {
            VillagerDataStorage storage = VillagerDataStorage.get(player.serverLevel());
            return SharedSuggestionProvider.suggest(storage.listNames(), builder);
        }
        return builder.buildFuture();
    }

    private static Optional<TradeRecipe> findRecipe(ServerPlayer player, VillagerDataStorage.TrackedVillager tracked) {
        ServerLevel level = resolveLevel(player, tracked.dimension());
        if (level != null) {
            Optional<TradeRecipe> recipe = TradeStorage.get(level).get(tracked.id());
            if (recipe.isPresent()) {
                return recipe;
            }
        }

        for (ServerLevel other : player.server.getAllLevels()) {
            Optional<TradeRecipe> recipe = TradeStorage.get(other).get(tracked.id());
            if (recipe.isPresent()) {
                return recipe;
            }
        }
        return Optional.empty();
    }

    private static Villager findVillager(ServerLevel level, VillagerDataStorage.TrackedVillager tracked) {
        Villager villager = getVillager(level, tracked.id());
        if (villager != null) return villager;

        BlockPos pos = BlockPos.containing(tracked.x(), tracked.y(), tracked.z());
        level.getChunk(pos.getX() >> 4, pos.getZ() >> 4);
        return getVillager(level, tracked.id());
    }

    private static Villager getVillager(ServerLevel level, UUID id) {
        Entity entity = level.getEntity(id);
        return entity instanceof Villager villager ? villager : null;
    }

    private static ServerLevel resolveLevel(ServerPlayer player, ResourceKey<Level> key) {
        return player.server.getLevel(key);
    }

    private static Component buildTeleportComponent(ServerPlayer player, VillagerDataStorage.TrackedVillager tracked) {
        BlockPos pos = BlockPos.containing(tracked.x(), tracked.y(), tracked.z());
        String command = "/tp " + player.getName().getString() + " " + pos.getX() + " " + pos.getY() + " " + pos.getZ();
        MutableComponent coords = Component.literal(pos.getX() + " / " + pos.getY() + " / " + pos.getZ());
        Component dimension = Component.literal(" (" + tracked.dimension().location() + ")");
        coords.append(dimension);
        Style style = Style.EMPTY
            .withClickEvent(new ClickEvent(ClickEvent.Action.SUGGEST_COMMAND, command))
            .withHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT, TranslationConfig.component("villager.teleport_hover")));
        return coords.setStyle(style);
    }

    private static String formatCoords(VillagerDataStorage.TrackedVillager tracked) {
        BlockPos pos = BlockPos.containing(tracked.x(), tracked.y(), tracked.z());
        return pos.getX() + " / " + pos.getY() + " / " + pos.getZ();
    }
}
