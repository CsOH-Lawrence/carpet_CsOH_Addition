package csoh.addition;

import carpet.CarpetExtension;
import carpet.CarpetServer;
import carpet.CarpetSettings;
import com.mojang.brigadier.CommandDispatcher;
import net.fabricmc.api.ModInitializer;
import net.minecraft.commands.CommandBuildContext;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

import java.util.Map;

/** Registers Carpet rules, commands, and tick hooks for Carpet CsOH Addition. */
public final class CsOHAddition implements ModInitializer, CarpetExtension {
    public static final String VERSION = "1.2.0";

    @Override
    public void onInitialize() {
        // Default /player access to level 0; carpet.conf overrides this when present.
        CarpetSettings.commandPlayer = "0";
        CarpetServer.manageExtension(this);
    }

    @Override
    public void onGameStarted() {
        CarpetServer.settingsManager.parseSettingsClass(CsOHSettings.class);
    }

    @Override
    public String version() {
        return VERSION;
    }

    @Override
    public Map<String, String> canHasTranslations(String lang) {
        return CsOHSettings.translations(lang);
    }

    @Override
    public void registerCommands(CommandDispatcher<CommandSourceStack> dispatcher, CommandBuildContext commandBuildContext) {
        PlayerBatchCommand.register(dispatcher);
        PlayerLineCommand.register(dispatcher);
        PlayerFunCommand.register(dispatcher);
    }

    @Override
    public void onTick(MinecraftServer server) {
        PlayerFunManager.onTick(server);
    }

    @Override
    public void onPlayerLoggedOut(ServerPlayer player) {
        PlayerFunManager.onPlayerLoggedOut(player);
    }

    @Override
    public void onServerClosed(MinecraftServer server) {
        PlayerFunManager.clearAll();
    }
}
