package csoh.addition;

import carpet.CarpetSettings;
import carpet.fakes.ServerPlayerInterface;
import carpet.patches.EntityPlayerMPFake;
import carpet.utils.CommandHelper;
import carpet.utils.Messenger;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.DoubleArgumentType;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import java.util.List;
import java.util.Set;

/**
 * {@code /playerfun} — playful group choreography & social actions for Carpet fake players:
 * <ul>
 *   <li>{@code /playerfun wave <all|prefix <p>> [intervalTicks]} — Mexican wave jump + arm swing</li>
 *   <li>{@code /playerfun stare <all|prefix <p>>} — everyone turns to stare directly at you</li>
 *   <li>{@code /playerfun gather <all|prefix <p>> [radius]} — arrange fake players in a semicircle facing you</li>
 *   <li>{@code /playerfun dance <all|prefix <p>> [bpm]} — synced rhythmic dance party</li>
 *   <li>{@code /playerfun mirror <all|prefix <p>>} — shadow-clone mode copying your look/sneak/sprint/swing</li>
 *   <li>{@code /playerfun stop [all|prefix <p>]} — stop all fun routines & reset action packs</li>
 * </ul>
 */
final class PlayerFunCommand {
    private PlayerFunCommand() { }

    static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(Commands.literal("playerfun")
                .requires(source -> CommandHelper.canUseCommand(source, CarpetSettings.commandPlayer))
                .then(Commands.literal("wave")
                        .then(Commands.literal("all")
                                .executes(ctx -> wave(ctx.getSource(), "", 3))
                                .then(Commands.argument("intervalTicks", IntegerArgumentType.integer(1, 40))
                                        .executes(ctx -> wave(ctx.getSource(), "", IntegerArgumentType.getInteger(ctx, "intervalTicks")))))
                        .then(Commands.literal("prefix")
                                .then(Commands.argument("prefix", StringArgumentType.word())
                                        .executes(ctx -> wave(ctx.getSource(), StringArgumentType.getString(ctx, "prefix"), 3))
                                        .then(Commands.argument("intervalTicks", IntegerArgumentType.integer(1, 40))
                                                .executes(ctx -> wave(ctx.getSource(), StringArgumentType.getString(ctx, "prefix"),
                                                        IntegerArgumentType.getInteger(ctx, "intervalTicks")))))))
                .then(Commands.literal("stare")
                        .then(Commands.literal("all")
                                .executes(ctx -> stare(ctx.getSource(), "")))
                        .then(Commands.literal("prefix")
                                .then(Commands.argument("prefix", StringArgumentType.word())
                                        .executes(ctx -> stare(ctx.getSource(), StringArgumentType.getString(ctx, "prefix"))))))
                .then(Commands.literal("gather")
                        .then(Commands.literal("all")
                                .executes(ctx -> gather(ctx.getSource(), "", 3.5D))
                                .then(Commands.argument("radius", DoubleArgumentType.doubleArg(1.0D, 20.0D))
                                        .executes(ctx -> gather(ctx.getSource(), "", DoubleArgumentType.getDouble(ctx, "radius")))))
                        .then(Commands.literal("prefix")
                                .then(Commands.argument("prefix", StringArgumentType.word())
                                        .executes(ctx -> gather(ctx.getSource(), StringArgumentType.getString(ctx, "prefix"), 3.5D))
                                        .then(Commands.argument("radius", DoubleArgumentType.doubleArg(1.0D, 20.0D))
                                                .executes(ctx -> gather(ctx.getSource(), StringArgumentType.getString(ctx, "prefix"),
                                                        DoubleArgumentType.getDouble(ctx, "radius")))))))
                .then(Commands.literal("dance")
                        .then(Commands.literal("all")
                                .executes(ctx -> dance(ctx.getSource(), "", 120))
                                .then(Commands.argument("bpm", IntegerArgumentType.integer(40, 240))
                                        .executes(ctx -> dance(ctx.getSource(), "", IntegerArgumentType.getInteger(ctx, "bpm")))))
                        .then(Commands.literal("prefix")
                                .then(Commands.argument("prefix", StringArgumentType.word())
                                        .executes(ctx -> dance(ctx.getSource(), StringArgumentType.getString(ctx, "prefix"), 120))
                                        .then(Commands.argument("bpm", IntegerArgumentType.integer(40, 240))
                                                .executes(ctx -> dance(ctx.getSource(), StringArgumentType.getString(ctx, "prefix"),
                                                        IntegerArgumentType.getInteger(ctx, "bpm")))))))
                .then(Commands.literal("mirror")
                        .then(Commands.literal("all")
                                .executes(ctx -> mirror(ctx.getSource(), "")))
                        .then(Commands.literal("prefix")
                                .then(Commands.argument("prefix", StringArgumentType.word())
                                        .executes(ctx -> mirror(ctx.getSource(), StringArgumentType.getString(ctx, "prefix"))))))
                .then(Commands.literal("stop")
                        .executes(ctx -> stop(ctx.getSource(), ""))
                        .then(Commands.literal("all")
                                .executes(ctx -> stop(ctx.getSource(), "")))
                        .then(Commands.literal("prefix")
                                .then(Commands.argument("prefix", StringArgumentType.word())
                                        .executes(ctx -> stop(ctx.getSource(), StringArgumentType.getString(ctx, "prefix")))))));
    }

    private static List<EntityPlayerMPFake> resolveTargets(CommandSourceStack source, String prefix) {
        List<EntityPlayerMPFake> fakes = BatchCommand.findFakePlayers(source.getServer(), prefix);
        if (fakes.isEmpty()) {
            Messenger.m(source, prefix.isEmpty()
                    ? "y No fake players are currently online."
                    : "y No online fake players match prefix '" + prefix + "'.");
        }
        return fakes;
    }

    private static int wave(CommandSourceStack source, String prefix, int intervalTicks) {
        List<EntityPlayerMPFake> fakes = resolveTargets(source, prefix);
        if (fakes.isEmpty()) return 0;
        PlayerFunManager.startWave(fakes, intervalTicks);
        Messenger.m(source, "gi Started a Mexican wave across " + fakes.size()
                + " fake players (" + intervalTicks + " tick interval)!");
        return fakes.size();
    }

    private static int stare(CommandSourceStack source, String prefix) {
        List<EntityPlayerMPFake> fakes = resolveTargets(source, prefix);
        if (fakes.isEmpty()) return 0;
        Vec3 targetEyes = source.getEntity() != null
                ? source.getEntity().getEyePosition()
                : source.getPosition().add(0.0D, 1.62D, 0.0D);
        int count = 0;
        for (EntityPlayerMPFake fake : fakes) {
            if (fake.level().dimension().equals(source.getLevel().dimension())) {
                ((ServerPlayerInterface) fake).getActionPack().lookAt(targetEyes);
                count++;
            }
        }
        Messenger.m(source, "gi " + count + " fake players are now staring right at you.");
        return count;
    }

    private static int gather(CommandSourceStack source, String prefix, double radius) {
        List<EntityPlayerMPFake> fakes = resolveTargets(source, prefix);
        if (fakes.isEmpty()) return 0;
        ServerLevel level = source.getLevel();
        Vec3 origin = source.getPosition();
        double baseYawRad = Math.toRadians(source.getRotation().y);
        // Center of semicircle sits directly in front of the sender
        double forwardX = -Math.sin(baseYawRad);
        double forwardZ = Math.cos(baseYawRad);
        double rightX = -forwardZ;
        double rightZ = forwardX;
        Vec3 targetEyes = source.getEntity() != null
                ? source.getEntity().getEyePosition()
                : origin.add(0.0D, 1.62D, 0.0D);

        int n = fakes.size();
        int moved = 0;
        for (int i = 0; i < n; i++) {
            EntityPlayerMPFake fake = fakes.get(i);
            // Spread evenly across a 140-degree arc (-70° .. +70°) in front of the sender
            double angle = n == 1 ? 0.0D : Math.toRadians(-70.0D + (140.0D * i) / (n - 1));
            double localForward = Math.cos(angle) * radius;
            double localRight = Math.sin(angle) * radius;
            double x = origin.x + forwardX * localForward + rightX * localRight;
            double y = origin.y;
            double z = origin.z + forwardZ * localForward + rightZ * localRight;
            if (!Level.isInSpawnableBounds(BlockPos.containing(x, y, z))) continue;

            double dx = origin.x - x;
            double dz = origin.z - z;
            float yawToSender = (float) (Math.toDegrees(Math.atan2(-dx, dz)));
            fake.teleportTo(level, x, y, z, Set.of(), yawToSender, 0.0F, false);
            ((ServerPlayerInterface) fake).getActionPack().lookAt(targetEyes);
            moved++;
        }
        Messenger.m(source, "gi Gathered " + moved + " fake players in front of you (radius " + radius + ").");
        return moved;
    }

    private static int dance(CommandSourceStack source, String prefix, int bpm) {
        List<EntityPlayerMPFake> fakes = resolveTargets(source, prefix);
        if (fakes.isEmpty()) return 0;
        PlayerFunManager.startDance(fakes, bpm);
        Messenger.m(source, "gi Dance party started for " + fakes.size()
                + " fake players at " + bpm + " BPM! Run /playerfun stop to end.");
        return fakes.size();
    }

    private static int mirror(CommandSourceStack source, String prefix) {
        ServerPlayer sender = source.getPlayer();
        if (sender == null) {
            Messenger.m(source, "r /playerfun mirror must be run by a player.");
            return 0;
        }
        List<EntityPlayerMPFake> fakes = resolveTargets(source, prefix);
        if (fakes.isEmpty()) return 0;
        PlayerFunManager.startMirror(sender.getUUID(), fakes);
        Messenger.m(source, "gi Shadow-clone mirror mode enabled for " + fakes.size()
                + " fake players! Run /playerfun stop to disengage.");
        return fakes.size();
    }

    private static int stop(CommandSourceStack source, String prefix) {
        int stopped = PlayerFunManager.stopMatching(source.getServer(), prefix);
        Messenger.m(source, "gi Stopped fun routines (" + stopped + " active tasks cleared).");
        return stopped;
    }
}
