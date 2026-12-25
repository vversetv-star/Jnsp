package com.example.game.storage

import android.content.Context
import com.example.game.model.PlayerSave
import org.json.JSONObject

class GameSaveStore(context: Context) {
    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun hasSave(): Boolean = prefs.contains(KEY_SAVE_JSON)

    fun loadSave(): PlayerSave? {
        val raw = prefs.getString(KEY_SAVE_JSON, null) ?: return null
        return try {
            val j = JSONObject(raw)
            PlayerSave(
                lv = j.optInt("lv", 1).coerceAtLeast(1),
                xp = j.optInt("xp", 0).coerceAtLeast(0),
                storyStep = j.optInt("m", 0).coerceIn(0, 5),
                killCount = j.optInt("k", 0).coerceAtLeast(0),
                worldIndex = j.optInt("w", 0).coerceIn(0, 2),
                hp = j.optDouble("hp", 100.0).toFloat().coerceAtLeast(1f),
                en = j.optDouble("en", 100.0).toFloat().coerceAtLeast(0f),
                upgradeHealth = j.optInt("upH", 0).coerceAtLeast(0),
                upgradeEnergy = j.optInt("upE", 0).coerceAtLeast(0),
                upgradeDamage = j.optInt("upD", 0).coerceAtLeast(0),
                upgradePoints = j.optInt("pt", 0).coerceAtLeast(0),
                x = j.optDouble("x", 0.0).toFloat().coerceIn(-145f, 145f),
                z = j.optDouble("z", 0.0).toFloat().coerceIn(-145f, 145f)
            )
        } catch (_: Exception) {
            null
        }
    }

    fun persistSave(save: PlayerSave) {
        val j = JSONObject().apply {
            put("lv", save.lv)
            put("xp", save.xp)
            put("m", save.storyStep)
            put("k", save.killCount)
            put("w", save.worldIndex)
            put("hp", save.hp.toDouble())
            put("en", save.en.toDouble())
            put("upH", save.upgradeHealth)
            put("upE", save.upgradeEnergy)
            put("upD", save.upgradeDamage)
            put("pt", save.upgradePoints)
            put("x", save.x.toDouble())
            put("z", save.z.toDouble())
        }
        prefs.edit().putString(KEY_SAVE_JSON, j.toString()).apply()
    }

    var isMuted: Boolean
        get() = prefs.getBoolean(KEY_MUTED, false)
        set(value) = prefs.edit().putBoolean(KEY_MUTED, value).apply()

    var graphicsQuality: Int
        get() = prefs.getInt(KEY_GRAPHICS, 1).coerceIn(0, 2)
        set(value) = prefs.edit().putInt(KEY_GRAPHICS, value.coerceIn(0, 2)).apply()

    var cameraSpeed: Int
        get() = prefs.getInt(KEY_CAM_SPEED, 1).coerceIn(1, 3)
        set(value) = prefs.edit().putInt(KEY_CAM_SPEED, value.coerceIn(1, 3)).apply()

    private companion object {
        const val PREFS_NAME = "jnsp_game_prefs"
        const val KEY_SAVE_JSON = "save_state_json"
        const val KEY_MUTED = "muted"
        const val KEY_GRAPHICS = "graphics_quality"
        const val KEY_CAM_SPEED = "camera_speed"
    }
}
