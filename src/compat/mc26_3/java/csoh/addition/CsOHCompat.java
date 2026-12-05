package csoh.addition;

import carpet.CarpetSettings;
import carpet.patches.EntityPlayerMPFake;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.UUIDUtil;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.players.NameAndId;
import net.minecraft.server.players.OldUsersConverter;
import net.minecraft.server.players.PlayerList;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import java.util.Set;
import java.util.UUID;

/** Compatibility layer for Minecraft 26.3+ (new LivingEntity swing API). */
final class CsOHCompat {
    private CsOHCompat() { }

    static String profileName(ServerPlayer player) {
        return player.getGameProfile().name();
    }

    static GameType gameMode(ServerPlayer player) {
        return player.gameMode();
    }

    static boolean isOp(MinecraftServer server, ServerPlayer player) {
        return server.getPlayerList().isOp(player.nameAndId());
    }

    static void killFake(EntityPlayerMPFake fake) {
        fake.kill(fake.level());
    }

    static void teleportFake(EntityPlayerMPFake fake, ServerLevel level,
                             double x, double y, double z, float yaw, float pitch) {
        fake.teleportTo(level, x, y, z, Set.of(), yaw, pitch, false);
    }

    static String dimensionPath(ResourceKey<Level> dimension) {
        return dimension.identifier().getPath();
    }

    static boolean isStartingSwing(ServerPlayer player) {
        return player.isSwinging() && player.getSwingAnimation(0.0F) <= 0.01F;
    }

    static boolean isSpawningPlayer(String name) {
        return EntityPlayerMPFake.isSpawningPlayer(name);
    }

    static boolean createFake(String name, MinecraftServer server, Vec3 pos,
                              double yaw, double pitch, ResourceKey<Level> dimension,
                              GameType gameMode, boolean flying) {
        return EntityPlayerMPFake.createFake(name, server, pos, yaw, pitch, dimension, gameMode, flying);
    }

    static boolean canSpawnChecks(CommandSourceStack source, String name) {
        MinecraftServer server = source.getServer();
        PlayerList players = server.getPlayerList();
        UUID uuid = OldUsersConverter.convertMobOwnerIfNecessary(server, name);
        if (uuid == null && !CarpetSettings.allowSpawningOfflinePlayers) {
            return false;
        }
        if (uuid == null) {
            uuid = UUIDUtil.createOfflinePlayerUUID(name);
        }
        final UUID resolvedId = uuid;
        NameAndId profile = server.services().nameToIdCache().get(resolvedId)
                .orElseGet(() -> new NameAndId(resolvedId, name));
        if (players.getBans().isBanned(profile)) {
            return false;
        }
        return !players.isUsingWhitelist() || !players.isWhiteListed(profile)
                || Commands.LEVEL_GAMEMASTERS.check(source.permissions());
    }
}
