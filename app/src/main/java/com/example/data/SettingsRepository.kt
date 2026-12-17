package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.settingsDataStore: DataStore<Preferences> by preferencesDataStore(name = "strideguard_settings")

class SettingsRepository(private val context: Context) {

    private object Keys {
        val IDLE_TIMEOUT_SECONDS = intPreferencesKey("idle_timeout_seconds")
        val ALARM_INTERVAL_SECONDS = intPreferencesKey("alarm_interval_seconds")
        val STATIONARY_GRACE_SECONDS = intPreferencesKey("stationary_grace_seconds")
        val MOTION_SENSITIVITY = stringPreferencesKey("motion_sensitivity")
        val ENERGY_EFFICIENT_MODE = booleanPreferencesKey("energy_efficient_mode")
        val DARK_MODE_ENABLED = booleanPreferencesKey("dark_mode_enabled")
        val ALARM_SOUND_ENABLED = booleanPreferencesKey("alarm_sound_enabled")
        val ALARM_SOUND_STYLE = stringPreferencesKey("alarm_sound_style")
        val AUTO_SEND_DIRECT_SMS = booleanPreferencesKey("auto_send_direct_sms")
        val AUTO_LAUNCH_ALERT_ACTION = booleanPreferencesKey("auto_open_map_composer_v2")
    }

    val settingsFlow: Flow<UserSettings> = context.settingsDataStore.data.map { prefs ->
        val sensitivityName = prefs[Keys.MOTION_SENSITIVITY] ?: MotionSensitivity.BALANCED.name
        val sensitivity = MotionSensitivity.entries.firstOrNull { it.name == sensitivityName }
            ?: MotionSensitivity.BALANCED

        val styleName = prefs[Keys.ALARM_SOUND_STYLE] ?: AlarmSoundStyle.BUZZER.name
        val alarmStyle = AlarmSoundStyle.entries.firstOrNull { it.name == styleName }
            ?: AlarmSoundStyle.BUZZER

        UserSettings(
            idleTimeoutSeconds = prefs[Keys.IDLE_TIMEOUT_SECONDS] ?: 120,
            alarmIntervalSeconds = prefs[Keys.ALARM_INTERVAL_SECONDS] ?: 10,
            stationaryGraceSeconds = prefs[Keys.STATIONARY_GRACE_SECONDS] ?: 4,
            motionSensitivity = sensitivity,
            energyEfficientMode = prefs[Keys.ENERGY_EFFICIENT_MODE] ?: true,
            darkModeEnabled = prefs[Keys.DARK_MODE_ENABLED] ?: false,
            alarmSoundEnabled = prefs[Keys.ALARM_SOUND_ENABLED] ?: true,
            alarmSoundStyle = alarmStyle,
            autoSendDirectSms = prefs[Keys.AUTO_SEND_DIRECT_SMS] ?: true,
            autoLaunchAlertAction = prefs[Keys.AUTO_LAUNCH_ALERT_ACTION] ?: false
        )
    }

    suspend fun setIdleTimeoutSeconds(seconds: Int) {
        context.settingsDataStore.edit { it[Keys.IDLE_TIMEOUT_SECONDS] = seconds.coerceIn(15, 900) }
    }

    suspend fun setAlarmIntervalSeconds(seconds: Int) {
        context.settingsDataStore.edit { it[Keys.ALARM_INTERVAL_SECONDS] = seconds.coerceIn(5, 30) }
    }

    suspend fun setStationaryGraceSeconds(seconds: Int) {
        context.settingsDataStore.edit { it[Keys.STATIONARY_GRACE_SECONDS] = seconds.coerceIn(2, 15) }
    }

    suspend fun setMotionSensitivity(sensitivity: MotionSensitivity) {
        context.settingsDataStore.edit { it[Keys.MOTION_SENSITIVITY] = sensitivity.name }
    }

    suspend fun setEnergyEfficientMode(enabled: Boolean) {
        context.settingsDataStore.edit { it[Keys.ENERGY_EFFICIENT_MODE] = enabled }
    }

    suspend fun setDarkModeEnabled(enabled: Boolean) {
        context.settingsDataStore.edit { it[Keys.DARK_MODE_ENABLED] = enabled }
    }

    suspend fun setAlarmSoundEnabled(enabled: Boolean) {
        context.settingsDataStore.edit { it[Keys.ALARM_SOUND_ENABLED] = enabled }
    }

    suspend fun setAlarmSoundStyle(style: AlarmSoundStyle) {
        context.settingsDataStore.edit { it[Keys.ALARM_SOUND_STYLE] = style.name }
    }

    suspend fun setAutoSendDirectSms(enabled: Boolean) {
        context.settingsDataStore.edit { it[Keys.AUTO_SEND_DIRECT_SMS] = enabled }
    }

    suspend fun setAutoLaunchAlertAction(enabled: Boolean) {
        context.settingsDataStore.edit { it[Keys.AUTO_LAUNCH_ALERT_ACTION] = enabled }
    }
}
