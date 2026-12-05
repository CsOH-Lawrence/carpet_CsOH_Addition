package csoh.addition;

import carpet.fakes.ServerPlayerInterface;
import carpet.helpers.EntityPlayerActionPack;
import carpet.helpers.EntityPlayerActionPack.Action;
import carpet.helpers.EntityPlayerActionPack.ActionType;
import carpet.patches.EntityPlayerMPFake;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Tick-driven choreography engine for {@code /playerfun}:
 * <ul>
 *   <li><b>Wave</b> — staggered Mexican wave (jump + arm swing in sequence).</li>
 *   <li><b>Dance</b> — rhythmic synced sneaking, jumping, and arm swinging at configurable BPM.</li>
 *   <li><b>Mirror</b> — shadow-clone mode mirroring a real player's rotation, sneaking, and sprinting.</li>
 * </ul>
 */
public final class PlayerFunManager {
    private static final List<WaveTask> WAVES = new ArrayList<>();
    private static final Map<String, DanceTask> DANCES = new ConcurrentHashMap<>();
    private static final Map<String, MirrorTask> MIRRORS = new ConcurrentHashMap<>();
    private static long tickCounter = 0L;

    private PlayerFunManager() { }

    private static String key(String name) {
        return name.toLowerCase(Locale.ROOT);
    }

    public static void startWave(List<EntityPlayerMPFake> fakes, int intervalTicks) {
        int step = Math.max(1, Math.min(40, intervalTicks));
        long start = tickCounter;
        for (int i = 0; i < fakes.size(); i++) {
            WAVES.add(new WaveTask(fakes.get(i).getGameProfile().name(), start + (long) i * step));
        }
    }

    public static void startDance(List<EntityPlayerMPFake> fakes, int bpm) {
        int safeBpm = Math.max(40, Math.min(240, bpm));
        // 1 beat = 1200 / bpm ticks (at 20 TPS)
        int beatTicks = Math.max(2, Math.round(1200.0F / safeBpm));
        long start = tickCounter;
        for (int i = 0; i < fakes.size(); i++) {
            String name = fakes.get(i).getGameProfile().name();
            MIRRORS.remove(key(name));
            DANCES.put(key(name), new DanceTask(name, beatTicks, start, i % 2 == 0));
        }
    }

    public static void startMirror(UUID leaderId, List<EntityPlayerMPFake> fakes) {
        for (EntityPlayerMPFake fake : fakes) {
            String name = fake.getGameProfile().name();
            DANCES.remove(key(name));
            MIRRORS.put(key(name), new MirrorTask(name, leaderId));
        }
    }

    public static int stopMatching(MinecraftServer server, String prefix) {
        String lower = prefix == null ? "" : prefix.toLowerCase(Locale.ROOT);
        int stopped = 0;

        Iterator<WaveTask> waveIt = WAVES.iterator();
        while (waveIt.hasNext()) {
            WaveTask wt = waveIt.next();
            if (lower.isEmpty() || wt.name.toLowerCase(Locale.ROOT).startsWith(lower)) {
                waveIt.remove();
                stopped++;
            }
        }
        for (String k : List.copyOf(DANCES.keySet())) {
            if (lower.isEmpty() || k.startsWith(lower)) {
                DanceTask dt = DANCES.remove(k);
                if (dt != null) {
                    resetBot(server, dt.name);
                    stopped++;
                }
            }
        }
        for (String k : List.copyOf(MIRRORS.keySet())) {
            if (lower.isEmpty() || k.startsWith(lower)) {
                MirrorTask mt = MIRRORS.remove(k);
                if (mt != null) {
                    resetBot(server, mt.name);
                    stopped++;
                }
            }
        }
        // Also stop Carpet action packs on matching online fake players
        for (EntityPlayerMPFake fake : BatchCommand.findFakePlayers(server, prefix)) {
            ((ServerPlayerInterface) fake).getActionPack().stopAll();
        }
        return stopped;
    }

    public static void removePlayer(String name) {
        if (name == null) return;
        String k = key(name);
        DANCES.remove(k);
        MIRRORS.remove(k);
        WAVES.removeIf(w -> w.name.equalsIgnoreCase(name));
    }

