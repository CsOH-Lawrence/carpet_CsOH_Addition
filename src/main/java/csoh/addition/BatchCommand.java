package csoh.addition;

import carpet.CarpetSettings;
import carpet.helpers.EntityPlayerActionPack;
import carpet.patches.EntityPlayerMPFake;
import carpet.utils.Messenger;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.DimensionArgument;
import net.minecraft.commands.arguments.GameModeArgument;
import net.minecraft.commands.arguments.coordinates.RotationArgument;
import net.minecraft.commands.arguments.coordinates.Vec3Argument;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.UUIDUtil;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.players.NameAndId;
import net.minecraft.server.players.OldUsersConverter;
import net.minecraft.server.players.PlayerList;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec2;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * All range and shared fake-player logic lives here, deliberately outside the mixin class.
 *
 * <p>Supports both {@code prefix<first>..<last>} (valid unquoted in Brigadier's {@code word()}
 * argument on vanilla clients!) and {@code prefix<first>~<last>} (for quoted/programmatic input),
 * including leading-zero preservation such as {@code bot01..10}.</p>
 */
public final class BatchCommand {
    public static final int MAX_NAME_LENGTH = 16;
    private static final Pattern RANGE = Pattern.compile("^(.+?)([0-9]+)(?:\\.\\.|~)([0-9]+)$");

    private BatchCommand() { }

    public static int maxBatchSize() {
        return Math.max(1, Math.min(500, CsOHSettings.csohMaxBatchSize));
    }

    /**
     * Expands {@code prefix<first>..<last>} or {@code prefix<first>~<last>}.
     *
     * @return {@code null} when the argument is not a range at all (Carpet handles it normally),
     *         otherwise the expanded list (empty if invalid, with error already sent).
     */
    public static List<String> names(CommandContext<CommandSourceStack> context) {
        String target = StringArgumentType.getString(context, "player");
        Matcher matcher = RANGE.matcher(target);
        if (!matcher.matches()) {
            if (target.indexOf('~') >= 0 || target.contains("..")) {
                Messenger.m(context.getSource(),
                        "r Invalid range. Use /player <prefix><first>..<last> <action>, e.g. /player sl1..10 spawn");
                return List.of();
            }
            return null;
        }

        String prefix = matcher.group(1);
        String firstStr = matcher.group(2);
        String lastStr = matcher.group(3);
        long first;
        long last;
        try {
            first = Long.parseLong(firstStr);
            last = Long.parseLong(lastStr);
        } catch (NumberFormatException ignored) {
            Messenger.m(context.getSource(), "r Invalid player range");
            return List.of();
        }
        int limit = maxBatchSize();
        if (first > last || last - first + 1 > limit) {
            Messenger.m(context.getSource(), "r Range must ascend and contain at most " + limit + " players");
            return List.of();
        }

        int padWidth = firstStr.startsWith("0") && firstStr.length() > 1 ? firstStr.length() : 0;
        int maxDigits = Math.max(padWidth, String.valueOf(last).length());
        if (prefix.length() + maxDigits > MAX_NAME_LENGTH) {
            Messenger.m(context.getSource(), "r Prefix too long: names would exceed the "
                    + MAX_NAME_LENGTH + " character limit");
            return List.of();
        }

        List<String> names = new ArrayList<>((int) (last - first + 1));
        for (long index = first; index <= last; index++) {
            String num = padWidth > 0
                    ? String.format(Locale.ROOT, "%0" + padWidth + "d", index)
                    : Long.toString(index);
            names.add(prefix + num);
        }
        return names;
    }

    public static int spawnRange(CommandContext<CommandSourceStack> context, List<String> names) {
        if (names.isEmpty()) {
            return 0;
        }
        return spawnWithStep(context, names, Vec3.ZERO, null, null);
    }

    /** Executes the {@code /playerline} command along a cardinal/vertical direction. */
    public static int spawnLine(CommandContext<CommandSourceStack> context, List<String> names,
                                Direction direction, double spacing, GameType overrideMode) {
        if (names.isEmpty()) {
            return 0;
        }
        Vec3 step = new Vec3(
                direction.getStepX() * spacing,
                direction.getStepY() * spacing,
                direction.getStepZ() * spacing
        );
        return spawnWithStep(context, names, step, direction.getName() + " line (" + spacing + " spacing)", overrideMode);
    }

    /** Executes {@code /playerline ... forward <spacing>} along the sender's horizontal look vector. */
    public static int spawnLineForward(CommandContext<CommandSourceStack> context, List<String> names,
                                       double spacing, GameType overrideMode) {
        if (names.isEmpty()) {
            return 0;
        }
        Vec2 rot = context.getSource().getRotation();
        double yawRad = Math.toRadians(rot.y);
        Vec3 step = new Vec3(-Math.sin(yawRad) * spacing, 0.0D, Math.cos(yawRad) * spacing);
        return spawnWithStep(context, names, step, "forward line (" + spacing + " spacing)", overrideMode);
    }

