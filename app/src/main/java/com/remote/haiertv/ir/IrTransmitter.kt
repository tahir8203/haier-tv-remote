package com.remote.haiertv.ir

import android.content.Context
import android.hardware.ConsumerIrManager
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

/** Thin wrapper over Android's ConsumerIrManager (the phone's IR blaster). */
@Singleton
class IrTransmitter @Inject constructor(@ApplicationContext context: Context) {
    private val ir: ConsumerIrManager? =
        context.getSystemService(Context.CONSUMER_IR_SERVICE) as? ConsumerIrManager

    val hasEmitter: Boolean = try { ir?.hasIrEmitter() == true } catch (_: Exception) { false }

    /** Sends one full frame for [code]. */
    suspend fun send(code: IrCode): Result<Unit> = transmit(frequencyOf(code), patternOf(code))

    /** Sends NEC repeat frames (key held). Raw codes simply resend the full pattern. */
    suspend fun sendRepeat(code: IrCode): Result<Unit> = when (code) {
        is IrCode.Nec -> transmit(NecEncoder.CARRIER_HZ, NecEncoder.repeatFrame())
        is IrCode.Raw -> transmit(code.frequency, code.pattern)
    }

    private fun frequencyOf(code: IrCode) = when (code) {
        is IrCode.Nec -> NecEncoder.CARRIER_HZ
        is IrCode.Raw -> code.frequency
    }

    private fun patternOf(code: IrCode) = when (code) {
        is IrCode.Nec -> NecEncoder.encode(code)
        is IrCode.Raw -> code.pattern
    }

    private suspend fun transmit(freq: Int, pattern: IntArray): Result<Unit> = withContext(Dispatchers.IO) {
        val m = ir ?: return@withContext Result.failure(IllegalStateException("No IR blaster on this phone"))
        if (!hasEmitter) return@withContext Result.failure(IllegalStateException("No IR blaster on this phone"))
        runCatching {
            val f = m.carrierFrequencies?.let { ranges ->
                if (ranges.isEmpty() || ranges.any { freq in it.minFrequency..it.maxFrequency }) freq
                else ranges.minBy { kotlin.math.abs(it.minFrequency - freq) }.minFrequency
            } ?: freq
            m.transmit(f, pattern)
        }
    }
}
