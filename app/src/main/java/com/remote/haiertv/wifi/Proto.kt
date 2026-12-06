package com.remote.haiertv.wifi

import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.io.OutputStream

/**
 * Minimal protobuf wire-format writer/reader (varint, length-delimited) — enough for the
 * Android TV Remote v2 messages (pairingmessage.proto and remotemessage.proto) without codegen.
 */
class ProtoWriter {
    private val out = ByteArrayOutputStream()

    private fun varint(v: Long) {
        var x = v
        while (true) {
            if (x and 0x7FL.inv() == 0L) { out.write(x.toInt()); return }
            out.write(((x and 0x7F) or 0x80).toInt())
            x = x ushr 7
        }
    }

    private fun tag(field: Int, wire: Int) = varint(((field shl 3) or wire).toLong())

    fun int(field: Int, v: Int): ProtoWriter { tag(field, 0); varint(v.toLong()); return this }
    fun bool(field: Int, v: Boolean) = int(field, if (v) 1 else 0)
    fun bytes(field: Int, v: ByteArray): ProtoWriter { tag(field, 2); varint(v.size.toLong()); out.write(v); return this }
    fun string(field: Int, v: String) = bytes(field, v.toByteArray(Charsets.UTF_8))
    fun msg(field: Int, block: ProtoWriter.() -> Unit) = bytes(field, ProtoWriter().apply(block).toByteArray())

    fun toByteArray(): ByteArray = out.toByteArray()

    companion object {
        fun build(block: ProtoWriter.() -> Unit) = ProtoWriter().apply(block).toByteArray()

        fun writeVarint(os: OutputStream, v: Int) {
            var x = v
            while (true) {
                if (x and 0x7F.inv() == 0) { os.write(x); return }
                os.write((x and 0x7F) or 0x80)
                x = x ushr 7
            }
        }

        /** Writes a varint length prefix followed by the message. */
        fun writeDelimited(os: OutputStream, msg: ByteArray) {
            val buf = ByteArrayOutputStream()
            writeVarint(buf, msg.size)
            buf.write(msg)
            os.write(buf.toByteArray())
            os.flush()
        }

        fun readDelimited(input: InputStream): ByteArray {
            var shift = 0
            var len = 0
            while (true) {
                val b = input.read()
                if (b < 0) throw java.io.EOFException("Connection closed by TV")
                len = len or ((b and 0x7F) shl shift)
                if (b and 0x80 == 0) break
                shift += 7
            }
            val data = ByteArray(len)
            var read = 0
            while (read < len) {
                val n = input.read(data, read, len - read)
                if (n < 0) throw java.io.EOFException("Connection closed by TV")
                read += n
            }
            return data
        }
    }
}

/** Parsed message: field number -> list of values (Long for varints, ByteArray for length-delimited). */
class ProtoMessage(bytes: ByteArray) {
    val fields = HashMap<Int, MutableList<Any>>()

    init {
        var i = 0
        fun varint(): Long {
            var shift = 0; var r = 0L
            while (true) {
                val b = bytes[i++].toInt() and 0xFF
                r = r or ((b and 0x7F).toLong() shl shift)
                if (b and 0x80 == 0) return r
                shift += 7
            }
        }
        while (i < bytes.size) {
            val key = varint().toInt()
            val field = key ushr 3
            when (key and 7) {
                0 -> fields.getOrPut(field) { mutableListOf() }.add(varint())
                2 -> {
                    val len = varint().toInt()
                    fields.getOrPut(field) { mutableListOf() }.add(bytes.copyOfRange(i, i + len))
                    i += len
                }
                1 -> i += 8
                5 -> i += 4
                else -> break
            }
        }
    }

    fun has(field: Int) = fields.containsKey(field)
    fun int(field: Int, def: Int = 0): Int = (fields[field]?.firstOrNull() as? Long)?.toInt() ?: def
    fun bytes(field: Int): ByteArray? = fields[field]?.firstOrNull() as? ByteArray
    fun msg(field: Int): ProtoMessage? = bytes(field)?.let { ProtoMessage(it) }
    fun string(field: Int): String? = bytes(field)?.toString(Charsets.UTF_8)
}
