package com.remote.haiertv.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.remote.haiertv.core.RemoteKey
import com.remote.haiertv.ir.IrCode
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import org.json.JSONObject
import javax.inject.Inject
import javax.inject.Singleton

private val Context.dataStore by preferencesDataStore("settings")

enum class ThemeMode { DARK, LIGHT, SYSTEM }

@Singleton
class SettingsRepository @Inject constructor(@ApplicationContext private val context: Context) {
    private object K {
        val VIBRATE = booleanPreferencesKey("vibrate")
        val AUTO_REPEAT = booleanPreferencesKey("auto_repeat")
        val THEME = stringPreferencesKey("theme")
        val IR_SET = intPreferencesKey("ir_set")
        val IR_CONFIGURED = booleanPreferencesKey("ir_configured")
        val CUSTOM = stringPreferencesKey("custom_codes")
        val ACTIVE_TV = longPreferencesKey("active_tv")
    }

    private val data = context.dataStore.data

    val vibrate: Flow<Boolean> = data.map { it[K.VIBRATE] ?: true }
    val autoRepeat: Flow<Boolean> = data.map { it[K.AUTO_REPEAT] ?: true }
    val theme: Flow<ThemeMode> = data.map { runCatching { ThemeMode.valueOf(it[K.THEME] ?: "DARK") }.getOrDefault(ThemeMode.DARK) }
    val irSetIndex: Flow<Int> = data.map { it[K.IR_SET] ?: 0 }
    val irConfigured: Flow<Boolean> = data.map { it[K.IR_CONFIGURED] ?: false }
    val activeTvId: Flow<Long> = data.map { it[K.ACTIVE_TV] ?: -1L }

    val customCodes: Flow<Map<RemoteKey, IrCode>> = data.map { prefs ->
        val raw = prefs[K.CUSTOM] ?: return@map emptyMap()
        runCatching {
            val o = JSONObject(raw)
            buildMap {
                o.keys().forEach { k ->
                    val key = RemoteKey.fromName(k) ?: return@forEach
                    IrCode.fromJson(o.getJSONObject(k))?.let { put(key, it) }
                }
            }
        }.getOrDefault(emptyMap())
    }

    suspend fun setVibrate(v: Boolean) = context.dataStore.edit { it[K.VIBRATE] = v }
    suspend fun setAutoRepeat(v: Boolean) = context.dataStore.edit { it[K.AUTO_REPEAT] = v }
    suspend fun setTheme(t: ThemeMode) = context.dataStore.edit { it[K.THEME] = t.name }
    suspend fun setActiveTv(id: Long) = context.dataStore.edit { it[K.ACTIVE_TV] = id }
    suspend fun setIrSet(index: Int) = context.dataStore.edit {
        it[K.IR_SET] = index
        it[K.IR_CONFIGURED] = true
    }
    suspend fun resetIr() = context.dataStore.edit {
        it.remove(K.IR_SET); it.remove(K.IR_CONFIGURED); it.remove(K.CUSTOM)
    }

    suspend fun setCustomCode(key: RemoteKey, code: IrCode?) = context.dataStore.edit { prefs ->
        val o = prefs[K.CUSTOM]?.let { runCatching { JSONObject(it) }.getOrNull() } ?: JSONObject()
        if (code == null) o.remove(key.name) else o.put(key.name, code.toJson())
        prefs[K.CUSTOM] = o.toString()
    }
}
