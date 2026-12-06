package com.remote.haiertv.ir

import android.content.Context
import com.remote.haiertv.core.RemoteKey
import com.remote.haiertv.data.SettingsRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import org.json.JSONObject
import javax.inject.Inject
import javax.inject.Singleton

data class IrCodeSet(val index: Int, val name: String, val keys: Map<RemoteKey, IrCode>)

/** Loads assets/irCodes/haier.json and merges the user's custom codes on top of the chosen set. */
@Singleton
class IrCodeRepository @Inject constructor(
    @ApplicationContext private val context: Context,
    private val settings: SettingsRepository,
) {
    val sets: List<IrCodeSet> by lazy { load() }

    private fun load(): List<IrCodeSet> {
        val json = context.assets.open("irCodes/haier.json").bufferedReader().use { it.readText() }
        val arr = JSONObject(json).getJSONArray("sets")
        return (0 until arr.length()).map { i ->
            val s = arr.getJSONObject(i)
            val keysObj = s.getJSONObject("keys")
            val map = LinkedHashMap<RemoteKey, IrCode>()
            keysObj.keys().forEach { k ->
                val key = RemoteKey.fromName(k) ?: return@forEach
                IrCode.fromJson(keysObj.getJSONObject(k))?.let { map[key] = it }
            }
            IrCodeSet(i, s.getString("name"), map)
        }
    }

    /** Effective code table = selected set + custom overrides. */
    val effectiveCodes: Flow<Map<RemoteKey, IrCode>> =
        combine(settings.irSetIndex, settings.customCodes) { idx, custom ->
            val base = sets.getOrNull(idx)?.keys ?: emptyMap()
            base + custom
        }

    suspend fun codeFor(key: RemoteKey): IrCode? = effectiveCodes.first()[key]
}