    /** Name expansion shared by {@code /playerbatch} and {@code /playerline}. */
    public static List<String> series(String prefix, int first, int last) {
        List<String> names = new ArrayList<>(Math.max(0, last - first + 1));
        for (long index = first; index <= last; index++) {
            names.add(prefix + index);
        }
        return names;
    }

    public static boolean validatePrefixLength(CommandSourceStack source, String prefix, int last) {
        int digits = String.valueOf(last).length();
        if (prefix.length() + digits > MAX_NAME_LENGTH) {
            Messenger.m(source, "r Prefix too long: " + prefix + last + " would exceed the "
                    + MAX_NAME_LENGTH + " character name limit");
            return false;
        }
        return true;
    }

    public static int spawnWithStep(CommandContext<CommandSourceStack> context, List<String> names,
                                    Vec3 stepVector, String formationLabel, GameType overrideMode) {
        if (names.isEmpty()) {
            return 0;
        }
        CommandSourceStack source = context.getSource();
        Vec3 pos = argOrDefault(() -> Vec3Argument.getVec3(context, "position"), source.getPosition());
        Vec2 facing = formationLabel != null
                ? source.getRotation()
                : argOrDefault(() -> RotationArgument.getRotation(context, "direction").getRotation(source), source.getRotation());
        ResourceKey<Level> dimension = argOrDefault(
                () -> DimensionArgument.getDimension(context, "dimension").dimension(), source.getLevel().dimension());

        GameType gameMode = GameType.CREATIVE;
        boolean flying = false;
        if (source.getEntity() instanceof ServerPlayer player) {
            GameType senderMode = player.gameMode();
            if (senderMode != null) {
                gameMode = senderMode;
            }
            flying = player.getAbilities().flying;
        }
        if (overrideMode != null) {
            gameMode = overrideMode;
        } else {
            try {
                gameMode = GameModeArgument.getGameMode(context, "gamemode");
            } catch (Exception ignored) {
                // optional
            }
        }
        if (gameMode == GameType.SPECTATOR) {
            flying = true;
        } else if (gameMode.isSurvival()) {
            flying = false;
        }

        if (!Level.isInSpawnableBounds(BlockPos.containing(pos))) {
            Messenger.m(source, "r Cannot spawn fake players outside world bounds");
            return 0;
        }

        int spawned = 0;
        for (int index = 0; index < names.size(); index++) {
            String name = names.get(index);
            Vec3 spawnPos = stepVector.lengthSqr() == 0.0D
                    ? pos
                    : pos.add(stepVector.x * index, stepVector.y * index, stepVector.z * index);
            if (!Level.isInSpawnableBounds(BlockPos.containing(spawnPos))) {
                continue;
            }
            if (!canSpawn(source, name)) {
                continue;
            }
            if (EntityPlayerMPFake.createFake(name, source.getServer(), spawnPos, facing.y, facing.x,
                    dimension, gameMode, flying)) {
                spawned++;
            }
        }
        String formation = formationLabel == null ? "" : " in a " + formationLabel;
        Messenger.m(source, "gi Requested " + names.size() + " fake players; " + spawned + " queued for spawn" + formation + ".");
        if (spawned == 0 && !CarpetSettings.allowSpawningOfflinePlayers) {
            Messenger.m(source, "y Hint: enable /carpet allowSpawningOfflinePlayers true on offline servers.");
        }
        return spawned;
    }

    public static int manipulate(CommandContext<CommandSourceStack> context, List<String> names,
                                 Consumer<EntityPlayerActionPack> action) {
        if (names.isEmpty()) {
            return 0;
        }
        CommandSourceStack source = context.getSource();
        ServerPlayer sender = source.getPlayer();
        int changed = 0;
        for (String name : names) {
            ServerPlayer player = findPlayer(source, name);
            if (player == null) {
                continue;
            }
            if (sender != null && !source.getServer().getPlayerList().isOp(sender.nameAndId())
                    && sender != player && !(player instanceof EntityPlayerMPFake)) {
                continue;
            }
            action.accept(((carpet.fakes.ServerPlayerInterface) player).getActionPack());
            changed++;
        }
        Messenger.m(source, "gi Applied action to " + changed + " players.");
        return changed;
    }

