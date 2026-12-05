package csoh.addition;

import carpet.CarpetSettings;
import carpet.patches.EntityPlayerMPFake;
import carpet.utils.CommandHelper;
import carpet.utils.Messenger;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.suggestion.SuggestionProvider;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;

import java.util.List;
import java.util.Locale;

/**
 * {@code /playerbatch} — batch control over ranges, prefixes, or all online fake players:
 * <ul>
 *   <li>{@code /playerbatch <prefix> <first> <last> <action...>}</li>
 *   <li>{@code /playerbatch all <action...>}</li>
 *   <li>{@code /playerbatch prefix <prefix> <action...>}</li>
 *   <li>{@code /playerbatch list [prefix]}</li>
 * </ul>
 */
public final class PlayerBatchCommand {
    private static final List<String> COMMON_ACTIONS = List.of(
            "spawn",
            "kill",
            "stop",
            "use once",
            "use continuous",
            "attack once",
            "attack continuous",
            "jump once",
            "jump continuous",
            "sneak",
            "unsneak",
            "sprint",
            "unsprint",
            "move forward",
            "move backward",
            "drop all",
            "dropStack all",
            "swapHands",
            "hotbar 1",
            "mount",
            "dismount"
    );

    private static final SuggestionProvider<CommandSourceStack> ACTION_SUGGESTIONS =
            (context, builder) -> SharedSuggestionProvider.suggest(COMMON_ACTIONS, builder);

    private PlayerBatchCommand() { }

