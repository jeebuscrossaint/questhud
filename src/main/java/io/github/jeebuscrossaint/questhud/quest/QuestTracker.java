package io.github.jeebuscrossaint.questhud.quest;

import cc.polyfrost.oneconfig.events.event.ChatReceiveEvent;
import cc.polyfrost.oneconfig.events.event.LocrawEvent;
import cc.polyfrost.oneconfig.events.event.Stage;
import cc.polyfrost.oneconfig.events.event.TickEvent;
import cc.polyfrost.oneconfig.libs.eventbus.Subscribe;
import cc.polyfrost.oneconfig.utils.Multithreading;
import cc.polyfrost.oneconfig.utils.hypixel.HypixelUtils;
import cc.polyfrost.oneconfig.utils.hypixel.LocrawInfo;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import io.github.jeebuscrossaint.questhud.config.QuestHUDConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.util.EnumChatFormatting;

import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Keeps the player's quest progress. The Hypixel API is the source of truth;
 * chat fills in activations between fetches (and is all there is without a key).
 */
public final class QuestTracker {
    public static final QuestTracker INSTANCE = new QuestTracker();

    public enum Status { ACTIVE, COMPLETED, INACTIVE }

    public static final class Progress {
        public final Map<String, Integer> objectives;
        public final boolean active;
        public final long lastCompleted;

        Progress(Map<String, Integer> objectives, boolean active, long lastCompleted) {
            this.objectives = objectives;
            this.active = active;
            this.lastCompleted = lastCompleted;
        }
    }

    private static final Pattern ACTIVATED =
            Pattern.compile("^Automatically activated: ((?:Daily|Weekly|Monthly) Quest: .+)$");
    /** The API lags a few seconds behind the game; wait before asking. */
    private static final long SETTLE_SECONDS = 4;
    /** Floor between automatic fetches, whatever triggers them. */
    private static final long MIN_GAP_MS = 15_000;

    private volatile Map<String, Progress> progress = Collections.emptyMap();
    /** Day bucket (day_a..day_l) to challenge id to completions that day. */
    private volatile Map<String, Map<String, Integer>> challengeDays = Collections.emptyMap();
    private final Set<String> chatActivated = ConcurrentHashMap.newKeySet();
    private final AtomicBoolean fetching = new AtomicBoolean();
    private volatile long lastFetch;
    private volatile long lastAttempt;
    private volatile String error;
    private int ticks;

    private QuestTracker() {
    }

    // ---- queries used by the HUD and command ----

    public Status statusOf(QuestDefinitions.Quest q) {
        Progress p = progress.get(q.id);
        long start = Resets.periodStart(q.period, System.currentTimeMillis());
        if (p != null && p.lastCompleted > 0 && (q.period == QuestDefinitions.Period.ONCE || p.lastCompleted >= start)) {
            return Status.COMPLETED;
        }
        if ((p != null && p.active) || chatActivated.contains(q.id)) return Status.ACTIVE;
        return Status.INACTIVE;
    }

    /** Current objective count, or -1 when unknown (no API data yet). */
    public int objectiveValue(QuestDefinitions.Quest q, String objectiveId) {
        Progress p = progress.get(q.id);
        if (p == null || !p.active) return -1;
        Integer v = p.objectives.get(objectiveId);
        return v == null ? 0 : v;
    }

    /** Completions of this challenge today; 0 if none or unknown. */
    public int challengeDoneToday(String challengeId) {
        Map<String, Integer> today = challengeDays.get(Resets.challengeDayKey(System.currentTimeMillis()));
        if (today == null) return 0;
        Integer n = today.get(challengeId);
        return n == null ? 0 : n;
    }

    /** Challenges completed today across every game. */
    public int challengesDoneToday() {
        Map<String, Integer> today = challengeDays.get(Resets.challengeDayKey(System.currentTimeMillis()));
        if (today == null) return 0;
        int sum = 0;
        for (int n : today.values()) sum += n;
        return sum;
    }

    public Set<String> knownQuestIds() {
        Set<String> ids = new java.util.HashSet<>(progress.keySet());
        ids.addAll(chatActivated);
        return ids;
    }

    public boolean hasData() {
        return lastFetch > 0;
    }

    public long lastFetch() {
        return lastFetch;
    }

    public String error() {
        return error;
    }

    public LocrawInfo location() {
        return HypixelUtils.INSTANCE.getLocrawInfo();
    }

    // ---- fetching ----

    /** Fetch now if allowed; {@code manual} skips the spacing floor. */
    public void refresh(boolean manual) {
        if (!manual && System.currentTimeMillis() - lastAttempt < MIN_GAP_MS) return;
        if (QuestHUDConfig.apiKey == null || QuestHUDConfig.apiKey.trim().isEmpty()) {
            error = "no API key";
            return;
        }
        if (!fetching.compareAndSet(false, true)) return;
        lastAttempt = System.currentTimeMillis();
        Multithreading.runAsync(() -> {
            try {
                fetch();
            } finally {
                fetching.set(false);
            }
        });
    }

