package io.github.jeebuscrossaint.questhud.quest;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Decides whether a quest or challenge belongs to the mode being played.
 *
 * A game's modes come from /v2/resources/games ("Solo Lucky Block", "PVP Run",
 * "Hypixel Says", ...). They are cut into phrases: team-size words (solo,
 * doubles, teams) stand alone, filler (normal, insane, tournament) goes, and
 * what is left stays together ("lucky block", "pvp run"). A quest whose name
 * contains one of the game's phrases is tied to the modes with that phrase;
 * one that contains none ("Arcade Gamer", "SkyWars Wins") counts everywhere.
 *
 * In Arcade, TNT Games and Wool Games every challenge is named after its
 * minigame, so a challenge there is shown only in the minigame it names.
 * Everywhere else challenges work in any mode.
 */
public final class ModeMatcher {
    private static final Set<String> SIZE = new HashSet<>(Arrays.asList("solo", "double", "team", "duo", "trio", "squad"));
    private static final Set<String> FILLER = new HashSet<>(Arrays.asList(
            "normal", "insane", "mode", "tournament", "tourney", "championship", "latest", "new", "v2"));
    private static final Set<String> PER_MODE_CHALLENGES = new HashSet<>(Arrays.asList("ARCADE", "TNTGAMES", "WOOL_GAMES"));

    /** Modes /v2/resources/games leaves out or names differently from their quests and challenges. */
    private static final Map<String, Map<String, String>> EXTRA = new HashMap<>();
    /** Per-game word swaps, applied after stemming. SkyWars renamed Doubles to Teams. */
    private static final Map<String, Map<String, String>> SYNONYMS = new HashMap<>();

    static {
        Map<String, String> arcade = new HashMap<>();
        arcade.put("DROPPER", "Dropper");
        arcade.put("HOLE_IN_THE_WALL", "Hole in the Wall");
        arcade.put("FARM_HUNT", "Farm Hunt");
        arcade.put("MINI_WALLS", "Mini Walls");
        arcade.put("PIXEL_PARTY", "Pixel Party");
        arcade.put("THROW_OUT", "Throw Out");
        arcade.put("DEFENDER", "Creeper Attack");
        EXTRA.put("ARCADE", arcade);
        Map<String, String> tnt = new HashMap<>();
        tnt.put("CAPTURE", "TNT Wizards");
        tnt.put("PVPRUN", "PVP Run");
        tnt.put("TNTAG", "TNT Tag");
        tnt.put("TNTRUN", "TNT Run");
        tnt.put("BOWSPLEEF", "Bow Spleef");
        EXTRA.put("TNTGAMES", tnt);

        Map<String, String> skywars = new HashMap<>();
        skywars.put("MINI_NORMAL", "Mini");
        skywars.put("MINI_INSANE", "Mini");
        EXTRA.put("SKYWARS", skywars);

        Map<String, String> sw = new HashMap<>();
        sw.put("team", "double");
        SYNONYMS.put("SKYWARS", sw);
    }

    /** rawGameType -> mode key -> display name. */
    private static volatile Map<String, Map<String, String>> modes = Collections.emptyMap();

    private ModeMatcher() {
    }

    // ---- loading ----

    public static void load(File cache) {
        try {
            HypixelApi.Response r = HypixelApi.get("resources/games", null);
            if (r.code == 200 && parse(r.body)) {
                cache.getParentFile().mkdirs();
                Files.write(cache.toPath(), r.body.getBytes(StandardCharsets.UTF_8));
                return;
            }
        } catch (Exception ignored) {
            // offline or API down; use the cache below
        }
        try {
            if (cache.isFile()) parse(new String(Files.readAllBytes(cache.toPath()), StandardCharsets.UTF_8));
        } catch (Exception ignored) {
        }
    }

    private static boolean parse(String json) {
        JsonObject root = new JsonParser().parse(json).getAsJsonObject();
        if (!root.has("games")) return false;
        Map<String, Map<String, String>> out = new HashMap<>();
        for (Map.Entry<String, JsonElement> g : root.getAsJsonObject("games").entrySet()) {
            Map<String, String> names = new HashMap<>();
            JsonObject game = g.getValue().getAsJsonObject();
            if (game.has("modeNames")) {
                for (Map.Entry<String, JsonElement> m : game.getAsJsonObject("modeNames").entrySet()) {
                    names.put(m.getKey().toUpperCase(Locale.ROOT), m.getValue().getAsString());
                }
            }
            out.put(g.getKey().toUpperCase(Locale.ROOT), names);
        }
        modes = out;
        return true;
    }

    // ---- the current mode ----

    /** Where the player is, reduced to what matching needs. */
    public static final class Place {
        public final String game;
        /** Null in a lobby or when unknown: then nothing is filtered by mode. */
        public final String mode;
        public final String modeName;

        Place(String game, String mode, String modeName) {
            this.game = game;
            this.mode = mode;
            this.modeName = modeName;
        }
    }

    public static Place place(String rawGameType, String rawMode) {
        String game = rawGameType == null ? "" : rawGameType.toUpperCase(Locale.ROOT);
        String mode = rawMode == null ? null : rawMode.toUpperCase(Locale.ROOT);
        // Older locraw reports Dropper as its own game.
        if ("DROPPER".equals(game)) {
            game = "ARCADE";
            if (mode == null || "LOBBY".equals(mode)) mode = "DROPPER";
        }
        if (mode == null || mode.isEmpty() || "LOBBY".equals(mode)) return new Place(game, null, null);
        return new Place(game, mode, displayName(game, mode));
    }