    static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(Commands.literal("playerbatch")
                .requires(source -> CommandHelper.canUseCommand(source, CarpetSettings.commandPlayer))
                .then(Commands.literal("all")
                        .then(Commands.argument("action", StringArgumentType.greedyString())
                                .suggests(ACTION_SUGGESTIONS)
                                .executes(PlayerBatchCommand::runAll)))
                .then(Commands.literal("prefix")
                        .then(Commands.argument("prefix", StringArgumentType.word())
                                .then(Commands.argument("action", StringArgumentType.greedyString())
                                        .suggests(ACTION_SUGGESTIONS)
                                        .executes(PlayerBatchCommand::runPrefix))))
                .then(Commands.literal("list")
                        .executes(ctx -> listFakePlayers(ctx.getSource(), ""))
                        .then(Commands.argument("prefix", StringArgumentType.word())
                                .executes(ctx -> listFakePlayers(ctx.getSource(), StringArgumentType.getString(ctx, "prefix")))))
                .then(Commands.argument("prefix", StringArgumentType.word())
                        .then(Commands.argument("first", IntegerArgumentType.integer(0, 9999))
                                .then(Commands.argument("last", IntegerArgumentType.integer(0, 9999))
                                        .then(Commands.argument("action", StringArgumentType.greedyString())
                                                .suggests(ACTION_SUGGESTIONS)
                                                .executes(PlayerBatchCommand::runRange))))));
    }

    private static boolean rejectUnsupportedAction(CommandSourceStack source, String action) {
        if (action.isEmpty()) {
            Messenger.m(source, "r Missing action, for example /playerbatch sl 1 10 spawn");
            return true;
        }
        String head = action.split("\\s+", 2)[0].toLowerCase(Locale.ROOT);
        if ("shadow".equals(head)) {
            Messenger.m(source, "r Batch shadow is not supported; shadow must target one real player.");
            return true;
        }
        return false;
    }

    private static int runRange(CommandContext<CommandSourceStack> context) {
        CommandSourceStack source = context.getSource();
        String prefix = StringArgumentType.getString(context, "prefix");
        int first = IntegerArgumentType.getInteger(context, "first");
        int last = IntegerArgumentType.getInteger(context, "last");
        String action = StringArgumentType.getString(context, "action").trim();

        if (first > last) {
            Messenger.m(source, "r <first> must not be greater than <last>");
            return 0;
        }
        if (rejectUnsupportedAction(source, action)) {
            return 0;
        }
        int limit = BatchCommand.maxBatchSize();
        int count = last - first + 1;
        if (count > limit) {
            Messenger.m(source, "r At most " + limit + " players per batch, requested " + count
                    + " (adjust with /carpet csohMaxBatchSize)");
            return 0;
        }
        if (!BatchCommand.validatePrefixLength(source, prefix, last)) {
            return 0;
        }

        List<String> names = BatchCommand.series(prefix, first, last);
        int dispatched = dispatchAction(source, names, action);
        Messenger.m(source, "gi Ran /player <name> " + action + " for " + dispatched + " names ("
                + prefix + first + " .. " + prefix + last + ")");
        hintIfOfflineSpawn(source, action);
        return dispatched;
    }

    private static int runAll(CommandContext<CommandSourceStack> context) {
        return runMatchingOnline(context.getSource(), "", StringArgumentType.getString(context, "action").trim());
    }

    private static int runPrefix(CommandContext<CommandSourceStack> context) {
        String prefix = StringArgumentType.getString(context, "prefix");
        return runMatchingOnline(context.getSource(), prefix, StringArgumentType.getString(context, "action").trim());
    }

    private static int runMatchingOnline(CommandSourceStack source, String prefix, String action) {
        if (rejectUnsupportedAction(source, action)) {
            return 0;
        }
        List<EntityPlayerMPFake> fakes = BatchCommand.findFakePlayers(source.getServer(), prefix);
        if (fakes.isEmpty()) {
            Messenger.m(source, prefix.isEmpty()
                    ? "y No fake players are currently online."
                    : "y No online fake players match prefix '" + prefix + "'.");
            return 0;
        }
        List<String> names = fakes.stream().map(p -> p.getGameProfile().name()).toList();
        int dispatched = dispatchAction(source, names, action);
        String scope = prefix.isEmpty() ? "all online fake players" : "prefix '" + prefix + "'";
        Messenger.m(source, "gi Ran /player <name> " + action + " for " + dispatched + " fake players (" + scope + ")");
        return dispatched;
    }

    private static int dispatchAction(CommandSourceStack source, List<String> names, String action) {
        Commands commands = source.getServer().getCommands();
        CommandSourceStack silent = source.withSuppressedOutput();
        String head = action.split("\\s+", 2)[0].toLowerCase(Locale.ROOT);
        boolean isKillOrStop = "kill".equals(head) || "stop".equals(head);
        int dispatched = 0;
        for (String name : names) {
            if (isKillOrStop) {
                PlayerFunManager.removePlayer(name);
            }
            commands.performPrefixedCommand(silent, "player " + name + " " + action);
            dispatched++;
        }
        return dispatched;
    }

    private static void hintIfOfflineSpawn(CommandSourceStack source, String action) {
        String head = action.split("\\s+", 2)[0].toLowerCase(Locale.ROOT);
        if ("spawn".equals(head) && !CarpetSettings.allowSpawningOfflinePlayers && !source.getServer().usesAuthentication()) {
            Messenger.m(source, "y Hint: offline server detected; enable /carpet allowSpawningOfflinePlayers true if bots did not appear.");
        }
    }

    private static int listFakePlayers(CommandSourceStack source, String prefix) {
        List<EntityPlayerMPFake> fakes = BatchCommand.findFakePlayers(source.getServer(), prefix);
        if (fakes.isEmpty()) {
            Messenger.m(source, prefix.isEmpty()
                    ? "gi Online fake players: 0"
                    : "gi Online fake players matching '" + prefix + "': 0");
            return 0;
        }
        String header = prefix.isEmpty()
                ? "gi Online fake players (" + fakes.size() + "):"
                : "gi Online fake players matching '" + prefix + "' (" + fakes.size() + "):";
        Messenger.m(source, header);
        int shown = Math.min(fakes.size(), 25);
        for (int i = 0; i < shown; i++) {
            EntityPlayerMPFake fake = fakes.get(i);
            String dim = fake.level().dimension().identifier().getPath();
            String coords = String.format(Locale.ROOT, "(%.1f, %.1f, %.1f)", fake.getX(), fake.getY(), fake.getZ());
            Messenger.m(source, "w  - ", "b " + fake.getGameProfile().name(), "g  [" + dim + "] " + coords);
        }
        if (fakes.size() > shown) {
            Messenger.m(source, "g  ... and " + (fakes.size() - shown) + " more.");
        }
        return fakes.size();
    }
}
