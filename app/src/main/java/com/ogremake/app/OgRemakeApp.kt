package com.ogremake.app

import android.app.Application
import com.ogremake.app.ble.OgBleManager
import com.ogremake.app.service.PreferencesStore

class OgRemakeApp : Application() {

    override fun onCreate() {
        super.onCreate()
        appInstance = this
        prefsStore = PreferencesStore(this)
        bleManager = OgBleManager(this)
        bleManager.updateGoalSteps(prefsStore.getGoalSteps())
    }

    companion object {
        lateinit var appInstance: OgRemakeApp
            private set
        lateinit var bleManager: OgBleManager
            private set
        lateinit var prefsStore: PreferencesStore
            private set
    }
}
