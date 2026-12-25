package dev.thephonemod.games;

import dev.thephonemod.Config;
import dev.thephonemod.ThePhoneMod;
import dev.thephonemod.ui.Notifications;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;
import net.minecraft.client.Minecraft;

public final class Rewards {
    public static final List<Goal> GOALS = List.of(
        new Goal("first_game", "First game", "Finish any game on the phone", 20, Cat.GAMES, "", 0),
        new Goal("stacker_100", "Line worker", "Clear 100 lines in Stacker", 60, Cat.GAMES, "", 0),
        new Goal("stacker_1000", "Line legend", "Clear 1,000 lines in Stacker", 250, Cat.GAMES, "", 0),
        new Goal("quad", "Four at once", "Clear 4 lines with one piece", 30, Cat.GAMES, "", 0),
        new Goal("tspin_double", "Spin doctor", "T-spin double in Stacker", 60, Cat.GAMES, "", 0),
        new Goal("tspin_triple", "Triple threat", "T-spin triple in Stacker", 120, Cat.GAMES, "", 0),
        new Goal("perfect_clear", "Spotless", "Perfect clear: empty the whole board", 150, Cat.GAMES, "", 0),
        new Goal("combo_5", "Chain reaction", "5 combo in Stacker", 40, Cat.GAMES, "", 0),
        new Goal("b2b_4", "Back to back to back", "4 back-to-back clears in a row", 80, Cat.GAMES, "", 0),
        new Goal("sprint_120", "Quick hands", "Sprint 40 lines in under 2 minutes", 60, Cat.GAMES, "", 0),
        new Goal("sprint_60", "Lightning", "Sprint 40 lines in under 1 minute", 250, Cat.GAMES, "", 0),
        new Goal("marathon_done", "Marathoner", "Finish all 150 lines of Marathon", 200, Cat.GAMES, "", 0),
        new Goal("blitz_30k", "Blitzed", "Score 30,000 in Blitz", 120, Cat.GAMES, "", 0),
        new Goal("battle_win", "Champion", "Win a Stacker battle", 60, Cat.GAMES, "", 0),
        new Goal("battle_wins_10", "Undefeated", "Win 10 Stacker battles", 250, Cat.GAMES, "", 0),
        new Goal("blocks_1000", "Block party", "Score 1,000 in Blocks", 30, Cat.GAMES, "", 0),
        new Goal("blocks_5000", "Block buster", "Score 5,000 in Blocks", 120, Cat.GAMES, "", 0),
        new Goal("blocks_lines_100", "Clean sweep", "Clear 100 lines in Blocks", 80, Cat.GAMES, "", 0),
        new Goal("snake_10", "Snack time", "Eat 10 apples in one Snake game", 30, Cat.GAMES, "", 0),
        new Goal("snake_30", "Long boi", "Eat 30 apples in one Snake game", 120, Cat.GAMES, "", 0),
        new Goal("snake_gold", "Golden", "Eat a golden apple in Snake", 40, Cat.GAMES, "", 0),
        new Goal("snake_500", "Orchard", "Eat 500 apples in Snake", 150, Cat.GAMES, "", 0),
        new Goal("flap_10", "Taking off", "Fly past 10 pillars in Chicken Flap", 40, Cat.GAMES, "", 0),
        new Goal("flap_40", "Frequent flyer", "Fly past 40 pillars in Chicken Flap", 150, Cat.GAMES, "", 0),
        new Goal("flap_egg", "Golden egg", "Grab a golden egg in Chicken Flap", 40, Cat.GAMES, "", 0),
        new Goal("run_1000", "Rail rider", "Run 1,000 m in one Mine Dash run", 80, Cat.GAMES, "", 0),
        new Goal("run_emeralds", "Emerald hoard", "Pick up 300 emeralds in Mine Dash", 120, Cat.GAMES, "", 0),
        new Goal("siege_win", "Holding the line", "Beat a level of Mob Siege", 40, Cat.GAMES, "", 0),
        new Goal("siege_hard", "Fortress", "Beat a Hard or Expert level of Mob Siege", 150, Cat.GAMES, "", 0),
        new Goal("siege_all", "Siege master", "Beat all six levels of Mob Siege", 300, Cat.GAMES, "", 0),
        new Goal("blogger", "Blogger", "Publish a blog post", 25, Cat.SOCIAL, "", 0),
        new Goal("collector", "Collector", "Own 10 cosmetics", 150, Cat.STYLE, "", 0),
        new Goal("digger_descend", "Going deeper", "Descend in Gem Digger for relics", 50, Cat.GAMES, "", 0),
        new Goal("digger_relics", "Relic hoard", "Hold 1,000 relics in Gem Digger", 200, Cat.GAMES, "", 0),
        new Goal("digger_heart", "Heart of the World", "Reach the end of Gem Digger", 500, Cat.GAMES, "", 0),
        new Goal("text_1", "Say hi", "Send your first text", 10, Cat.SOCIAL, "texts", 1),
        new Goal("text_100", "Chatterbox", "Send 100 texts", 60, Cat.SOCIAL, "texts", 100),
        new Goal("text_1000", "Never stops typing", "Send 1,000 texts", 250, Cat.SOCIAL, "texts", 1000),
        new Goal("photo_text", "Worth a thousand words", "Send a photo in Messages", 20, Cat.SOCIAL, "photo_texts", 1),
        new Goal("group_1", "Squad", "Start a group chat", 25, Cat.SOCIAL, "groups", 1),
        new Goal("friends_5", "Popular", "Have 5 contacts", 50, Cat.SOCIAL, "contacts", 5),
        new Goal("mine_post", "Creator", "Post a video on Mine", 40, Cat.SOCIAL, "mine_posts", 1),
        new Goal("mine_50", "Down the shaft", "Watch 50 videos on Mine", 50, Cat.SOCIAL, "mine_views", 50),
        new Goal("call_1", "Ring ring", "Make a phone call", 15, Cat.CALLS, "calls", 1),
        new Goal("ft_1", "Face to face", "Make a FaceTime call", 20, Cat.CALLS, "facetimes", 1),
        new Goal("call_min_60", "Long distance", "Spend an hour on calls", 100, Cat.CALLS, "call_minutes", 60),
        new Goal("call_min_600", "On the line", "Spend 10 hours on calls", 400, Cat.CALLS, "call_minutes", 600),
        new Goal("call_group", "Party line", "Join a group call", 30, Cat.CALLS, "group_calls", 1),
        new Goal("ft_share", "Look at this", "Share your screen on FaceTime", 25, Cat.CALLS, "screen_shares", 1),
        new Goal("snapshot_1", "Say cheese", "Take a photo", 10, Cat.CAMERA, "photos", 1),
        new Goal("snapshot_50", "Photographer", "Take 50 photos", 80, Cat.CAMERA, "photos", 50),
        new Goal("snapshot_500", "Exhibition", "Take 500 photos", 300, Cat.CAMERA, "photos", 500),
        new Goal("selfie_10", "Good side", "Take 10 selfies", 40, Cat.CAMERA, "selfies", 10),
        new Goal("film_1", "Action!", "Record a video", 20, Cat.CAMERA, "films", 1),
        new Goal("yt_1", "First watch", "Watch a video on YouTube", 10, Cat.MEDIA, "yt_videos", 1),
        new Goal("yt_50", "Binge", "Watch 50 videos on YouTube", 80, Cat.MEDIA, "yt_videos", 50),
        new Goal("yt_shorts_100", "One more", "Watch 100 Shorts", 60, Cat.MEDIA, "yt_shorts", 100),
        new Goal("music_1", "Play it", "Play a song in Music", 10, Cat.MEDIA, "songs", 1),
        new Goal("music_100", "On repeat", "Play 100 songs in Music", 100, Cat.MEDIA, "songs", 100),
        new Goal("stream_1", "Going live", "Go live on Mitch", 50, Cat.MEDIA, "streams", 1),
        new Goal("art_1", "Pixel artist", "Save or share a drawing from Pixel", 25, Cat.APPS, "art_posts", 1),
        new Goal("pet_1", "New best friend", "Adopt a pet", 15, Cat.APPS, "pets", 1),
        new Goal("pet_20", "Well fed", "Feed your pet 20 times", 60, Cat.APPS, "pet_meals", 20),
        new Goal("alarm_1", "Early bird", "Set an alarm", 10, Cat.APPS, "alarms", 1),
        new Goal("note_1", "Noted", "Write a note", 10, Cat.APPS, "notes", 1),
        new Goal("web_1", "Surfing", "Open a page in the browser", 10, Cat.APPS, "pages", 1),
        new Goal("share_1", "Here I am", "Share where you are with a friend", 20, Cat.APPS, "shares", 1),
        new Goal("join_1", "Drop in", "Join a friend's server from Share", 40, Cat.APPS, "joins", 1),
        new Goal("folder_1", "Tidy phone", "Make a folder on your home screen", 15, Cat.APPS, "folders", 1),
        new Goal("unlock_100", "Always checking", "Unlock your phone 100 times", 50, Cat.APPS, "unlocks", 100),
        new Goal("days_7", "Week one", "Use your phone on 7 different days", 70, Cat.APPS, "days", 7),
        new Goal("days_30", "Can't put it down", "Use your phone on 30 different days", 300, Cat.APPS, "days", 30),
        new Goal("case_build", "Case maker", "Build your own case", 25, Cat.STYLE, "cases_built", 1),
        new Goal("charm_two", "Double dangle", "Hang two charms at once", 30, Cat.STYLE, "two_charms", 1),
        new Goal("daily_1", "Daily driver", "Finish all three daily goals in a day", 40, Cat.DAILY, "daily_sweeps", 1),
        new Goal("daily_10", "Routine", "Finish all three daily goals on 10 days", 250, Cat.DAILY, "daily_sweeps", 10)
    );

