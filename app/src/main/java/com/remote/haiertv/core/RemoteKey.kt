package com.remote.haiertv.core

/**
 * Every button the app can send. [androidKeyCode] is the Android KeyEvent code used by the
 * Android TV Remote protocol v2 and by ADB "input keyevent". [repeatable] keys auto-repeat on hold.
 */
enum class RemoteKey(val label: String, val androidKeyCode: Int, val repeatable: Boolean = false) {
    POWER("Power", 26),
    INPUT("Input", 178),
    MUTE("Mute", 164),
    HOME("Home", 3),
    BACK("Back", 4),
    MENU("Menu", 82),
    SETTINGS("Settings", 176),
    PROFILE("Profile", 288),
    LIVE_TV("Live TV", 170),
    GUIDE("Guide", 172),
    MEDIA("Media", 226),
    INFO("Info", 165),
    ASSISTANT("Assistant", 219),
    UP("Up", 19, true),
    DOWN("Down", 20, true),
    LEFT("Left", 21, true),
    RIGHT("Right", 22, true),
    OK("OK", 23),
    VOL_UP("Vol +", 24, true),
    VOL_DOWN("Vol -", 25, true),
    CH_UP("CH +", 166, true),
    CH_DOWN("CH -", 167, true),
    NUM_0("0", 7), NUM_1("1", 8), NUM_2("2", 9), NUM_3("3", 10), NUM_4("4", 11),
    NUM_5("5", 12), NUM_6("6", 13), NUM_7("7", 14), NUM_8("8", 15), NUM_9("9", 16),
    DOT("•", 56),
    RED("Red", 183), GREEN("Green", 184), YELLOW("Yellow", 185), BLUE("Blue", 186),
    PLAY_PAUSE("Play/Pause", 85),
    STOP("Stop", 86),
    REWIND("Rewind", 89, true),
    FORWARD("Forward", 90, true),
    PREV("Previous", 88),
    NEXT("Next", 87),
    SUBTITLE("Subtitle", 175),
    AUDIO("Audio", 222),
    RECALL("Recall", 229),
    SLEEP("Sleep", 223),
    CH_LIST("Channel list", 172),
    NETFLIX("Netflix", 0),
    YOUTUBE("YouTube", 0),
    PRIME_VIDEO("Prime Video", 0),
    YOUTUBE_MUSIC("YouTube Music", 0),
    DEL("Delete", 67),
    ENTER("Enter", 66);

    companion object {
        fun number(n: Int): RemoteKey = valueOf("NUM_$n")
        fun fromName(name: String): RemoteKey? = entries.firstOrNull { it.name == name }
    }
}

enum class ControlMode { IR, WIFI, ADB }

/** Apps that can be launched in Wi-Fi mode. */
data class TvApp(val name: String, val deepLink: String, val packageName: String, val color: Long, val key: RemoteKey? = null)

val TV_APPS = listOf(
    TvApp("YouTube", "https://www.youtube.com", "com.google.android.youtube.tv", 0xFFFF0000, RemoteKey.YOUTUBE),
    TvApp("Netflix", "https://www.netflix.com/title", "com.netflix.ninja", 0xFFE50914, RemoteKey.NETFLIX),
    TvApp("Prime Video", "https://app.primevideo.com", "com.amazon.amazonvideo.livingroom", 0xFF00A8E1, RemoteKey.PRIME_VIDEO),
    TvApp("YouTube Music", "https://music.youtube.com", "com.google.android.youtube.tvmusic", 0xFFFF3D3D, RemoteKey.YOUTUBE_MUSIC),
    TvApp("Disney+", "https://www.disneyplus.com", "com.disney.disneyplus", 0xFF113CCF),
    TvApp("Spotify", "spotify://", "com.spotify.tv.android", 0xFF1DB954),
    TvApp("Google Play", "market://", "com.android.vending", 0xFF01875F),
    TvApp("Twitch", "https://www.twitch.tv", "tv.twitch.android.app", 0xFF9146FF),
    TvApp("Kodi", "kodi://", "org.xbmc.kodi", 0xFF17B2E7),
)
