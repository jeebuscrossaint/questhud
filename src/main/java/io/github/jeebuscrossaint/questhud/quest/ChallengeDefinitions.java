package io.github.jeebuscrossaint.questhud.quest;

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
import java.util.Map;

/** Every challenge Hypixel defines, from /v2/resources/challenges. */
public final class ChallengeDefinitions {

    public static final class Challenge {
        /** e.g. SKYWARS__rush_challenge, the key used in player data. */
        public final String id;
        public final String game;
        public final String name;
        public final int xp;

        Challenge(String id, String game, String name, int xp) {
            this.id = id;
            this.game = game;
            this.name = name.replaceFirst(" Challenge$", "");
            this.xp = xp;
        }
    }

    private static volatile Map<String, List<Challenge>> byGame = Collections.emptyMap();

    private ChallengeDefinitions() {
    }

    public static List<Challenge> forGame(String game) {
        List<Challenge> l = byGame.get(game);
        return l == null ? Collections.emptyList() : l;
    }

    /** Fetches fresh definitions, falling back to the cached copy. */
    public static void load(File cache) {
        try {
            HypixelApi.Response r = HypixelApi.get("resources/challenges", null);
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
        if (!root.has("challenges")) return false;
        Map<String, List<Challenge>> games = new HashMap<>();
        for (Map.Entry<String, JsonElement> game : root.getAsJsonObject("challenges").entrySet()) {
            List<Challenge> list = new ArrayList<>();
            for (JsonElement e : game.getValue().getAsJsonArray()) {
                JsonObject c = e.getAsJsonObject();
                int xp = 0;
                if (c.has("rewards")) {
                    for (JsonElement r : c.getAsJsonArray("rewards")) {
                        JsonObject o = r.getAsJsonObject();
                        if ("MultipliedExperienceReward".equals(o.get("type").getAsString()) && o.has("amount")) {
                            xp = o.get("amount").getAsInt();
                        }
                    }
                }
                list.add(new Challenge(c.get("id").getAsString(), game.getKey(), c.get("name").getAsString(), xp));
            }
            games.put(game.getKey(), list);
        }
        byGame = games;
        return !games.isEmpty();
    }
}