    private Rewards() {
    }

    public static Goal goal(String id) {
        for (Goal g : GOALS) {
            if (g.id().equals(id)) {
                return g;
            }
        }

        return null;
    }

    public static boolean done(String id) {
        return Config.goalsDone.contains(id);
    }

    public static void reach(String id) {
        Goal g = goal(id);
        if (g != null && Config.goalsDone.add(id)) {
            Config.coins = Config.coins + g.coins();
            Config.coinsEarned = Config.coinsEarned + g.coins();
            Config.save();
            ThePhoneMod.ui().notifications.post(Notifications.Kind.REWARD, "Goal: " + g.title(), "+" + g.coins() + " coins", "goal:" + id);
            ThePhoneMod.playClick(1.8F);
        }
    }

    public static void earn(int coins) {
        if (coins > 0) {
            Config.coins += coins;
            Config.coinsEarned += coins;
            Config.save();
        }
    }

    public static void spend(int coins) {
        Config.coins = Math.max(0, Config.coins - coins);
        Config.save();
    }

    public static void onClear(StackerGame.Clear c, StackerGame g) {
        if (c.lines() == 4) {
            reach("quad");
        }

        if (c.tspin() && !c.mini() && c.lines() == 2) {
            reach("tspin_double");
        }

        if (c.tspin() && !c.mini() && c.lines() == 3) {
            reach("tspin_triple");
        }

        if (c.perfect()) {
            reach("perfect_clear");
        }

        if (c.combo() >= 5) {
            reach("combo_5");
        }

        if (c.lines() > 0) {
            Config.stackerLines = Config.stackerLines + c.lines();
            if (Config.stackerLines >= 100L) {
                reach("stacker_100");
            }

            if (Config.stackerLines >= 1000L) {
                reach("stacker_1000");
            }

            int run = 0;
            List<StackerGame.Clear> all = g.clears();

            for (int i = all.size() - 1; i >= 0 && all.get(i).b2b(); i--) {
                run++;
            }

            if (run >= 3) {
                reach("b2b_4");
            }
        }
    }