    public static int kill(CommandContext<CommandSourceStack> context, List<String> names) {
        if (names.isEmpty()) {
            return 0;
        }
        int killed = 0;
        for (String name : names) {
            ServerPlayer player = findPlayer(context.getSource(), name);
            if (player instanceof EntityPlayerMPFake) {
                PlayerFunManager.removePlayer(player.getGameProfile().name());
                player.kill(player.level());
                killed++;
            }
        }
        Messenger.m(context.getSource(), "gi Removed " + killed + " fake players.");
        return killed;
    }

    /** Shadow replaces a real player with one fake player, so it has no safe range meaning. */
    public static int rejectShadow(CommandContext<CommandSourceStack> context, List<String> names) {
        if (!names.isEmpty()) {
            Messenger.m(context.getSource(),
                    "r /player <range> shadow is not supported; shadow must target one real player.");
        }
        return 0;
    }

    /** Returns all online fake players (optionally filtered by case-insensitive prefix), sorted naturally. */
    public static List<EntityPlayerMPFake> findFakePlayers(MinecraftServer server, String prefix) {
        String lowerPrefix = prefix == null ? "" : prefix.toLowerCase(Locale.ROOT);
        List<EntityPlayerMPFake> out = new ArrayList<>();
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            if (player instanceof EntityPlayerMPFake fake) {
                String name = fake.getGameProfile().name();
                if (lowerPrefix.isEmpty() || name.toLowerCase(Locale.ROOT).startsWith(lowerPrefix)) {
                    out.add(fake);
                }
            }
        }
        out.sort(Comparator.comparing(p -> p.getGameProfile().name(), BatchCommand::compareNatural));
        return out;
    }

    /** Natural sort so bot2 comes before bot10 during waves/formations. */
    static int compareNatural(String a, String b) {
        int ia = 0, ib = 0;
        int la = a.length(), lb = b.length();
        while (ia < la && ib < lb) {
            char ca = a.charAt(ia);
            char cb = b.charAt(ib);
            if (Character.isDigit(ca) && Character.isDigit(cb)) {
                int sa = ia, sb = ib;
                while (ia < la && Character.isDigit(a.charAt(ia))) ia++;
                while (ib < lb && Character.isDigit(b.charAt(ib))) ib++;
                try {
                    long na = Long.parseLong(a.substring(sa, ia));
                    long nb = Long.parseLong(b.substring(sb, ib));
                    if (na != nb) return Long.compare(na, nb);
                } catch (NumberFormatException ignored) {
                    int cmp = a.substring(sa, ia).compareTo(b.substring(sb, ib));
                    if (cmp != 0) return cmp;
                }
            } else {
                int cmp = Character.compare(Character.toLowerCase(ca), Character.toLowerCase(cb));
                if (cmp != 0) return cmp;
                ia++;
                ib++;
            }
        }
        return Integer.compare(la - ia, lb - ib);
    }

    /** Profile names are case-insensitive; the resolver may change their capitalisation. */
    public static ServerPlayer findPlayer(CommandSourceStack source, String name) {
        return findPlayer(source.getServer(), name);
    }

    public static ServerPlayer findPlayer(MinecraftServer server, String name) {
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            if (player.getGameProfile().name().equalsIgnoreCase(name)) {
                return player;
            }
        }
        return null;
    }

    /** Mirrors Carpet's single-player spawn checks for every name in the batch. */
    private static boolean canSpawn(CommandSourceStack source, String name) {
        if (name.length() > MAX_NAME_LENGTH || EntityPlayerMPFake.isSpawningPlayer(name)) {
            return false;
        }
        for (ServerPlayer online : source.getServer().getPlayerList().getPlayers()) {
            if (online.getGameProfile().name().equalsIgnoreCase(name)) {
                return false;
            }
        }

        PlayerList players = source.getServer().getPlayerList();
        java.util.UUID uuid = OldUsersConverter.convertMobOwnerIfNecessary(source.getServer(), name);
        if (uuid == null && !CarpetSettings.allowSpawningOfflinePlayers) {
            return false;
        }
        if (uuid == null) {
            uuid = UUIDUtil.createOfflinePlayerUUID(name);
        }
        final java.util.UUID resolvedId = uuid;

        NameAndId profile = source.getServer().services().nameToIdCache().get(resolvedId)
                .orElseGet(() -> new NameAndId(resolvedId, name));
        if (players.getBans().isBanned(profile)) {
            return false;
        }
        return !players.isUsingWhitelist() || !players.isWhiteListed(profile)
                || Commands.LEVEL_GAMEMASTERS.check(source.permissions());
    }

    private interface ThrowingSupplier<T> { T get() throws Exception; }

    private static <T> T argOrDefault(ThrowingSupplier<T> supplier, T fallback) {
        try {
            return supplier.get();
        } catch (Exception ignored) {
            return fallback;
        }
    }
}
