package com.remote.haiertv.projector

import com.remote.haiertv.ir.IrCode

/** How a key is sent over the network (ESC/VP21 over ESC/VP.net). */
sealed class NetCmd {
    /** A plain command such as "KEY 03" or "VOL INC". */
    data class Plain(val command: String) : NetCmd()
    /** ON/OFF toggle: query "<name>?" then send "<name> ON|OFF" (PWR, MUTE, FREEZE). */
    data class Toggle(val name: String, val onValue: String = "ON", val offValue: String = "OFF") : NetCmd()
}

/**
 * Buttons of the Epson projector remote (model 219863500 family: EB-5xx/6xx/7xx, EB-X/W/U series).
 *
 * IR: Epson uses NECext with address 0x5583 (bytes 83 55). Command values are the two
 * command bytes, low byte first (e.g. Power = bytes 90 6F -> 0x6F90). Source: Flipper-IRDB
 * Projectors/Epson (EB-685Wi, EB-695Wi, EB-Series, EB-735f, EBX7), codes agreed across files.
 *
 * Network: ESC/VP21 commands (Menu KEY 03, Esc KEY 05, Enter KEY 16, arrows KEY 35-38,
 * Source search KEY 48; PWR / MUTE / FREEZE / VOL / SOURCE named commands).
 */
enum class EpsonKey(val label: String, val irCommand: Int?, val net: NetCmd?, val repeatable: Boolean = false) {
    POWER("Power", 0x6F90, NetCmd.Toggle("PWR")),
    SOURCE_SEARCH("Source Search", 0x738C, NetCmd.Plain("KEY 48")),
    HDMI("HDMI", 0x8F70, NetCmd.Plain("SOURCE 30")),
    COMPUTER("Computer", 0x6B94, NetCmd.Plain("SOURCE 11")),
    USB("USB", 0x8976, NetCmd.Plain("SOURCE 52")),
    LAN("LAN", 0x8B74, NetCmd.Plain("SOURCE 53")),
    NUM_1("1", 0x5EA1, null), NUM_2("2", 0x5DA2, null), NUM_3("3", 0x5CA3, null),
    NUM_4("4", 0x5BA4, null), NUM_5("5", 0x5AA5, null), NUM_6("6", 0x59A6, null),
    NUM_7("7", 0x58A7, null), NUM_8("8", 0x57A8, null), NUM_9("9", 0x56A9, null),
    NUM_0("0", 0x5FA0, null),
    AUTO("Auto", 0x619E, null),
    ID("ID", 0xCE31, null),
    MENU("Menu", 0x659A, NetCmd.Plain("KEY 03")),
    ESC("Esc", 0x7B84, NetCmd.Plain("KEY 05")),
    UP("Up", 0x4FB0, NetCmd.Plain("KEY 35"), true),
    DOWN("Down", 0x4DB2, NetCmd.Plain("KEY 36"), true),
    LEFT("Left", 0x4CB3, NetCmd.Plain("KEY 37"), true),
    RIGHT("Right", 0x4EB1, NetCmd.Plain("KEY 38"), true),
    ENTER("Enter", 0x7A85, NetCmd.Plain("KEY 16")),
    USER("User", 0x609F, null),
    DEFAULT("Default", null, null),
    COLOR_MODE("Color Mode", 0x708F, null),
    ASPECT("Aspect", 0x758A, null),
    ZOOM_IN("E-Zoom +", 0x7788, null, true),
    ZOOM_OUT("E-Zoom −", 0x7689, null, true),
    VOL_UP("Volume +", 0x6798, NetCmd.Plain("VOL INC"), true),
    VOL_DOWN("Volume −", 0x6699, NetCmd.Plain("VOL DEC"), true),
    AV_MUTE("A/V Mute", 0x6C93, NetCmd.Toggle("MUTE")),
    SPLIT("Split", 0x7D82, null),
    FREEZE("Freeze", 0x6D92, NetCmd.Toggle("FREEZE")),
    HOME("Home", 0x6A95, null);

    val irCode: IrCode.Nec? get() = irCommand?.let { IrCode.Nec("NECext", EPSON_IR_ADDRESS, it) }

    companion object {
        const val EPSON_IR_ADDRESS = 0x5583
        fun digit(n: Int) = valueOf("NUM_$n")
    }
}
