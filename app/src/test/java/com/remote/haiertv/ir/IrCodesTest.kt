package com.remote.haiertv.ir

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * Verifies the IR remote end to end against real captures from the original Haier remotes
 * (Flipper-IRDB raw recordings): the code stored for each button in assets/irCodes/haier.json,
 * encoded by [NecEncoder], must produce the same 32 bits the physical remote sends.
 */
class IrCodesTest {
    private class Capture(val set: Int, val key: String, val remote: String, val raw: IntArray)

    private val captures = listOf(
        Capture(1, "UP", "HTR-273W", intArrayOf(9023, 4511, 557, 557, 557, 557, 557, 1672, 557, 557, 557, 557, 557, 557, 557, 557, 557, 557, 557, 1672, 557, 1672, 557, 557, 557, 1672, 557, 1672, 557, 1672, 557, 1672, 557, 1672, 557, 557, 557, 557, 557, 557, 557, 557, 557, 557, 557, 557, 557, 1672, 557, 557, 557, 1672, 557, 1672, 557, 1672, 557, 1672, 557, 1672, 557, 1672, 557, 557, 557, 1672, 557)),
        Capture(1, "LEFT", "HTR-273W", intArrayOf(9023, 4511, 557, 557, 557, 557, 557, 1672, 557, 557, 557, 557, 557, 557, 557, 557, 557, 557, 557, 1672, 557, 1672, 557, 557, 557, 1672, 557, 1672, 557, 1672, 557, 1672, 557, 1672, 557, 1672, 557, 1672, 557, 1672, 557, 557, 557, 557, 557, 557, 557, 557, 557, 557, 557, 557, 557, 557, 557, 557, 557, 1672, 557, 1672, 557, 1672, 557, 1672, 557, 1672, 557)),
        Capture(1, "OK", "HTR-273W", intArrayOf(9023, 4511, 557, 557, 557, 557, 557, 1672, 557, 557, 557, 557, 557, 557, 557, 557, 557, 557, 557, 1672, 557, 1672, 557, 557, 557, 1672, 557, 1672, 557, 1672, 557, 1672, 557, 1672, 557, 557, 557, 557, 557, 1672, 557, 557, 557, 557, 557, 557, 557, 1672, 557, 557, 557, 1672, 557, 1672, 557, 557, 557, 1672, 557, 1672, 557, 1672, 557, 557, 557, 1672, 557)),
        Capture(1, "RIGHT", "HTR-273W", intArrayOf(9023, 4511, 557, 557, 557, 557, 557, 1672, 557, 557, 557, 557, 557, 557, 557, 557, 557, 557, 557, 1672, 557, 1672, 557, 557, 557, 1672, 557, 1672, 557, 1672, 557, 1672, 557, 1672, 557, 557, 557, 1672, 557, 1672, 557, 557, 557, 557, 557, 557, 557, 557, 557, 557, 557, 1672, 557, 557, 557, 557, 557, 1672, 557, 1672, 557, 1672, 557, 1672, 557, 1672, 557)),
        Capture(1, "DOWN", "HTR-273W", intArrayOf(9023, 4511, 557, 557, 557, 557, 557, 1672, 557, 557, 557, 557, 557, 557, 557, 557, 557, 557, 557, 1672, 557, 1672, 557, 557, 557, 1672, 557, 1672, 557, 1672, 557, 1672, 557, 1672, 557, 1672, 557, 557, 557, 557, 557, 557, 557, 557, 557, 557, 557, 1672, 557, 557, 557, 557, 557, 1672, 557, 1672, 557, 1672, 557, 1672, 557, 1672, 557, 557, 557, 1672, 557)),
        Capture(1, "VOL_UP", "HTR-273W", intArrayOf(8996, 4511, 557, 557, 557, 557, 557, 1672, 557, 557, 557, 557, 557, 557, 557, 557, 557, 557, 557, 1672, 557, 1672, 557, 557, 557, 1672, 557, 1672, 557, 1672, 557, 1672, 557, 1672, 557, 557, 557, 1672, 557, 557, 557, 557, 557, 557, 557, 557, 557, 557, 557, 557, 557, 1672, 557, 557, 557, 1672, 557, 1672, 557, 1672, 557, 1672, 557, 1672, 557, 1672, 557)),
        Capture(1, "POWER", "HTR-273W", intArrayOf(9023, 4511, 557, 557, 557, 557, 557, 1672, 557, 557, 557, 557, 557, 557, 557, 557, 557, 557, 557, 1672, 557, 1672, 557, 557, 557, 1672, 557, 1672, 557, 1672, 557, 1672, 557, 1672, 557, 557, 557, 557, 557, 557, 557, 1672, 557, 557, 557, 557, 557, 557, 557, 557, 557, 1672, 557, 1672, 557, 1672, 557, 557, 557, 1672, 557, 1672, 557, 1672, 557, 1672, 557)),
        Capture(0, "UP", "HTR-A18M", intArrayOf(9049, 4538, 531, 531, 531, 531, 531, 531, 531, 531, 531, 531, 531, 531, 531, 531, 531, 531, 531, 1698, 531, 1698, 531, 1698, 531, 1698, 531, 1698, 531, 1698, 531, 1698, 531, 1698, 531, 1698, 531, 531, 531, 531, 531, 1698, 531, 531, 531, 531, 531, 531, 531, 531, 531, 531, 531, 1698, 531, 1698, 531, 531, 531, 1698, 531, 1698, 531, 1698, 531, 1698, 531)),
        Capture(0, "LEFT", "HTR-A18M", intArrayOf(9023, 4564, 557, 557, 557, 557, 557, 557, 557, 557, 557, 557, 557, 557, 557, 557, 557, 557, 557, 1698, 557, 1698, 557, 1698, 557, 1698, 557, 1698, 557, 1698, 557, 1698, 557, 1698, 557, 557, 557, 1698, 557, 557, 557, 1698, 557, 557, 557, 557, 557, 557, 557, 557, 557, 1698, 557, 557, 557, 1698, 557, 557, 557, 1698, 557, 1698, 557, 1698, 557, 1698, 557)),
        Capture(0, "OK", "HTR-A18M", intArrayOf(9049, 4538, 557, 557, 557, 557, 557, 557, 557, 557, 557, 557, 557, 557, 557, 557, 557, 557, 557, 1698, 557, 1698, 557, 1698, 557, 1698, 557, 1698, 557, 1698, 557, 1698, 557, 1698, 557, 1698, 557, 1698, 557, 557, 557, 1698, 557, 557, 557, 557, 557, 557, 557, 557, 557, 557, 557, 557, 557, 1698, 557, 557, 557, 1698, 557, 1698, 557, 1698, 557, 1698, 557)),
        Capture(0, "RIGHT", "HTR-A18M", intArrayOf(9049, 4538, 557, 557, 557, 557, 557, 557, 557, 557, 557, 557, 557, 557, 557, 557, 557, 557, 557, 1698, 557, 1698, 557, 1698, 557, 1698, 557, 1698, 557, 1698, 557, 1698, 557, 1698, 557, 557, 557, 557, 557, 557, 557, 1698, 557, 557, 557, 557, 557, 557, 557, 557, 557, 1698, 557, 1698, 557, 1698, 557, 557, 557, 1698, 557, 1698, 557, 1698, 557, 1698, 557)),
        Capture(0, "DOWN", "HTR-A18M", intArrayOf(9023, 4538, 557, 557, 557, 557, 557, 557, 557, 557, 557, 557, 557, 557, 557, 557, 557, 557, 557, 1698, 557, 1698, 557, 1698, 557, 1698, 557, 1698, 557, 1698, 557, 1698, 557, 1698, 557, 1698, 557, 557, 557, 1698, 557, 1698, 557, 1698, 557, 557, 557, 557, 557, 557, 557, 557, 557, 1698, 557, 557, 557, 557, 557, 557, 557, 1698, 557, 1698, 557, 1698, 557)),
    )