    private static String displayName(String game, String mode) {
        Map<String, String> extra = EXTRA.get(game);
        if (extra != null && extra.containsKey(mode)) return extra.get(mode);
        Map<String, String> m = modes.get(game);
        if (m != null && m.containsKey(mode)) return m.get(mode);
        // Unlisted mode: its key is usually readable (ZOMBIES_DEAD_END).
        return titleCase(mode);
    }

    // ---- matching ----

    public static boolean questFits(Place p, QuestDefinitions.Quest q) {
        if (p.mode == null) return true;
        List<String> tied = phrasesIn(p.game, q.shortName + " " + q.description);
        if (tied.isEmpty()) return true;
        return anyMatch(p.game, tied, currentPhrases(p));
    }

    public static boolean challengeFits(Place p, ChallengeDefinitions.Challenge c) {
        if (p.mode == null || !PER_MODE_CHALLENGES.contains(p.game)) return true;
        String name = normalize(p.game, c.name);
        for (String cur : wholeNames(p)) {
            if (related(name, cur)) return true;
        }
        return false;
    }

    private static boolean anyMatch(String game, List<String> tied, Set<String> current) {
        for (String t : tied) {
            for (String c : current) {
                if (related(t, c)) return true;
            }
        }
        return false;
    }

    /** Equal, or one is the other plus more words ("zombie" vs "zombie dead end"). */
    private static boolean related(String a, String b) {
        return a.equals(b) || b.startsWith(a + " ") || a.startsWith(b + " ");
    }

    private static Set<String> currentPhrases(Place p) {
        Set<String> out = new LinkedHashSet<>(split(normalize(p.game, p.modeName)));
        out.addAll(split(normalize(p.game, p.mode.replace('_', ' '))));
        return out;
    }

    /** The mode as whole names, for minigame challenges. */
    private static List<String> wholeNames(Place p) {
        List<String> out = new ArrayList<>();
        out.add(stripFiller(normalize(p.game, p.modeName)));
        out.add(stripFiller(normalize(p.game, p.mode.replace('_', ' '))));
        return out;
    }

    /** The game's mode phrases that occur in {@code text}, longest first, each word used once. */
    private static List<String> phrasesIn(String game, String text) {
        List<String> vocab = new ArrayList<>(vocabulary(game));
        vocab.sort((a, b) -> b.length() - a.length());
        String t = " " + normalize(game, text) + " ";
        List<String> found = new ArrayList<>();
        for (String v : vocab) {
            String needle = " " + v + " ";
            if (t.contains(needle)) {
                found.add(v);
                t = t.replace(needle, " | ");
            }
        }
        return found;
    }

    private static Set<String> vocabulary(String game) {
        Set<String> vocab = new HashSet<>(SIZE);
        Map<String, String> m = modes.get(game);
        if (m != null) {
            for (String name : m.values()) vocab.addAll(split(normalize(game, name)));
        }
        Map<String, String> extra = EXTRA.get(game);
        if (extra != null) {
            for (String name : extra.values()) vocab.addAll(split(normalize(game, name)));
        }
        vocab.remove("");
        return vocab;
    }

    /** "solo lucky block" -> [solo, lucky block]; filler words dropped. */
    private static List<String> split(String normalized) {
        List<String> out = new ArrayList<>();
        StringBuilder cur = new StringBuilder();
        for (String w : normalized.split(" ")) {
            if (w.isEmpty() || FILLER.contains(w)) {
                flush(cur, out);
            } else if (SIZE.contains(w)) {
                flush(cur, out);
                out.add(w);
            } else {
                if (cur.length() > 0) cur.append(' ');
                cur.append(w);
            }
        }
        flush(cur, out);
        return out;
    }

    private static void flush(StringBuilder cur, List<String> out) {
        if (cur.length() > 0) {
            out.add(cur.toString());
            cur.setLength(0);
        }
    }

    private static String stripFiller(String normalized) {
        StringBuilder b = new StringBuilder();
        for (String w : normalized.split(" ")) {
            if (w.isEmpty() || FILLER.contains(w)) continue;
            if (b.length() > 0) b.append(' ');
            b.append(w);
        }
        return b.toString();
    }

    /** Lowercase words, punctuation gone, plurals folded, per-game synonyms applied. */
    static String normalize(String game, String s) {
        if (s == null) return "";
        Map<String, String> syn = SYNONYMS.getOrDefault(game, Collections.emptyMap());
        StringBuilder b = new StringBuilder();
        for (String w : s.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]+", " ").trim().split(" ")) {
            if (w.isEmpty()) continue;
            if (w.length() > 3 && w.endsWith("s") && !w.endsWith("ss")) w = w.substring(0, w.length() - 1);
            w = syn.getOrDefault(w, w);
            if (b.length() > 0) b.append(' ');
            b.append(w);
        }
        return b.toString();
    }

    private static String titleCase(String key) {
        StringBuilder b = new StringBuilder();
        for (String w : key.toLowerCase(Locale.ROOT).split("_")) {
            if (w.isEmpty()) continue;
            if (b.length() > 0) b.append(' ');
            b.append(Character.toUpperCase(w.charAt(0))).append(w.substring(1));
        }
        return b.toString();
    }
}
