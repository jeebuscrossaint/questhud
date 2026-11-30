package io.github.jeebuscrossaint.questhud.quest;

import cc.polyfrost.oneconfig.utils.hypixel.LocrawInfo;

import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/** Maps /locraw game types to the game keys used by the quest and challenge APIs. */
public final class GameMapping {
    private static final Map<String, List<String>> RAW = new HashMap<>();
    /** Places that are not any one game: the main lobby, limbo, SkyBlock, ... */
    private static final Set<String> HUBS = new HashSet<>(Arrays.asList(
            "MAIN", "LIMBO", "HOUSING", "SKYBLOCK", "PROTOTYPE", "REPLAY", "IDLE", "TOURNAMENT"));

    static {
        RAW.put("SKYWARS", Collections.singletonList("skywars"));
        RAW.put("BEDWARS", Collections.singletonList("bedwars"));
        RAW.put("DUELS", Collections.singletonList("duels"));
        RAW.put("ARCADE", Collections.singletonList("arcade"));
        RAW.put("DROPPER", Collections.singletonList("arcade"));
        RAW.put("BUILD_BATTLE", Collections.singletonList("buildbattle"));
        RAW.put("MURDER_MYSTERY", Collections.singletonList("murdermystery"));
        RAW.put("PIT", Collections.singletonList("pit"));
        RAW.put("UHC", Collections.singletonList("uhc"));
        // Speed UHC quests live under "uhc"; its challenges have their own key.
        RAW.put("SPEED_UHC", Arrays.asList("uhc", "speeduhc"));
        RAW.put("TNTGAMES", Collections.singletonList("tntgames"));
        RAW.put("MCGO", Collections.singletonList("mcgo"));
        RAW.put("SURVIVAL_GAMES", Collections.singletonList("hungergames"));
        RAW.put("WALLS3", Collections.singletonList("walls3"));
        RAW.put("SUPER_SMASH", Collections.singletonList("supersmash"));
        RAW.put("BATTLEGROUND", Collections.singletonList("battleground"));
        RAW.put("WOOL_GAMES", Collections.singletonList("woolgames"));
        RAW.put("VAMPIREZ", Collections.singletonList("vampirez"));
        RAW.put("PAINTBALL", Collections.singletonList("paintball"));
        RAW.put("QUAKECRAFT", Collections.singletonList("quake"));
        RAW.put("WALLS", Collections.singletonList("walls"));
        RAW.put("GINGERBREAD", Collections.singletonList("gingerbread"));
        RAW.put("ARENA", Collections.singletonList("arena"));
        RAW.put("TRUE_COMBAT", Collections.singletonList("truecombat"));
        RAW.put("SKYCLASH", Collections.singletonList("skyclash"));
        // The Classic Games lobby hosts all of these.
        RAW.put("LEGACY", Arrays.asList("arena", "gingerbread", "paintball", "quake", "vampirez", "walls"));
    }

    private GameMapping() {
    }

    /** Quest game keys for where the player is; empty in hubs or when unknown. */
    public static List<String> questGames(LocrawInfo info) {
        if (info == null || info.getRawGameType() == null) return Collections.emptyList();
        String raw = info.getRawGameType().toUpperCase(Locale.ROOT);
        if (HUBS.contains(raw)) return Collections.emptyList();
        List<String> mapped = RAW.get(raw);
        return mapped != null ? mapped : Collections.singletonList(raw.toLowerCase(Locale.ROOT));
    }

    public static boolean isHub(LocrawInfo info) {
        return info == null || info.getRawGameType() == null
                || HUBS.contains(info.getRawGameType().toUpperCase(Locale.ROOT));
    }

    /** Readable name for the HUD title. */
    public static String displayName(LocrawInfo info) {
        if (info == null) return "";
        LocrawInfo.GameType t = info.getGameType();
        if (t != null && t != LocrawInfo.GameType.UNKNOWN) return t.getServerName();
        return info.getRawGameType() == null ? "" : info.getRawGameType();
    }
}
