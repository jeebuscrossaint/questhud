package io.github.jeebuscrossaint.questhud.hud;

import cc.polyfrost.oneconfig.hud.TextHud;
import cc.polyfrost.oneconfig.utils.hypixel.HypixelUtils;
import cc.polyfrost.oneconfig.utils.hypixel.LocrawInfo;
import io.github.jeebuscrossaint.questhud.config.QuestHUDConfig;
import io.github.jeebuscrossaint.questhud.quest.ChallengeDefinitions;
import io.github.jeebuscrossaint.questhud.quest.ChallengeDefinitions.Challenge;
import io.github.jeebuscrossaint.questhud.quest.GameMapping;
import io.github.jeebuscrossaint.questhud.quest.ModeMatcher;
import io.github.jeebuscrossaint.questhud.quest.QuestDefinitions;
import io.github.jeebuscrossaint.questhud.quest.QuestDefinitions.Objective;
import io.github.jeebuscrossaint.questhud.quest.QuestDefinitions.Quest;
import io.github.jeebuscrossaint.questhud.quest.QuestTracker;
import io.github.jeebuscrossaint.questhud.quest.QuestTracker.Status;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

public class QuestListHud extends TextHud {

    public QuestListHud() {
        super(true, 5, 120);
    }

    @Override
    protected boolean shouldShow() {
        return super.shouldShow() && (!QuestHUDConfig.onlyOnHypixel || HypixelUtils.INSTANCE.isHypixel());
    }

    @Override
    protected void getLines(List<String> lines, boolean example) {
        if (example) {
            example(lines);
            return;
        }
        QuestTracker t = QuestTracker.INSTANCE;
        LocrawInfo loc = t.location();
        boolean hub = GameMapping.isHub(loc);
        List<String> games = GameMapping.questGames(loc);
        ModeMatcher.Place place = loc == null ? null : ModeMatcher.place(loc.getRawGameType(), loc.getGameMode());
        boolean byMode = QuestHUDConfig.onlyCurrentMode && !hub && place != null && place.mode != null;

        if (QuestHUDConfig.showTitle) {
            String where = hub ? "" : GameMapping.displayName(loc);
            if (byMode) where += " §8· §7" + place.modeName;
            lines.add("§6§lQuests" + (where.isEmpty() ? "" : " §7" + where));
        }

        if (!QuestDefinitions.isLoaded()) {
            lines.add("§7loading quests...");
            return;
        }

        List<Quest> shown = new ArrayList<>();
        for (String id : candidates(t, games, hub)) {
            Quest q = QuestDefinitions.get(id);
            if (q == null || !periodShown(q.period)) continue;
            if (QuestHUDConfig.onlyCurrentGame && !hub && !games.contains(q.game)) continue;
            if (byMode && games.contains(q.game) && !ModeMatcher.questFits(place, q)) continue;
            if (hub && !QuestHUDConfig.allInHubs && QuestHUDConfig.onlyCurrentGame) continue;
            Status s = t.statusOf(q);
            if (s == Status.COMPLETED && !QuestHUDConfig.showCompleted) continue;
            if (s == Status.INACTIVE && !QuestHUDConfig.showInactive) continue;
            shown.add(q);
        }
        shown.sort(Comparator
                .comparingInt((Quest q) -> rank(t.statusOf(q)))
                .thenComparingInt(q -> q.period.ordinal())
                .thenComparing(q -> q.shortName));

        for (Quest q : shown) lines.add(line(q, t.statusOf(q), t));

        if (shown.isEmpty()) {
            lines.add(t.hasData() || t.error() == null ? "§7no active quests" : "§7no quest data yet");
        }
        if (QuestHUDConfig.showChallenges && t.hasData()) {
            challenges(lines, t, hub ? java.util.Collections.<String>emptyList() : games, byMode ? place : null);
        }
        if (t.error() != null) {
            lines.add("§c" + t.error() + ("no API key".equals(t.error()) ? " §7(/questhud)" : ""));
        }
    }

    /** Quest ids worth looking at: everything known, plus the current game's when listing unstarted ones. */
    private static List<String> candidates(QuestTracker t, List<String> games, boolean hub) {
        List<String> ids = new ArrayList<>(t.knownQuestIds());
        if (QuestHUDConfig.showInactive && !hub) {
            for (String g : games) {
                for (Quest q : QuestDefinitions.forGame(g)) if (!ids.contains(q.id)) ids.add(q.id);
            }
        }
        return ids;
    }