    public static int stackerOver(StackerGame g) {
        Config.gamesPlayed++;
        count("games");
        reach("first_game");
        int coins = g.lines() + (int)Math.min(200L, g.score() / 1000L);
        switch (g.mode) {
            case SPRINT:
                if (g.won()) {
                    int ms = (int)g.elapsed();
                    if (Config.stackerSprintBest == 0 || ms < Config.stackerSprintBest) {
                        Config.stackerSprintBest = ms;
                    }

                    coins += 20;
                    if (ms < 120000) {
                        reach("sprint_120");
                    }

                    if (ms < 60000) {
                        reach("sprint_60");
                    }
                }
                break;
            case MARATHON:
                Config.stackerMarathonBest = (int)Math.max(Config.stackerMarathonBest, Math.min(2147483647L, g.score()));
                if (g.won()) {
                    coins += 50;
                    reach("marathon_done");
                }
                break;
            case BLITZ:
                Config.stackerBlitzBest = (int)Math.max(Config.stackerBlitzBest, Math.min(2147483647L, g.score()));
                if (g.score() >= 30000L) {
                    reach("blitz_30k");
                }
            case BATTLE:
        }

        earn(coins);
        Config.save();
        return coins;
    }

    public static void battleOver(int place, int players) {
        Config.gamesPlayed++;
        count("games");
        reach("first_game");
        int coins = 5 + (players - place) * 5;
        if (place == 1) {
            Config.stackerWins++;
            coins += 25;
            reach("battle_win");
            if (Config.stackerWins >= 10) {
                reach("battle_wins_10");
            }
        }

        earn(coins);
        ThePhoneMod.ui().toast("+" + coins + " coins");
    }

