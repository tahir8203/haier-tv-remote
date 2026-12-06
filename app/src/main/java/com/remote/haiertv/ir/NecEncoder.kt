package com.remote.haiertv.ir

/**
 * NEC protocol encoder (38 kHz). Produces the on/off microsecond pattern for ConsumerIrManager.transmit().
 *
 * Frame: 9000 µs mark + 4500 µs space (leader), 32 bits LSB-first
 * (560 µs mark + 560 µs space = 0, 560 µs mark + 1690 µs space = 1), then a 560 µs stop mark.
 * Byte order: address, ~address, command, ~command (NECext: 16-bit address, NEC32: raw 4 bytes).
 * The whole frame is padded to the 108 ms NEC period. Holding a key sends repeat frames:
 * 9000 mark + 2250 space + 560 mark, every 108 ms.
 */
object NecEncoder {
    const val CARRIER_HZ = 38_000
    private const val LEAD_MARK = 9000
    private const val LEAD_SPACE = 4500
    private const val BIT_MARK = 560
    private const val ZERO_SPACE = 560
    private const val ONE_SPACE = 1690
    private const val REPEAT_SPACE = 2250
    private const val FRAME_PERIOD = 108_000

    fun bytesFor(code: IrCode.Nec): IntArray {
        val a = code.address
        val c = code.command
        return when (code.protocol) {
            "NEC" -> if (a > 0xFF) {
                intArrayOf(a and 0xFF, (a shr 8) and 0xFF, c and 0xFF, c.inv() and 0xFF)
            } else {
                intArrayOf(a and 0xFF, a.inv() and 0xFF, c and 0xFF, c.inv() and 0xFF)
            }
            "NECext" -> intArrayOf(
                a and 0xFF, (a shr 8) and 0xFF, c and 0xFF,
                if (c > 0xFF) (c shr 8) and 0xFF else c.inv() and 0xFF
            )
            else -> intArrayOf(a and 0xFF, (a shr 8) and 0xFF, c and 0xFF, (c shr 8) and 0xFF) // NEC32
        }
    }

    /** Full NEC frame, padded with a trailing space to fill one 108 ms period. */
    fun encode(code: IrCode.Nec): IntArray {
        val out = ArrayList<Int>(68)
        out += LEAD_MARK; out += LEAD_SPACE
        for (byte in bytesFor(code)) {
            for (bit in 0 until 8) {
                out += BIT_MARK
                out += if ((byte shr bit) and 1 == 1) ONE_SPACE else ZERO_SPACE
            }
        }
        out += BIT_MARK
        val used = out.sum()
        out += (FRAME_PERIOD - used).coerceAtLeast(10_000)
        return out.toIntArray()
    }

    /** NEC repeat frame (sent while a key is held), padded to 108 ms. */
    fun repeatFrame(): IntArray {
        val used = LEAD_MARK + REPEAT_SPACE + BIT_MARK
        return intArrayOf(LEAD_MARK, REPEAT_SPACE, BIT_MARK, FRAME_PERIOD - used)
    }
}
