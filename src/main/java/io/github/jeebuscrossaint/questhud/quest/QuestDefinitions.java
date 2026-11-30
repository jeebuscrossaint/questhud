package io.github.jeebuscrossaint.questhud.quest;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** Every quest Hypixel defines, from /v2/resources/quests. */
public final class QuestDefinitions {

    public enum Period {
        DAILY("D"), WEEKLY("W"), MONTHLY("M"), ONCE("Q");

        public final String tag;

        Period(String tag) {
            this.tag = tag;
        }
    }

    public static final class Objective {
        public final String id;
        /** 0 for a yes/no objective. */
        public final int target;

        Objective(String id, int target) {
            this.id = id;
            this.target = target;
        }

        public boolean isBoolean() {
            return target == 0;
        }
    }

    public static final class Quest {
        public final String id;
        public final String game;
        public final String name;
        public final String shortName;
        public final String description;
        public final Period period;
        public final List<Objective> objectives;
        /** Network XP before multipliers. */
        public final int xp;

        Quest(String id, String game, String name, String description, Period period, List<Objective> objectives, int xp) {
            this.id = id;
            this.game = game;
            this.name = name;
            this.shortName = name.replaceFirst("^(Daily|Weekly|Monthly) Quest: ", "");
            this.description = description;
            this.period = period;
            this.objectives = objectives;
            this.xp = xp;
        }
    }

    private static volatile Map<String, Quest> byId = Collections.emptyMap();
    /** Names repeat across games ("Daily Quest: Kills" is in five), so a list. */
    private static volatile Map<String, List<Quest>> byName = Collections.emptyMap();

    private static volatile Map<String, List<Quest>> byGame = Collections.emptyMap();

    private QuestDefinitions() {
    }

    public static Quest get(String id) {
        return byId.get(id);
    }

    /**
     * Matches the full name, e.g. "Daily Quest: SkyWars Solo Wins". When several
     * games share the name, the first one in {@code games} wins; null if the name
     * is ambiguous and none of them match.
     */
    public static Quest byName(String name, List<String> games) {
        List<Quest> matches = byName.get(name.toLowerCase(Locale.ROOT));
        if (matches == null) return null;
        if (matches.size() == 1) return matches.get(0);
        for (Quest q : matches) {
            if (games.contains(q.game)) return q;
        }
        return null;
    }

    public static List<Quest> forGame(String game) {
        List<Quest> l = byGame.get(game);
        return l == null ? Collections.emptyList() : l;
    }

    public static boolean isLoaded() {
        return !byId.isEmpty();
    }

    /** Fetches fresh definitions, falling back to the cached copy. */
    public static void load(File cache) {
        try {
            HypixelApi.Response r = HypixelApi.get("resources/quests", null);
            if (r.code == 200 && parse(r.body)) {
                cache.getParentFile().mkdirs();
                Files.write(cache.toPath(), r.body.getBytes(StandardCharsets.UTF_8));
                return;
            }
        } catch (Exception ignored) {
            // offline or API down; use the cache below
        }
        try {
            if (cache.isFile()) {
                parse(new String(Files.readAllBytes(cache.toPath()), StandardCharsets.UTF_8));
            }
        } catch (Exception ignored) {
        }
    }

    private static boolean parse(String json) {
        JsonObject root = new JsonParser().parse(json).getAsJsonObject();
        if (!root.has("quests")) return false;
        Map<String, Quest> ids = new HashMap<>();
        Map<String, List<Quest>> names = new HashMap<>();
        Map<String, List<Quest>> games = new HashMap<>();
        for (Map.Entry<String, JsonElement> game : root.getAsJsonObject("quests").entrySet()) {
            for (JsonElement e : game.getValue().getAsJsonArray()) {
                JsonObject q = e.getAsJsonObject();
                Quest quest = new Quest(
                        q.get("id").getAsString(),
                        game.getKey(),
                        q.get("name").getAsString(),
                        q.has("description") ? q.get("description").getAsString() : "",
                        period(q.getAsJsonArray("requirements")),
                        objectives(q.getAsJsonArray("objectives")),
                        xp(q.getAsJsonArray("rewards")));
                ids.put(quest.id, quest);
                games.computeIfAbsent(quest.game, k -> new ArrayList<>()).add(quest);
                names.computeIfAbsent(quest.name.toLowerCase(Locale.ROOT), k -> new ArrayList<>()).add(quest);
            }
        }
        byId = ids;
        byName = names;
        byGame = games;
        return !ids.isEmpty();
    }

    private static Period period(JsonArray requirements) {
        if (requirements != null) {
            for (JsonElement e : requirements) {
                String type = e.getAsJsonObject().get("type").getAsString();
                if (type.startsWith("Daily")) return Period.DAILY;
                if (type.startsWith("Weekly")) return Period.WEEKLY;
                if (type.startsWith("Monthly")) return Period.MONTHLY;
            }
        }
        return Period.ONCE;
    }

    private static List<Objective> objectives(JsonArray arr) {
        List<Objective> out = new ArrayList<>();
        if (arr == null) return out;
        for (JsonElement e : arr) {
            JsonObject o = e.getAsJsonObject();
            int target = o.has("integer") ? o.get("integer").getAsInt() : 0;
            out.add(new Objective(o.get("id").getAsString(), target));
        }
        return out;
    }

    private static int xp(JsonArray rewards) {
        if (rewards == null) return 0;
        for (JsonElement e : rewards) {
            JsonObject r = e.getAsJsonObject();
            if ("MultipliedExperienceReward".equals(r.get("type").getAsString()) && r.has("amount")) {
                return r.get("amount").getAsInt();
            }
        }
        return 0;
    }
}
