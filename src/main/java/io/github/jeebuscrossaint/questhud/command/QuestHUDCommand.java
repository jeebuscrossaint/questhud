package io.github.jeebuscrossaint.questhud.command;

import cc.polyfrost.oneconfig.utils.commands.annotations.Command;
import cc.polyfrost.oneconfig.utils.commands.annotations.Main;
import cc.polyfrost.oneconfig.utils.commands.annotations.SubCommand;
import io.github.jeebuscrossaint.questhud.QuestHUD;
import io.github.jeebuscrossaint.questhud.quest.QuestDefinitions;
import io.github.jeebuscrossaint.questhud.quest.QuestDefinitions.Quest;
import io.github.jeebuscrossaint.questhud.quest.QuestTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.util.ChatComponentText;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

@Command(value = QuestHUD.MODID, description = "QuestHUD settings and quest list")
public class QuestHUDCommand {

    @Main
    private void main() {
        QuestHUD.config.openGui();
    }

    @SubCommand(description = "Fetch quest progress from the Hypixel API now")
    private void refresh() {
        QuestTracker.INSTANCE.refresh(true);
        say("§7Refreshing quests...");
    }

    @SubCommand(description = "Print every active quest with its progress")
    private void list() {
        QuestTracker t = QuestTracker.INSTANCE;
        List<Quest> active = new ArrayList<>();
        for (String id : t.knownQuestIds()) {
            Quest q = QuestDefinitions.get(id);
            if (q != null && t.statusOf(q) == QuestTracker.Status.ACTIVE) active.add(q);
        }
        active.sort(Comparator.comparing((Quest q) -> q.game).thenComparing(q -> q.shortName));
        if (t.error() != null) say("§c" + t.error());
        if (t.hasData()) {
            say("§6§lChallenges today §e" + t.challengesDoneToday() + "§7/§e" + io.github.jeebuscrossaint.questhud.config.QuestHUDConfig.challengeCap);
        }
        if (active.isEmpty()) {
            say("§7No active quests.");
            return;
        }
        say("§6§lActive quests §7(" + active.size() + ")");
        String game = null;
        for (Quest q : active) {
            if (!q.game.equals(game)) {
                game = q.game;
                say("§e" + game);
            }
            StringBuilder b = new StringBuilder("  §f").append(q.shortName);
            for (QuestDefinitions.Objective o : q.objectives) {
                int v = t.objectiveValue(q, o.id);
                b.append(" §7").append(o.isBoolean() ? (v > 0 ? "§a✔" : "✖") : (v < 0 ? "?" : v) + "/" + o.target);
            }
            say(b.toString());
        }
    }

    private static void say(String msg) {
        if (Minecraft.getMinecraft().thePlayer != null) {
            Minecraft.getMinecraft().thePlayer.addChatMessage(new ChatComponentText(msg));
        }
    }
}
