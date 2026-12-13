package com.remote.haiertv.projector

import com.remote.haiertv.ir.NecEncoder
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.net.ServerSocket
import kotlin.concurrent.thread

class EpsonTest {
    /** Bytes as captured from real Epson remotes in Flipper-IRDB (address 83 55, command bytes). */
    private val captured = mapOf(
        EpsonKey.POWER to "90 6F", EpsonKey.SOURCE_SEARCH to "8C 73", EpsonKey.COMPUTER to "94 6B",
        EpsonKey.HDMI to "70 8F", EpsonKey.USB to "76 89", EpsonKey.LAN to "74 8B",
        EpsonKey.MENU to "9A 65", EpsonKey.ESC to "84 7B", EpsonKey.ENTER to "85 7A",
        EpsonKey.UP to "B0 4F", EpsonKey.DOWN to "B2 4D", EpsonKey.LEFT to "B3 4C", EpsonKey.RIGHT to "B1 4E",
        EpsonKey.USER to "9F 60", EpsonKey.ID to "31 CE", EpsonKey.AUTO to "9E 61",
        EpsonKey.COLOR_MODE to "8F 70", EpsonKey.ASPECT to "8A 75",
        EpsonKey.ZOOM_IN to "88 77", EpsonKey.ZOOM_OUT to "89 76",
        EpsonKey.VOL_UP to "98 67", EpsonKey.VOL_DOWN to "99 66", EpsonKey.AV_MUTE to "93 6C",
        EpsonKey.SPLIT to "82 7D", EpsonKey.FREEZE to "92 6D", EpsonKey.HOME to "95 6A",
        EpsonKey.NUM_1 to "A1 5E", EpsonKey.NUM_5 to "A5 5A", EpsonKey.NUM_9 to "A9 56", EpsonKey.NUM_0 to "A0 5F",
    )

    @Test fun irCodesMatchRealRemoteCaptures() {
        captured.forEach { (key, cmd) ->
            val want = ("83 55 $cmd").split(" ").map { it.toInt(16) }.toIntArray()
            assertArrayEquals(key.name, want, NecEncoder.bytesFor(key.irCode!!))
        }
    }

    @Test fun irCodesAreDistinct() {
        val codes = EpsonKey.entries.mapNotNull { it.irCommand }
        assertEquals(codes.size, codes.toSet().size)
        // Every command is a "byte + inverted byte" pair, as on the real remote.
        EpsonKey.entries.mapNotNull { it.irCommand }.forEach { c -> assertEquals(0xFF, (c and 0xFF) xor (c shr 8)) }
    }

    @Test fun navigationOverNetworkUsesEscVp21Keys() {
        assertEquals(NetCmd.Plain("KEY 35"), EpsonKey.UP.net)
        assertEquals(NetCmd.Plain("KEY 36"), EpsonKey.DOWN.net)
        assertEquals(NetCmd.Plain("KEY 37"), EpsonKey.LEFT.net)
        assertEquals(NetCmd.Plain("KEY 38"), EpsonKey.RIGHT.net)
        assertEquals(NetCmd.Plain("KEY 16"), EpsonKey.ENTER.net)
        assertEquals(NetCmd.Plain("KEY 03"), EpsonKey.MENU.net)
        assertEquals(NetCmd.Plain("KEY 05"), EpsonKey.ESC.net)
    }

    @Test fun helloPacketFormat() {
        val p = EscVpNetClient.helloPacket("")
        assertEquals(16, p.size)
        assertEquals("ESC/VP.net", String(p, 0, 10, Charsets.US_ASCII))
        assertEquals(0x10, p[10].toInt()); assertEquals(0x03, p[11].toInt()); assertEquals(0, p[15].toInt())
        val q = EscVpNetClient.helloPacket("1234")
        assertEquals(34, q.size); assertEquals(1, q[15].toInt()); assertEquals(1, q[16].toInt()); assertEquals(1, q[17].toInt())
        assertEquals("1234", String(q, 18, 4, Charsets.US_ASCII))
    }

    /** Fake projector: accepts the handshake, answers PWR? with "PWR=04" (standby) and records commands. */
    @Test fun clientHandshakeAndPowerToggle() = runBlocking {
        val server = ServerSocket(0)
        val received = mutableListOf<String>()
        val t = thread {
            server.accept().use { s ->
                val i = s.getInputStream(); val o = s.getOutputStream()
                val hello = ByteArray(16); var r = 0
                while (r < 16) r += i.read(hello, r, 16 - r)
                o.write("ESC/VP.net".toByteArray() + byteArrayOf(0x10, 0x03, 0, 0, 0x20, 0)); o.flush()
                val sb = StringBuilder()
                while (received.size < 3) {
                    val b = i.read(); if (b < 0) break
                    if (b == '\r'.code) {
                        val cmd = sb.toString(); sb.clear(); received += cmd
                        o.write((if (cmd == "PWR?") "PWR=04\r:" else ":").toByteArray()); o.flush()
                    } else sb.append(b.toChar())
                }
            }
        }
        val client = EscVpNetClient().apply { port = server.localPort }
        assertTrue(client.connect("127.0.0.1").isSuccess)
        assertTrue(client.send(EpsonKey.POWER.net!!).isSuccess)   // standby -> PWR ON
        assertTrue(client.send(EpsonKey.LEFT.net!!).isSuccess)
        t.join(3000); server.close()
        assertEquals(listOf("PWR?", "PWR ON", "KEY 37"), received)
    }
}
