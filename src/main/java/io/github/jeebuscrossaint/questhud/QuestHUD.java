package io.github.jeebuscrossaint.questhud;

import cc.polyfrost.oneconfig.events.EventManager;
import cc.polyfrost.oneconfig.utils.Multithreading;
import cc.polyfrost.oneconfig.utils.commands.CommandManager;
import io.github.jeebuscrossaint.questhud.command.QuestHUDCommand;
import io.github.jeebuscrossaint.questhud.config.QuestHUDConfig;
import io.github.jeebuscrossaint.questhud.quest.ChallengeDefinitions;
import io.github.jeebuscrossaint.questhud.quest.ModeMatcher;
import io.github.jeebuscrossaint.questhud.quest.QuestDefinitions;
import io.github.jeebuscrossaint.questhud.quest.QuestTracker;
import net.minecraft.client.Minecraft;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.event.FMLInitializationEvent;

import java.io.File;

@Mod(modid = QuestHUD.MODID, name = QuestHUD.NAME, version = QuestHUD.VERSION, clientSideOnly = true)
public class QuestHUD {
    // Filled in from gradle.properties by blossom at build time.
    public static final String MODID = "@ID@";
    public static final String NAME = "@NAME@";
    public static final String VERSION = "@VER@";

    public static QuestHUDConfig config;

    @Mod.EventHandler
    public void onInit(FMLInitializationEvent event) {
        config = new QuestHUDConfig();
        CommandManager.INSTANCE.registerCommand(new QuestHUDCommand());
        EventManager.INSTANCE.register(QuestTracker.INSTANCE);

        // Quest names, objectives and rewards come from a public endpoint that
        // needs no key; cached so the HUD still works when the API is down.
        File dir = new File(Minecraft.getMinecraft().mcDataDir, "config/questhud");
        Multithreading.runAsync(() -> QuestDefinitions.load(new File(dir, "quests.json")));
        Multithreading.runAsync(() -> ChallengeDefinitions.load(new File(dir, "challenges.json")));
        Multithreading.runAsync(() -> ModeMatcher.load(new File(dir, "games.json")));
    }
}
