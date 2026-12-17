package com.example.data

enum class MotionSensitivity(
    val label: String,
    val description: String,
    val accelThresholdMps2: Float
) {
    HIGH(
        label = "High",
        description = "Detects gentle walking or slight hand movement",
        accelThresholdMps2 = 0.65f
    ),
    BALANCED(
        label = "Balanced",
        description = "Tuned for steady jogging and running strides",
        accelThresholdMps2 = 1.15f
    ),
    LOW(
        label = "Low",
        description = "Requires clear running motion; ignores small shifts",
        accelThresholdMps2 = 1.85f
    )
}

enum class AlarmSoundStyle(
    val label: String,
    val description: String
) {
    BUZZER(
        label = "Loud Buzzer + Vibrate",
        description = "High-contrast electronic buzz on Alarm stream"
    ),
    ALARM_RINGTONE(
        label = "System Alarm Ringtone + Vibrate",
        description = "Plays your phone's default alarm sound"
    ),
    VIBRATE_ONLY(
        label = "Vibrate Only",
        description = "Silent haptic pulse without audio"
    )
}

data class UserSettings(
    val idleTimeoutSeconds: Int = 120,
    val alarmIntervalSeconds: Int = 10,
    val stationaryGraceSeconds: Int = 4,
    val motionSensitivity: MotionSensitivity = MotionSensitivity.BALANCED,
    val energyEfficientMode: Boolean = true,
    val darkModeEnabled: Boolean = false,
    val alarmSoundEnabled: Boolean = true,
    val alarmSoundStyle: AlarmSoundStyle = AlarmSoundStyle.BUZZER,
    val autoSendDirectSms: Boolean = true,
    val autoLaunchAlertAction: Boolean = false
)