    private static void challenges(List<String> lines, QuestTracker t, List<String> games, ModeMatcher.Place place) {
        int done = t.challengesDoneToday();
        int cap = QuestHUDConfig.challengeCap;
        String c = done >= cap ? "§a" : "§e";
        lines.add("§6§lChallenges " + c + done + "§7/" + c + cap);
        if (!QuestHUDConfig.listChallenges || done >= cap) return;
        for (String g : games) {
            for (Challenge ch : ChallengeDefinitions.forGame(g)) {
                if (place != null && !ModeMatcher.challengeFits(place, ch)) continue;
                boolean finished = t.challengeDoneToday(ch.id) > 0;
                if (finished && QuestHUDConfig.hideDoneChallenges) continue;
                StringBuilder b = new StringBuilder(finished ? "§7" + ch.name + " §a✔" : "§f" + ch.name);
                if (QuestHUDConfig.showXp && !finished && ch.xp > 0) b.append(" §8+").append(shortNumber(ch.xp));
                lines.add(b.toString());
            }
        }
    }

    private static boolean periodShown(QuestDefinitions.Period p) {
        switch (p) {
            case DAILY:
                return QuestHUDConfig.showDaily;
            case WEEKLY:
                return QuestHUDConfig.showWeekly;
            case MONTHLY:
                return QuestHUDConfig.showMonthly;
            default:
                return false;
        }
    }

    private static int rank(Status s) {
        return s == Status.ACTIVE ? 0 : s == Status.INACTIVE ? 1 : 2;
    }

    private static String line(Quest q, Status s, QuestTracker t) {
        StringBuilder b = new StringBuilder();
        if (QuestHUDConfig.showPeriodTag) {
            b.append(tagColor(q.period)).append(q.period.tag).append(" ");
        }
        switch (s) {
            case COMPLETED:
                b.append("§7").append(q.shortName).append(" §a✔");
                break;
            case INACTIVE:
                b.append("§8").append(q.shortName);
                break;
            default:
                b.append("§f").append(q.shortName).append(" ").append(progress(q, t));
        }
        if (QuestHUDConfig.showXp && q.xp > 0 && s != Status.COMPLETED) {
            b.append(" §8+").append(shortNumber(q.xp));
        }
        return b.toString();
    }

    private static String progress(Quest q, QuestTracker t) {
        List<String> parts = new ArrayList<>();
        for (Objective o : q.objectives) {
            int v = t.objectiveValue(q, o.id);
            if (o.isBoolean()) {
                parts.add(v > 0 ? "§a✔" : "§7✖");
            } else if (v < 0) {
                parts.add("§7?/" + o.target);
            } else {
                parts.add(format(Math.min(v, o.target), o.target));
            }
        }
        return String.join(" §8· ", parts);
    }

    private static String format(int v, int target) {
        String c = v >= target ? "§a" : "§e";
        switch (QuestHUDConfig.progressStyle) {
            case 1:
                return c + (target == 0 ? 0 : v * 100 / target) + "%";
            case 2: {
                int cells = 8;
                int filled = target == 0 ? 0 : Math.round((float) v * cells / target);
                StringBuilder bar = new StringBuilder("§a");
                for (int i = 0; i < cells; i++) {
                    if (i == filled) bar.append("§8");
                    bar.append('|');
                }
                return bar.append(" ").append(c).append(v).append("§7/").append(target).toString();
            }
            default:
                return c + v + "§7/" + c + target;
        }
    }

    private static String tagColor(QuestDefinitions.Period p) {
        switch (p) {
            case DAILY:
                return "§b";
            case WEEKLY:
                return "§d";
            case MONTHLY:
                return "§6";
            default:
                return "§7";
        }
    }

    private static String shortNumber(int n) {
        if (n >= 1000) {
            double k = n / 1000.0;
            return (k == Math.floor(k) ? String.valueOf((int) k) : String.format("%.1f", k)) + "k xp";
        }
        return n + " xp";
    }

    /** What the HUD editor shows, so it can be placed without being in a game. */
    private static void example(List<String> lines) {
        if (QuestHUDConfig.showTitle) lines.add("§6§lQuests §7SkyWars");
        String d = QuestHUDConfig.showPeriodTag ? "§bD " : "";
        String w = QuestHUDConfig.showPeriodTag ? "§dW " : "";
        lines.add(d + "§fSkyWars Solo Wins " + format(1, 3));
        lines.add(w + "§fSkyWars Kills " + format(87, 150));
        if (QuestHUDConfig.showCompleted) lines.add(d + "§7Mini SkyWars Wins §a✔");
        if (QuestHUDConfig.showChallenges) {
            lines.add("§6§lChallenges §e3§7/§e" + QuestHUDConfig.challengeCap);
            if (QuestHUDConfig.listChallenges) {
                lines.add("§7Rush §a✔");
                lines.add("§fFeeding the Void");
            }
        }
    }
}
