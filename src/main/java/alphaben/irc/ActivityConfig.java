package alphaben.irc;

public class ActivityConfig {

    public static boolean activityEnabled = false;

    public static long minInterval = 20_000;
    public static long maxInterval = 300_000;

    public static int maxChannels = 5;
    public static String channelPrefix = "#test-";
    public static String[] channelPool = {
        "#general", "#random", "#dev", "#offtopic", "#help"
    };

    public static boolean burstEnabled = true;
    public static int burstMinMessages = 3;
    public static int burstMaxMessages = 8;
    public static long burstDelayMs = 500;

    public static String[] messageCorpus = {
        "hey everyone, what's going on?",
        "has anyone tried the new update?",
        "I think {channel} is the best channel",
        "brb, grabbing coffee",
        "lol that's hilarious",
        "anyone here use vim?",
        "good morning from {nick}",
        "what time is it? I think it's {time}",
        "sure, let me check that for you",
        "I agree with that completely",
        "not sure about that one...",
        "can someone help me with this?",
        "just joined, what did I miss?",
        "that's a great point",
        "haha nice one",
        "working on something cool, will share soon",
        "does anyone know about IRC bots?",
        "the weather is nice today",
        "been testing this server all day",
        "ping",
        "@everyone hello!",
        "sorry, wrong channel",
        "back from lunch",
        "this is getting interesting",
        "let me think about that...",
        "ok sounds good to me",
        "wait what happened?",
        "nice, thanks for sharing",
        "I'll be right back",
        "hello from {nick} in {channel}"
    };

    public static String[] actionCorpus = {
        "waves hello",
        "is thinking...",
        "grabs a coffee",
        "stretches",
        "looks around",
        "nods in agreement",
        "laughs",
        "shrugs"
    };

    public static String[] topicCorpus = {
        "Welcome to {channel} | Rules: Be nice",
        "Testing in progress - do not disturb",
        "{channel} - Open discussion",
        "Today's topic: IRC stress testing",
        "No topic set"
    };

    public static String[] noticeCorpus = {
        "This is an automated notice from {nick}",
        "Server maintenance in 30 minutes",
        "Please read the channel rules"
    };
}