    private void refreshSoon() {
        Multithreading.schedule(() -> refresh(false), SETTLE_SECONDS, TimeUnit.SECONDS);
    }

    private void fetch() {
        String uuid = Minecraft.getMinecraft().getSession().getPlayerID().replace("-", "");
        try {
            HypixelApi.Response r = HypixelApi.get("player?uuid=" + uuid, QuestHUDConfig.apiKey.trim());
            if (r.code == 403) {
                error = "API key invalid or expired";
                return;
            }
            if (r.code == 429) {
                error = "rate limited, retrying later";
                return;
            }
            if (r.code != 200) {
                error = "API error " + r.code;
                return;
            }
            JsonObject root = new JsonParser().parse(r.body).getAsJsonObject();
            JsonElement player = root.get("player");
            Map<String, Progress> parsed = new HashMap<>();
            if (player != null && player.isJsonObject() && player.getAsJsonObject().has("quests")) {
                for (Map.Entry<String, JsonElement> e : player.getAsJsonObject().getAsJsonObject("quests").entrySet()) {
                    parsed.put(e.getKey(), parseProgress(e.getValue().getAsJsonObject()));
                }
            }
            progress = parsed;
            challengeDays = player != null && player.isJsonObject()
                    ? parseChallenges(player.getAsJsonObject().get("challenges"))
                    : Collections.emptyMap();
            // Chat activations were a stopgap; drop the ones the API has caught up on.
            chatActivated.removeIf(id -> {
                Progress p = parsed.get(id);
                return p != null && (p.active || p.lastCompleted > 0);
            });
            lastFetch = System.currentTimeMillis();
            error = null;
        } catch (Exception e) {
            error = "can't reach the Hypixel API";
        }
    }

    private static Map<String, Map<String, Integer>> parseChallenges(JsonElement el) {
        Map<String, Map<String, Integer>> days = new HashMap<>();
        if (el == null || !el.isJsonObject()) return days;
        for (Map.Entry<String, JsonElement> day : el.getAsJsonObject().entrySet()) {
            // Only the day_x buckets; all_time and anything else is not today's count.
            if (!day.getKey().startsWith("day_") || !day.getValue().isJsonObject()) continue;
            Map<String, Integer> counts = new HashMap<>();
            for (Map.Entry<String, JsonElement> c : day.getValue().getAsJsonObject().entrySet()) {
                if (c.getValue().isJsonPrimitive() && c.getValue().getAsJsonPrimitive().isNumber()) {
                    counts.put(c.getKey(), c.getValue().getAsInt());
                }
            }
            days.put(day.getKey(), counts);
        }
        return days;
    }

    private static Progress parseProgress(JsonObject q) {
        Map<String, Integer> objectives = new HashMap<>();
        boolean active = false;
        if (q.has("active") && q.get("active").isJsonObject()) {
            active = true;
            JsonObject a = q.getAsJsonObject("active");
            if (a.has("objectives") && a.get("objectives").isJsonObject()) {
                for (Map.Entry<String, JsonElement> o : a.getAsJsonObject("objectives").entrySet()) {
                    JsonElement v = o.getValue();
                    // Integer objectives hold a count; boolean ones hold true once done.
                    if (v.isJsonPrimitive() && v.getAsJsonPrimitive().isBoolean()) {
                        objectives.put(o.getKey(), v.getAsBoolean() ? 1 : 0);
                    } else if (v.isJsonPrimitive()) {
                        objectives.put(o.getKey(), v.getAsInt());
                    }
                }
            }
        }
        long last = 0;
        if (q.has("completions") && q.get("completions").isJsonArray()) {
            for (JsonElement c : q.getAsJsonArray("completions")) {
                if (c.isJsonObject() && c.getAsJsonObject().has("time")) {
                    last = Math.max(last, c.getAsJsonObject().get("time").getAsLong());
                }
            }
        }
        return new Progress(objectives, active, last);
    }

    // ---- events ----

    /** Every server switch: a game ending drops you in a lobby, which is when progress lands. */
    @Subscribe
    private void onLocraw(LocrawEvent event) {
        refreshSoon();
    }

    @Subscribe
    private void onChat(ChatReceiveEvent event) {
        String text = EnumChatFormatting.getTextWithoutFormattingCodes(event.getFullyUnformattedMessage()).trim();
        Matcher m = ACTIVATED.matcher(text);
        if (!m.matches()) return;
        List<String> games = GameMapping.questGames(location());
        QuestDefinitions.Quest q = QuestDefinitions.byName(m.group(1), games);
        if (q != null) {
            chatActivated.add(q.id);
        }
        refreshSoon();
    }

    @Subscribe
    private void onTick(TickEvent event) {
        if (event.stage != Stage.END || ++ticks % 20 != 0) return;
        if (!HypixelUtils.INSTANCE.isHypixel()) return;
        long interval = TimeUnit.MINUTES.toMillis(Math.max(1, QuestHUDConfig.refreshMinutes));
        if (System.currentTimeMillis() - lastAttempt >= interval) {
            refresh(false);
        }
    }
}