    public static void onBlocksLines(int lines) {
        Config.blocksLines += lines;
        if (Config.blocksLines >= 100L) {
            reach("blocks_lines_100");
        }
    }

    public static int blocksOver(int score) {
        Config.gamesPlayed++;
        count("games");
        reach("first_game");
        if (score >= 1000) {
            reach("blocks_1000");
        }

        if (score >= 5000) {
            reach("blocks_5000");
        }

        int coins = 2 + score / 100;
        earn(coins);
        return coins;
    }

    public static int snakeOver(SnakeGame g) {
        Config.gamesPlayed++;
        count("games");
        reach("first_game");
        Config.snakeApples = Config.snakeApples + g.apples();
        Config.snakeBest = Math.max(Config.snakeBest, g.score());
        if (g.apples() >= 10) {
            reach("snake_10");
        }

        if (g.apples() >= 30) {
            reach("snake_30");
        }

        if (g.goldEaten() > 0) {
            reach("snake_gold");
        }

        if (Config.snakeApples >= 500) {
            reach("snake_500");
        }

        int coins = 1 + g.apples() + g.score() / 100;
        earn(coins);
        Config.save();
        return coins;
    }

    public static int flapOver(FlapGame g) {
        Config.gamesPlayed++;
        count("games");
        reach("first_game");
        Config.flapBest = Math.max(Config.flapBest, g.score());
        if (g.score() >= 10) {
            reach("flap_10");
        }

        if (g.score() >= 40) {
            reach("flap_40");
        }

        if (g.eggs() > 0) {
            reach("flap_egg");
        }

        int coins = 1 + g.score() * 2 + g.eggs() * 10;
        earn(coins);
        Config.save();
        return coins;
    }

    public static int runOver(RunGame g) {
        Config.gamesPlayed++;
        count("games");
        reach("first_game");
        Config.runBest = Math.max(Config.runBest, g.score());
        Config.runEmeralds = Config.runEmeralds + g.emeralds();
        if (g.distance() >= 1000) {
            reach("run_1000");
        }

        if (Config.runEmeralds >= 300) {
            reach("run_emeralds");
        }

        int coins = 1 + g.distance() / 40 + g.emeralds();
        earn(coins);
        Config.save();
        return coins;
    }

    public static int siegeOver(SiegeGame g) {
        Config.gamesPlayed++;
        count("games");
        reach("first_game");
        int coins = 1 + g.kills() / 5;
        if (g.won()) {
            int i = g.levelIndex();
            Config.siegeStars[i] = Math.max(Config.siegeStars[i], g.stars());
            Config.siegeUnlocked = Math.max(Config.siegeUnlocked, Math.min(SiegeGame.LEVELS.size(), i + 2));
            coins += 10 + 10 * i + 5 * g.stars();
            reach("siege_win");
            if (g.level().difficulty().ordinal() >= SiegeGame.Difficulty.HARD.ordinal()) {
                reach("siege_hard");
            }

            boolean all = true;

            for (int s : Config.siegeStars) {
                all &= s > 0;
            }

            if (all) {
                reach("siege_all");
            }
        }

        earn(coins);
        Config.save();
        return coins;
    }

    public static void onBought() {
        if (Config.owned.size() >= 10) {
            reach("collector");
        }
    }

