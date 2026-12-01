// SPDX-License-Identifier: GPL-2.0-or-later
//
// N64 Plus integration adapter. Dolphin remains GPL-2.0-or-later.

package org.dolphinemu.dolphinemu

import android.app.Activity
import android.app.Application
import android.content.Context
import android.hardware.usb.UsbManager
import org.dolphinemu.dolphinemu.utils.ActivityTracker
import org.dolphinemu.dolphinemu.utils.DirectoryInitialization
import org.dolphinemu.dolphinemu.utils.GCAdapter
import org.dolphinemu.dolphinemu.utils.WiimoteAdapter

/**
 * Hosts Dolphin's process-wide Android initialization inside the existing
 * Lemuroid Application. This deliberately is not an Application subclass:
 * Android permits exactly one Application instance per process.
 */
object DolphinRuntime {
    @Volatile
    private var initialized = false

    @Volatile
    private var hostApplication: Application? = null

    private var activityTracker: ActivityTracker? = null

    /**
     * Must be called once from the host Application.onCreate(), in the process
     * that will host Dolphin's activities. Safe to call more than once.
     */
    @JvmStatic
    @Synchronized
    fun initialize(application: Application) {
        if (initialized) return

        val app = application.applicationContext as Application
        hostApplication = app

        val tracker = ActivityTracker()
        activityTracker = tracker
        app.registerActivityLifecycleCallbacks(tracker)

        // Dolphin's JNI entry points are used by DirectoryInitialization and
        // the emulation frontend, so load the native library before either.
        System.loadLibrary("main")

        val usbManager = app.getSystemService(Context.USB_SERVICE) as UsbManager
        GCAdapter.manager = usbManager
        WiimoteAdapter.manager = usbManager

        if (DirectoryInitialization.shouldStart(app)) {
            DirectoryInitialization.start(app)
        }

        initialized = true
    }

    @JvmStatic
    fun isInitialized(): Boolean = initialized

    @JvmStatic
    fun getAppContext(): Context =
        checkNotNull(hostApplication) {
            "DolphinRuntime.initialize() must be called from the host Application first"
        }.applicationContext

    @JvmStatic
    fun getAppActivity(): Activity? = activityTracker?.currentActivity
}
