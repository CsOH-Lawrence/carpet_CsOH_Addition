package csoh.addition;

import carpet.CarpetSettings;
import carpet.patches.EntityPlayerMPFake;
import com.mojang.authlib.GameProfile;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.core.UUIDUtil;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.players.GameProfileCache;
import net.minecraft.server.players.PlayerList;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import java.util.Set;

/** Compatibility layer for Minecraft 1.21.4. */
final class CsOHCompat {
    private CsOHCompat() { }

    static String profileName(ServerPlayer player) {
        return player.getGameProfile().getName();
    }

    static GameType gameMode(ServerPlayer player) {
        return player.gameMode.getGameModeForPlayer();
    }

    static boolean isOp(MinecraftServer server, ServerPlayer player) {
        return server.getPlayerList().isOp(player.getGameProfile());
    }

    static void killFake(EntityPlayerMPFake fake) {
        fake.kill(fake.serverLevel());
    }

    static void teleportFake(EntityPlayerMPFake fake, ServerLevel level,
                             double x, double y, double z, float yaw, float pitch) {
        fake.teleportTo(level, x, y, z, Set.of(), yaw, pitch, false);
    }

    static String dimensionPath(ResourceKey<Level> dimension) {
        return dimension.location().getPath();
    }

    static boolean isStartingSwing(ServerPlayer player) {
        return player.swinging && player.swingTime == 0;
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
        GameProfileCache cache = server.getProfileCache();
        GameProfile profile = cache != null ? cache.get(name).orElse(null) : null;
        if (profile == null) {
            if (!CarpetSettings.allowSpawningOfflinePlayers) {
                return false;
            }
            profile = new GameProfile(UUIDUtil.createOfflinePlayerUUID(name), name);
        }
        if (players.getBans().isBanned(profile)) {
            return false;
        }
        return !players.isUsingWhitelist() || !players.isWhiteListed(profile) || source.hasPermission(2);
    }
}
