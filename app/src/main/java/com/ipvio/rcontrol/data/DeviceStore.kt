package com.ipvio.rcontrol.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "ipvio_rcontrol_prefs")

data class StoredPrefs(
    val savedDevices: List<SavedDevice> = emptyList(),
    val lastDeviceId: String = "",
    val autoConnect: Boolean = true,
    val hapticsEnabled: Boolean = true,
    val themeMode: AppThemeMode = AppThemeMode.DARK,
    val appLanguage: AppLanguage = AppLanguage.SYSTEM
)

class DeviceStore(private val context: Context) {

    private object Keys {
        val SAVED_DEVICES = stringPreferencesKey("saved_devices_json")
        val LAST_DEVICE_ID = stringPreferencesKey("last_device_id")
        val AUTO_CONNECT = booleanPreferencesKey("auto_connect")
        val HAPTICS = booleanPreferencesKey("haptics_enabled")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val APP_LANG = stringPreferencesKey("app_lang")
    }

    val prefsFlow: Flow<StoredPrefs> = context.dataStore.data.map { p ->
        StoredPrefs(
            savedDevices = decodeDevices(p[Keys.SAVED_DEVICES]),
            lastDeviceId = p[Keys.LAST_DEVICE_ID].orEmpty(),
            autoConnect = p[Keys.AUTO_CONNECT] ?: true,
            hapticsEnabled = p[Keys.HAPTICS] ?: true,
            themeMode = AppThemeMode.fromId(p[Keys.THEME_MODE]),
            appLanguage = AppLanguage.fromCode(p[Keys.APP_LANG])
        )
    }

    suspend fun snapshot(): StoredPrefs = prefsFlow.first()

    suspend fun saveDevice(device: SavedDevice) {
        context.dataStore.edit { p ->
            val current = decodeDevices(p[Keys.SAVED_DEVICES]).toMutableList()
            current.removeAll { it.id == device.id }
            current.add(0, device.copy(lastConnectedMs = System.currentTimeMillis()))
            p[Keys.SAVED_DEVICES] = encodeDevices(current.take(12))
            p[Keys.LAST_DEVICE_ID] = device.id
        }
    }

    suspend fun removeDevice(id: String) {
        context.dataStore.edit { p ->
            val current = decodeDevices(p[Keys.SAVED_DEVICES]).filterNot { it.id == id }
            p[Keys.SAVED_DEVICES] = encodeDevices(current)
            if (p[Keys.LAST_DEVICE_ID] == id) {
                p[Keys.LAST_DEVICE_ID] = current.firstOrNull()?.id.orEmpty()
            }
        }
    }

    suspend fun setAutoConnect(enabled: Boolean) {
        context.dataStore.edit { it[Keys.AUTO_CONNECT] = enabled }
    }

    suspend fun setHapticsEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.HAPTICS] = enabled }
    }

    suspend fun setThemeMode(mode: AppThemeMode) {
        context.dataStore.edit { it[Keys.THEME_MODE] = mode.id }
    }

    suspend fun setAppLanguage(lang: AppLanguage) {
        context.dataStore.edit { it[Keys.APP_LANG] = lang.code }
    }

    private fun encodeDevices(list: List<SavedDevice>): String {
        val arr = JSONArray()
        for (d in list) {
            arr.put(
                JSONObject()
                    .put("host", d.host)
                    .put("port", d.port)
                    .put("code", d.code)
                    .put("label", d.label)
                    .put("ts", d.lastConnectedMs)
            )
        }
        return arr.toString()
    }

    private fun decodeDevices(raw: String?): List<SavedDevice> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).mapNotNull { i ->
                val o = arr.optJSONObject(i) ?: return@mapNotNull null
                val host = o.optString("host")
                if (host.isBlank()) return@mapNotNull null
                SavedDevice(
                    host = host,
                    port = o.optInt("port", 8765),
                    code = o.optString("code"),
                    label = o.optString("label"),
                    lastConnectedMs = o.optLong("ts", 0L)
                )
            }.sortedByDescending { it.lastConnectedMs }
        }.getOrDefault(emptyList())
    }
}
