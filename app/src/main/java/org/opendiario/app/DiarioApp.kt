package org.opendiario.app

import android.app.Application
import org.opendiario.app.reminder.ReminderNotifications

class DiarioApp : Application() {
    override fun onCreate() {
        super.onCreate()
        ReminderNotifications.ensureChannel(this)
    }
}
