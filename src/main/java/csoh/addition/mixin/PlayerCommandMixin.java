package csoh.addition.mixin;

import carpet.helpers.EntityPlayerActionPack;
import com.mojang.brigadier.context.CommandContext;
import csoh.addition.BatchCommand;
import net.minecraft.commands.CommandSourceStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.List;
import java.util.function.Consumer;

/**
 * Adds the {@code prefixFirst~Last} target syntax to Carpet's /player command.
 *
 * <p>Two rules learned the hard way on 26.1:</p>
 * <ol>
 *   <li>Every static member of a mixin class must be {@code private}. A {@code public static}
 *       helper makes the applicator throw {@code InvalidMixinException: ... contains
 *       non-private static method ...}, which aborts the transformation of
 *       {@code carpet.commands.PlayerCommand}; Carpet then fails to register <em>any</em>
 *       command and {@code /player} disappears entirely. All real work therefore lives in
 *       {@link BatchCommand} and this class only forwards.</li>
 *   <li>The {@code player} argument is a Brigadier {@code word}, whose charset is
 *       {@code 0-9A-Za-z_-.+}. A literal {@code ~} can never reach these injectors, so the
 *       supported batch entry point is {@code /playerbatch} (see PlayerBatchCommand); these
 *       hooks stay as a safety net for quoted or programmatic input.</li>
 * </ol>
 */
@Mixin(targets = "carpet.commands.PlayerCommand")
public abstract class PlayerCommandMixin {
    @Inject(method = "spawn", at = @At("HEAD"), cancellable = true)
    private static void csoh$spawnRange(CommandContext<CommandSourceStack> context, CallbackInfoReturnable<Integer> cir) {
        List<String> names = BatchCommand.names(context);
        if (names == null) {
            return;
        }
        cir.setReturnValue(BatchCommand.spawnRange(context, names));
    }

    @Inject(method = "manipulate", at = @At("HEAD"), cancellable = true)
    private static void csoh$manipulateRange(CommandContext<CommandSourceStack> context,
                                             Consumer<EntityPlayerActionPack> action,
                                             CallbackInfoReturnable<Integer> cir) {
        List<String> names = BatchCommand.names(context);
        if (names == null) {
            return;
        }
        cir.setReturnValue(BatchCommand.manipulate(context, names, action));
    }

    @Inject(method = "kill", at = @At("HEAD"), cancellable = true)
    private static void csoh$killRange(CommandContext<CommandSourceStack> context, CallbackInfoReturnable<Integer> cir) {
        List<String> names = BatchCommand.names(context);
        if (names == null) {
            return;
        }
        cir.setReturnValue(BatchCommand.kill(context, names));
    }

    @Inject(method = "shadow", at = @At("HEAD"), cancellable = true)
    private static void csoh$rejectRangeShadow(CommandContext<CommandSourceStack> context, CallbackInfoReturnable<Integer> cir) {
        List<String> names = BatchCommand.names(context);
        if (names == null) {
            return;
        }
        cir.setReturnValue(BatchCommand.rejectShadow(context, names));
    }
}