    public static void count(String stat) {
        count(stat, 1);
    }

    public static void count(String stat, int by) {
        if (by > 0) {
            Minecraft mc = Minecraft.getInstance();
            if (!mc.isSameThread()) {
                mc.execute(() -> count(stat, by));
            } else {
                Config.hold("stat." + stat, progress(stat) + by);
                countDaily(stat, by);
                check(stat);
                Config.save();
            }
        }
    }

    public static void atLeast(String stat, int total) {
        if (total > progress(stat)) {
            Config.hold("stat." + stat, total);
            check(stat);
            Config.save();
        }
    }

    public static int progress(String stat) {
        return Config.num("stat." + stat, 0);
    }

    private static void check(String stat) {
        int now = progress(stat);

        for (Goal g : GOALS) {
            if (g.stat().equals(stat) && now >= g.target()) {
                reach(g.id());
            }
        }
    }

    private static final List<Daily> DAILIES = List.of(
        new Daily("texts", 5, "Send 5 texts", 10),
        new Daily("photos", 3, "Take 3 photos", 10),
        new Daily("selfies", 1, "Take a selfie", 10),
        new Daily("songs", 2, "Play 2 songs", 10),
        new Daily("yt_videos", 1, "Watch a YouTube video", 10),
        new Daily("yt_shorts", 5, "Watch 5 Shorts", 10),
        new Daily("mine_views", 5, "Watch 5 videos on Mine", 10),
        new Daily("pet_meals", 1, "Feed your pet", 10),
        new Daily("games", 2, "Finish 2 games", 15),
        new Daily("call_minutes", 5, "Talk for 5 minutes", 15),
        new Daily("unlocks", 3, "Check your phone 3 times", 5),
        new Daily("pages", 1, "Look something up", 10)
    );

    private static String today() {
        return LocalDate.now().toString();
    }

    private static void rollDay() {
        if (!Config.opt("day.id", "").equals(today())) {
            Config.drop("day.");
            Config.hold("day.id", today());
        }
    }

    public static List<Daily> today3() {
        List<Daily> all = new ArrayList<>(DAILIES);
        Collections.shuffle(all, new Random(LocalDate.now().toEpochDay() * 7919L + 13L));
        return all.subList(0, 3);
    }

    public static int dailyProgress(Daily d) {
        return Config.opt("day.id", "").equals(today()) ? Math.min(d.target(), Config.num("day." + d.stat(), 0)) : 0;
    }

    private static void countDaily(String stat, int by) {
        rollDay();
        int before = Config.num("day." + stat, 0);
        Config.hold("day." + stat, before + by);
        boolean finished = false;
        boolean all = true;

        for (Daily d : today3()) {
            if (d.stat().equals(stat) && before < d.target() && before + by >= d.target()) {
                finished = true;
                Config.coins += d.coins();
                Config.coinsEarned += d.coins();
                ThePhoneMod.ui().notifications.post(Notifications.Kind.REWARD, "Daily goal: " + d.title(), "+" + d.coins() + " coins", "daily:" + d.stat());
            }

            all &= dailyProgress(d) >= d.target();
        }

        if (finished && all && !Config.flag("day.swept", false)) {
            Config.hold("day.swept", true);
            Config.coins += 25;
            Config.coinsEarned += 25;
            ThePhoneMod.ui().notifications.post(Notifications.Kind.REWARD, "All daily goals done", "+25 bonus coins", "daily:all");
            Config.hold("stat.daily_sweeps", progress("daily_sweeps") + 1);
            check("daily_sweeps");
        }
    }

    public static void usedToday() {
        rollDay();
        if (!Config.flag("day.used", false)) {
            Config.hold("day.used", true);
            count("days");
        }
    }

    public enum Cat {
        DAILY("Daily"),
        SOCIAL("Friends"),
        CALLS("Calls"),
        CAMERA("Camera"),
        MEDIA("Video & music"),
        APPS("Apps"),
        STYLE("Style"),
        GAMES("Games");

        public final String title;

        Cat(String title) {
            this.title = title;
        }
    }

    public record Daily(String stat, int target, String title, int coins) {
    }

    public record Goal(String id, String title, String detail, int coins, Cat cat, String stat, int target) {
    }
}
