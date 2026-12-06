package com.remote.haiertv.ir

import org.json.JSONArray
import org.json.JSONObject

/** One IR command: either a protocol (NEC / NECext / NEC32) with address + command, or a raw pulse array. */
sealed class IrCode {
    data class Nec(val protocol: String, val address: Int, val command: Int) : IrCode()
    data class Raw(val frequency: Int, val pattern: IntArray) : IrCode() {
        override fun equals(other: Any?) = other is Raw && other.frequency == frequency && other.pattern.contentEquals(pattern)
        override fun hashCode() = frequency * 31 + pattern.contentHashCode()
    }

    fun toJson(): JSONObject = when (this) {
        is Nec -> JSONObject().put("protocol", protocol).put("address", address).put("command", command)
        is Raw -> JSONObject().put("protocol", "RAW").put("frequency", frequency)
            .put("pattern", JSONArray().apply { pattern.forEach { put(it) } })
    }

    /** Human-readable form, also accepted back by [IrCodeParser.parse]. */
    fun describe(): String = when (this) {
        is Nec -> "%s 0x%X 0x%X".format(protocol, address, command)
        is Raw -> "RAW $frequency " + pattern.joinToString(",")
    }

    companion object {
        fun fromJson(o: JSONObject): IrCode? = when (val p = o.optString("protocol").uppercase()) {
            "NEC", "NECEXT", "NEC32" -> Nec(
                when (p) { "NECEXT" -> "NECext"; else -> p },
                o.getInt("address"), o.getInt("command")
            )
            "RAW" -> {
                val arr = o.getJSONArray("pattern")
                Raw(o.optInt("frequency", 38000), IntArray(arr.length()) { arr.getInt(it) })
            }
            else -> null
        }
    }
}

/**
 * Parses codes typed or pasted by the user. Accepted formats:
 *  - "NEC 0x04 0x08"  /  "NECext 0x1010 0xD02F"  /  "NEC32 0x... 0x..."
 *  - "RAW 38000 9000,4500,560,560,..."  or just "9000 4500 560 560 ..." (38 kHz assumed)
 *  - Pronto hex: "0000 006D 0022 0002 0157 00AC ..."
 */
object IrCodeParser {
    fun parse(input: String): IrCode? {
        val text = input.trim()
        if (text.isEmpty()) return null
        val tokens = text.split(Regex("[\\s,;]+")).filter { it.isNotBlank() }
        val head = tokens.first().uppercase()
        return try {
            when {
                head == "NEC" || head == "NECEXT" || head == "NEC32" -> {
                    val proto = when (head) { "NECEXT" -> "NECext"; else -> head }
                    IrCode.Nec(proto, num(tokens[1]), num(tokens[2]))
                }
                head == "RAW" -> {
                    val freq = tokens[1].toInt()
                    IrCode.Raw(freq, tokens.drop(2).map { it.toInt() }.toIntArray())
                }
                tokens.size > 4 && tokens[0] == "0000" && tokens.all { it.length == 4 } -> pronto(tokens)
                tokens.all { it.toIntOrNull() != null } && tokens.size >= 4 ->
                    IrCode.Raw(38000, tokens.map { kotlin.math.abs(it.toInt()) }.toIntArray())
                else -> null
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun num(s: String): Int =
        if (s.startsWith("0x", true)) s.substring(2).toInt(16) else s.toIntOrNull() ?: s.toInt(16)

    private fun pronto(t: List<String>): IrCode.Raw {
        val w = t.map { it.toInt(16) }
        val freq = (1_000_000 / (w[1] * 0.241246)).toInt()
        val period = 1_000_000.0 / freq
        val n1 = w[2]; val n2 = w[3]
        val burst = w.drop(4).take((n1 + n2) * 2)
        return IrCode.Raw(freq, burst.map { (it * period).toInt() }.toIntArray())
    }
}
