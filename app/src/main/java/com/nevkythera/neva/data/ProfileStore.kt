/**
 * Local persistence for account profile fields and the device-spoofing template library,
 * backed by SharedPreferences + kotlinx.serialization.
 */

package com.nevkythera.neva.data

import android.content.Context
import com.nevkythera.neva.api.ApiConfig
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

@Serializable
data class DeviceProfile(
    val alias: String = "默认机型",
    val brand: String = "Generic",
    val model: String = "Android Device",
    val isSelected: Boolean = false,
)

class ProfileStore(context: Context) {

    private val prefs = context.applicationContext.getSharedPreferences(
        PREF_NAME,
        Context.MODE_PRIVATE,
    )

    var nickname: String
        get() = prefs.getString(KEY_NICKNAME, "").orEmpty()
        set(value) = prefs.edit().putString(KEY_NICKNAME, value).apply()

    var qqNumber: String
        get() = prefs.getString(KEY_QQ, "").orEmpty()
        set(value) = prefs.edit().putString(KEY_QQ, value).apply()

    fun getDevices(): List<DeviceProfile> {
        val raw = prefs.getString(KEY_DEVICES, "").orEmpty()
        if (raw.isEmpty()) return listOf(DeviceProfile(isSelected = true))
        return runCatching { ApiConfig.json.decodeFromString<List<DeviceProfile>>(raw) }
            .getOrDefault(listOf(DeviceProfile(isSelected = true)))
    }

    fun saveDevices(devices: List<DeviceProfile>) {
        prefs.edit()
            .putString(KEY_DEVICES, ApiConfig.json.encodeToString(devices))
            .apply()
    }

    fun selectedDevice(): DeviceProfile =
        getDevices().firstOrNull { it.isSelected } ?: getDevices().firstOrNull() ?: DeviceProfile()

    fun selectDevice(alias: String) {
        saveDevices(getDevices().map { it.copy(isSelected = it.alias == alias) })
    }

    fun updateCurrentDevice(alias: String, brand: String, model: String) {
        val current = selectedDevice()
        saveDevices(getDevices().map { device ->
            if (device.alias == current.alias) {
                device.copy(alias = alias, brand = brand, model = model, isSelected = true)
            } else {
                device
            }
        })
    }

    fun importGuise(json: String): Int {
        val root = runCatching { ApiConfig.json.parseToJsonElement(json) }.getOrNull() ?: return 0
        val elements: JsonArray = when (root) {
            is JsonArray -> root
            is JsonObject -> JsonArray(listOf(root))
            else -> return 0
        }

        val imported = mutableListOf<DeviceProfile>()
        for (element in elements) {
            if (element !is JsonObject) continue
            val name = element.primitive("name")?.ifEmpty { "未命名配置" } ?: "未命名配置"
            val configStr = element.primitive("configuration")
            var brand = "Generic"
            var model = "Android Device"
            if (!configStr.isNullOrEmpty()) {
                val config = runCatching { ApiConfig.json.parseToJsonElement(configStr) }.getOrNull()
                if (config is JsonObject) {
                    brand = config.primitive("brand")?.ifEmpty { brand } ?: brand
                    model = config.primitive("model")?.ifEmpty { model } ?: model
                }
            }
            imported.add(DeviceProfile(alias = name, brand = brand, model = model))
        }
        if (imported.isEmpty()) return 0

        val merged = getDevices().toMutableList()
        var added = 0
        imported.forEach { profile ->
            val index = merged.indexOfFirst { it.alias == profile.alias }
            if (index >= 0) {
                merged[index] = profile.copy(isSelected = merged[index].isSelected)
            } else {
                merged.add(profile)
                added++
            }
        }
        saveDevices(merged)
        return added
    }

    private fun JsonObject.primitive(key: String): String? =
        (this[key] as? JsonPrimitive)?.content

    private companion object {
        const val PREF_NAME = "neva_profile"
        const val KEY_NICKNAME = "nickname"
        const val KEY_QQ = "qq"
        const val KEY_DEVICES = "devices"
    }
}