    public static void onPlayerLoggedOut(ServerPlayer player) {
        if (player == null) return;
        removePlayer(player.getGameProfile().name());
        UUID uid = player.getUUID();
        MIRRORS.values().removeIf(m -> m.leaderId.equals(uid));
    }

    public static void clearAll() {
        WAVES.clear();
        DANCES.clear();
        MIRRORS.clear();
        tickCounter = 0L;
    }

    public static void onTick(MinecraftServer server) {
        tickCounter++;
        if (WAVES.isEmpty() && DANCES.isEmpty() && MIRRORS.isEmpty()) {
            return;
        }

        // 1) Mexican wave events
        if (!WAVES.isEmpty()) {
            Iterator<WaveTask> it = WAVES.iterator();
            while (it.hasNext()) {
                WaveTask wt = it.next();
                if (tickCounter >= wt.triggerTick) {
                    ServerPlayer sp = BatchCommand.findPlayer(server, wt.name);
                    if (sp instanceof EntityPlayerMPFake fake) {
                        EntityPlayerActionPack pack = ((ServerPlayerInterface) fake).getActionPack();
                        pack.start(ActionType.JUMP, Action.once());
                        pack.start(ActionType.ATTACK, Action.once());
                    }
                    it.remove();
                }
            }
        }

        // 2) Synced dance routines
        if (!DANCES.isEmpty()) {
            for (DanceTask dt : List.copyOf(DANCES.values())) {
                ServerPlayer sp = BatchCommand.findPlayer(server, dt.name);
                if (!(sp instanceof EntityPlayerMPFake fake) || fake.isRemoved()) {
                    DANCES.remove(key(dt.name));
                    continue;
                }
                long elapsed = tickCounter - dt.startTick;
                if (elapsed % dt.beatTicks != 0) {
                    continue;
                }
                long beat = elapsed / dt.beatTicks;
                EntityPlayerActionPack pack = ((ServerPlayerInterface) fake).getActionPack();
                boolean phase = ((beat % 2 == 0) == dt.evenPhase);
                pack.setSneaking(phase);
                if (beat % 2 == 0) {
                    pack.start(ActionType.JUMP, Action.once());
                }
                if (beat % 2 == 1) {
                    pack.start(ActionType.ATTACK, Action.once());
                }
                // Subtle rhythmic head bob
                float pitch = phase ? 18.0F : -12.0F;
                pack.look(fake.getYRot(), pitch);
            }
        }

        // 3) Shadow-clone mirror routines
        if (!MIRRORS.isEmpty()) {
            for (MirrorTask mt : List.copyOf(MIRRORS.values())) {
                ServerPlayer leader = server.getPlayerList().getPlayer(mt.leaderId);
                ServerPlayer sp = BatchCommand.findPlayer(server, mt.name);
                if (leader == null || leader.isRemoved() || !(sp instanceof EntityPlayerMPFake fake) || fake.isRemoved()) {
                    MIRRORS.remove(key(mt.name));
                    continue;
                }
                EntityPlayerActionPack pack = ((ServerPlayerInterface) fake).getActionPack();
                pack.look(leader.getYRot(), leader.getXRot());
                pack.setSneaking(leader.isShiftKeyDown());
                pack.setSprinting(leader.isSprinting());
                if (leader.swinging && leader.swingTime == 0) {
                    pack.start(ActionType.ATTACK, Action.once());
                }
            }
        }
    }

    private static void resetBot(MinecraftServer server, String name) {
        ServerPlayer sp = BatchCommand.findPlayer(server, name);
        if (sp instanceof EntityPlayerMPFake fake) {
            EntityPlayerActionPack pack = ((ServerPlayerInterface) fake).getActionPack();
            pack.setSneaking(false);
            pack.setSprinting(false);
            pack.stopAll();
        }
    }

    private record WaveTask(String name, long triggerTick) { }
    private record DanceTask(String name, int beatTicks, long startTick, boolean evenPhase) { }
    private record MirrorTask(String name, UUID leaderId) { }
}
