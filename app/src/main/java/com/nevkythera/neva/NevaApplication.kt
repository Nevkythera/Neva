/**
 * Application entry point; installs the global uncaught-exception handler at startup.
 */

package com.nevkythera.neva

import android.app.Application
import com.nevkythera.neva.util.CrashHandler

class NevaApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        CrashHandler.install(this)
    }
}
