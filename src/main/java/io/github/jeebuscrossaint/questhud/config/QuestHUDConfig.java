package io.github.jeebuscrossaint.questhud.config;

import cc.polyfrost.oneconfig.config.Config;
import cc.polyfrost.oneconfig.config.annotations.Button;
import cc.polyfrost.oneconfig.config.annotations.Dropdown;
import cc.polyfrost.oneconfig.config.annotations.HUD;
import cc.polyfrost.oneconfig.config.annotations.HypixelKey;
import cc.polyfrost.oneconfig.config.annotations.Info;
import cc.polyfrost.oneconfig.config.annotations.Slider;
import cc.polyfrost.oneconfig.config.annotations.Switch;
import cc.polyfrost.oneconfig.config.annotations.Text;
import cc.polyfrost.oneconfig.config.data.InfoType;
import cc.polyfrost.oneconfig.config.data.Mod;
import cc.polyfrost.oneconfig.config.data.ModType;
import cc.polyfrost.oneconfig.utils.NetworkUtils;
import io.github.jeebuscrossaint.questhud.QuestHUD;
import io.github.jeebuscrossaint.questhud.hud.QuestListHud;
import io.github.jeebuscrossaint.questhud.quest.QuestTracker;

public class QuestHUDConfig extends Config {

    // ---- HUD ----

    @HUD(name = "Quest HUD", category = "HUD")
    public QuestListHud hud = new QuestListHud();

    // ---- API ----

    @Info(text = "Progress counts come from the Hypixel API. Make a key at developer.hypixel.net and paste it below.",
            type = InfoType.INFO, size = 2, category = "General", subcategory = "Hypixel API")
    private boolean apiInfo;

    @HypixelKey
    @Text(name = "API Key", placeholder = "xxxxxxxx-xxxx-xxxx-xxxx-xxxxxxxxxxxx", secure = true, size = 2,
            category = "General", subcategory = "Hypixel API")
    public static String apiKey = "";

    @Button(name = "Get a key", text = "Open site", category = "General", subcategory = "Hypixel API")
    private Runnable openDevSite = () -> NetworkUtils.browseLink("https://developer.hypixel.net/dashboard");

    @Button(name = "Refresh quests now", text = "Refresh", category = "General", subcategory = "Hypixel API")
    private Runnable refreshNow = () -> QuestTracker.INSTANCE.refresh(true);

    @Slider(name = "Auto refresh (minutes)", min = 1, max = 15, step = 1,
            description = "Also refreshes on every server switch, so this only matters during long games.",
            category = "General", subcategory = "Hypixel API")
    public static int refreshMinutes = 3;

    // ---- what to show ----

    @Switch(name = "Only the current game", description = "In a game or its lobby, list that game's quests only.",
            category = "General", subcategory = "Which quests")
    public static boolean onlyCurrentGame = true;

    @Switch(name = "Only the current mode",
            description = "Inside a game, hide quests and minigame challenges for its other modes (Dropper shows Dropper and general Arcade ones). Game lobbies still show everything for that game.",
            category = "General", subcategory = "Which quests")
    public static boolean onlyCurrentMode = true;

    @Switch(name = "Everything in the main lobby", description = "In hubs (main lobby, limbo, SkyBlock), list every active quest.",
            category = "General", subcategory = "Which quests")
    public static boolean allInHubs = true;

    @Switch(name = "Daily", category = "General", subcategory = "Which quests")
    public static boolean showDaily = true;

    @Switch(name = "Weekly", category = "General", subcategory = "Which quests")
    public static boolean showWeekly = true;

    @Switch(name = "Monthly", category = "General", subcategory = "Which quests")
    public static boolean showMonthly = true;

    @Switch(name = "Completed quests", description = "Keep finished quests on the HUD until they reset.",
            category = "General", subcategory = "Which quests")
    public static boolean showCompleted = true;

    @Switch(name = "Quests not started", description = "Also list quests you have not activated yet.",
            category = "General", subcategory = "Which quests")
    public static boolean showInactive = false;

    // ---- challenges ----

    @Switch(name = "Challenges", description = "How many of today's challenges you have used.",
            category = "General", subcategory = "Challenges")
    public static boolean showChallenges = true;

    @Switch(name = "List the game's challenges", description = "Each challenge for the current game, ticked once done today.",
            category = "General", subcategory = "Challenges")
    public static boolean listChallenges = true;

    @Switch(name = "Hide challenges done today", category = "General", subcategory = "Challenges")
    public static boolean hideDoneChallenges = false;

    @Slider(name = "Daily challenge cap", min = 1, max = 30, step = 1,
            description = "Hypixel's per-day challenge limit. 10 at the time of writing.",
            category = "General", subcategory = "Challenges")
    public static int challengeCap = 10;

    // ---- look ----

    @Dropdown(name = "Progress style", options = {"3/5", "60%", "Bar"}, category = "General", subcategory = "Look")
    public static int progressStyle = 0;

    @Switch(name = "Title", category = "General", subcategory = "Look")
    public static boolean showTitle = true;

    @Switch(name = "XP reward", description = "Base network XP, before rank and event multipliers.",
            category = "General", subcategory = "Look")
    public static boolean showXp = false;

    @Switch(name = "Period tag", description = "D / W / M in front of each quest.", category = "General", subcategory = "Look")
    public static boolean showPeriodTag = true;

    @Switch(name = "Only on Hypixel", category = "General", subcategory = "Look")
    public static boolean onlyOnHypixel = true;

    public QuestHUDConfig() {
        super(new Mod(QuestHUD.NAME, ModType.HYPIXEL), QuestHUD.MODID + ".json");
        initialize();
        addListener("apiKey", () -> QuestTracker.INSTANCE.refresh(true));
    }
}
