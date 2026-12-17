package com.ogremake.app.ble

import java.util.UUID

object CrrepaUuids {
    val CCCD: UUID = UUID.fromString("00002902-0000-1000-8000-00805f9b34fb")

    // Primary Crrepa / MoYoung GATT Service and Characteristics (*feea*)
    const val SERVICE_CRREPA_SHORT = "feea"
    const val CHAR_FEE1_SHORT = "fee1" // Notify (live steps / auxiliary)
    const val CHAR_FEE2_SHORT = "fee2" // Write (main commands & wallpaper chunks)
    const val CHAR_FEE3_SHORT = "fee3" // Notify (main FE EA packet stream)
    const val CHAR_FEE5_SHORT = "fee5" // Write (auxiliary)
    const val CHAR_FEE6_SHORT = "fee6" // Write (auxiliary)
    const val CHAR_FEE7_SHORT = "fee7" // Notify (ECG)
    const val CHAR_FEE8_SHORT = "fee8" // Notify (ECG)

    // Standard GATT Services
    const val SERVICE_DEVICE_INFO_SHORT = "180a"
    const val CHAR_MODEL_NUMBER_SHORT = "2a24"
    const val CHAR_SOFTWARE_REVISION_SHORT = "2a28"
    const val CHAR_MANUFACTURER_NAME_SHORT = "2a29"

    const val SERVICE_BATTERY_SHORT = "180f"
    const val CHAR_BATTERY_LEVEL_SHORT = "2a19"

    const val SERVICE_HEART_RATE_SHORT = "180d"
    const val CHAR_HEART_RATE_MEASUREMENT_SHORT = "2a37"

    val SERVICE_CRREPA: UUID = UUID.fromString("0000feea-0000-1000-8000-00805f9b34fb")
}