    private val json by lazy { JSONObject(File("src/main/assets/irCodes/haier.json").readText()) }

    private fun code(set: Int, key: String): IrCode {
        val keys = json.getJSONArray("sets").getJSONObject(set).getJSONObject("keys")
        assertTrue("Set ${set + 1} has no $key", keys.has(key))
        return IrCode.fromJson(keys.getJSONObject(key))!!
    }

    /** Reads the 32 data bits out of a NEC timing array (lead mark/space, then mark/space pairs). */
    private fun bits(p: IntArray): Long {
        assertTrue("leader", p[0] in 8000..10000 && p[1] in 4000..5000)
        var v = 0L
        for (i in 0 until 32) if (p[3 + 2 * i] > 1000) v = v or (1L shl i)
        return v
    }

    @Test fun buttonsMatchRealRemoteCaptures() {
        for (c in captures) {
            val encoded = NecEncoder.encode(code(c.set, c.key) as IrCode.Nec)
            assertEquals("${c.key} (Set ${c.set + 1}, ${c.remote})", bits(c.raw).toString(16), bits(encoded).toString(16))
        }
    }

    @Test fun encoderTimingIsNec() {
        val p = NecEncoder.encode(IrCode.Nec("NEC", 0x04, 0x40))
        assertEquals(68, p.size)
        assertEquals(9000, p[0]); assertEquals(4500, p[1])
        for (i in 2 until 66 step 2) { assertEquals(560, p[i]); assertTrue(p[i + 1] == 560 || p[i + 1] == 1690) }
        assertEquals(560, p[66])
        assertEquals(108_000, p.sum())
        assertEquals(listOf(9000, 2250, 560, 96_190), NecEncoder.repeatFrame().toList())
        // address 0x04, ~0x04, command 0x40, ~0x40  (LSB first)
        assertEquals(0xBF40FB04L, bits(p))
    }

    @Test fun everySetHasDistinctNavigationCodes() {
        val nav = listOf("UP", "DOWN", "LEFT", "RIGHT", "OK", "VOL_UP", "VOL_DOWN", "CH_UP", "CH_DOWN", "POWER", "BACK")
        val sets = json.getJSONArray("sets")
        for (s in 0 until sets.length()) {
            val keys = sets.getJSONObject(s).getJSONObject("keys")
            for (k in listOf("UP", "DOWN", "LEFT", "RIGHT", "OK", "POWER", "VOL_UP", "VOL_DOWN")) assertNotNull(keys.optJSONObject(k))
            val codes = nav.filter { keys.has(it) }.map { keys.getJSONObject(it).toString() }
            assertEquals("Set ${s + 1}: two navigation keys share one code", codes.size, codes.toSet().size)
        }
    }

    @Test fun parserReadsUserFormats() {
        assertEquals(IrCode.Nec("NEC", 4, 0x40), IrCodeParser.parse("NEC 0x04 0x40"))
        assertEquals(IrCode.Nec("NECext", 0x1010, 0x847B), IrCodeParser.parse("NECext 0x1010 0x847B"))
        assertTrue(IrCodeParser.parse("9000,4500,560,560,560,1690") is IrCode.Raw)
    }
}
