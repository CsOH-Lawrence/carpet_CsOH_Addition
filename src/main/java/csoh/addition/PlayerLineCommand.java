package csoh.addition;

import carpet.CarpetSettings;
import carpet.utils.CommandHelper;
import carpet.utils.Messenger;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.DoubleArgumentType;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.arguments.GameModeArgument;
import net.minecraft.core.Direction;
import net.minecraft.world.level.GameType;

import static net.minecraft.commands.Commands.argument;
import static net.minecraft.commands.Commands.literal;

/**
 * {@code /playerline <prefix> <count> <north|south|east|west|up|down|forward> <spacing> [gamemode]}
 */
final class PlayerLineCommand {
    private PlayerLineCommand() { }

    static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(literal("playerline")
                .requires(source -> CommandHelper.canUseCommand(source, CarpetSettings.commandPlayer))
                .then(argument("prefix", StringArgumentType.word())
                        .then(argument("count", IntegerArgumentType.integer(1, 500))
                                .then(direction("north", Direction.NORTH))
                                .then(direction("south", Direction.SOUTH))
                                .then(direction("east", Direction.EAST))
                                .then(direction("west", Direction.WEST))
                                .then(direction("up", Direction.UP))
                                .then(direction("down", Direction.DOWN))
                                .then(forwardDirection()))));
    }

    private static LiteralArgumentBuilder<CommandSourceStack> direction(String name, Direction direction) {
        return literal(name).then(argument("lineSpacing", DoubleArgumentType.doubleArg(0.01D))
                .executes(context -> runLine(context, direction, null))
                .then(argument("gamemode", GameModeArgument.gameMode())
                        .executes(context -> runLine(context, direction, GameModeArgument.getGameMode(context, "gamemode")))));
    }

    private static LiteralArgumentBuilder<CommandSourceStack> forwardDirection() {
        return literal("forward").then(argument("lineSpacing", DoubleArgumentType.doubleArg(0.01D))
                .executes(context -> runForward(context, null))
                .then(argument("gamemode", GameModeArgument.gameMode())
                        .executes(context -> runForward(context, GameModeArgument.getGameMode(context, "gamemode")))));
    }

    private static int runLine(CommandContext<CommandSourceStack> context, Direction direction, GameType mode) {
        String prefix = StringArgumentType.getString(context, "prefix");
        int count = IntegerArgumentType.getInteger(context, "count");
        if (!validateCountAndPrefix(context.getSource(), prefix, count)) {
            return 0;
        }
        return BatchCommand.spawnLine(
                context,
                BatchCommand.series(prefix, 1, count),
                direction,
                DoubleArgumentType.getDouble(context, "lineSpacing"),
                mode
        );
    }

    private static int runForward(CommandContext<CommandSourceStack> context, GameType mode) {
        String prefix = StringArgumentType.getString(context, "prefix");
        int count = IntegerArgumentType.getInteger(context, "count");
        if (!validateCountAndPrefix(context.getSource(), prefix, count)) {
            return 0;
        }
        return BatchCommand.spawnLineForward(
                context,
                BatchCommand.series(prefix, 1, count),
                DoubleArgumentType.getDouble(context, "lineSpacing"),
                mode
        );
    }

    private static boolean validateCountAndPrefix(CommandSourceStack source, String prefix, int count) {
        int limit = BatchCommand.maxBatchSize();
        if (count > limit) {
            Messenger.m(source, "r At most " + limit + " players per line, requested " + count
                    + " (adjust with /carpet csohMaxBatchSize)");
            return false;
        }
        return BatchCommand.validatePrefixLength(source, prefix, count);
    }
}
