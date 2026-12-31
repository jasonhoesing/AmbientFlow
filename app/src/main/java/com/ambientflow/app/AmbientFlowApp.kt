package com.ambientflow.app

import android.app.ActivityManager
import android.app.Application
import android.app.ApplicationExitInfo
import android.content.Context
import android.os.Build
import com.ambientflow.app.service.PlaybackStateStore

class AmbientFlowApp : Application() {
    override fun onCreate() {
        super.onCreate()
        PlaybackStateStore.init(this)
        if (PlaybackStateStore.shouldResumeAfterRestart() && !PlaybackStateStore.state.value.isPlaying) {
            val exitDetail = readLastExitReason()
            val suffix = if (exitDetail != null) " ($exitDetail)" else ""
            PlaybackStateStore.appendLog("Process restarted by OS while playing$suffix")
        }
    }

    private fun readLastExitReason(): String? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return null
        return try {
            val am = getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager ?: return null
            val info = am.getHistoricalProcessExitReasons(packageName, 0, 1).firstOrNull() ?: return null
            val reasonName = when (info.reason) {
                ApplicationExitInfo.REASON_EXIT_SELF -> "EXIT_SELF"
                ApplicationExitInfo.REASON_SIGNALED -> "SIGNALED"
                ApplicationExitInfo.REASON_LOW_MEMORY -> "LOW_MEMORY"
                ApplicationExitInfo.REASON_CRASH -> "CRASH"
                ApplicationExitInfo.REASON_CRASH_NATIVE -> "CRASH_NATIVE"
                ApplicationExitInfo.REASON_ANR -> "ANR"
                ApplicationExitInfo.REASON_INITIALIZATION_FAILURE -> "INIT_FAILURE"
                ApplicationExitInfo.REASON_PERMISSION_CHANGE -> "PERMISSION_CHANGE"
                ApplicationExitInfo.REASON_EXCESSIVE_RESOURCE_USAGE -> "EXCESSIVE_RESOURCE_USAGE"
                ApplicationExitInfo.REASON_USER_REQUESTED -> "USER_REQUESTED"
                ApplicationExitInfo.REASON_USER_STOPPED -> "USER_STOPPED"
                ApplicationExitInfo.REASON_DEPENDENCY_DIED -> "DEPENDENCY_DIED"
                ApplicationExitInfo.REASON_OTHER -> "OTHER"
                ApplicationExitInfo.REASON_FREEZER -> "FREEZER"
                ApplicationExitInfo.REASON_PACKAGE_STATE_CHANGE -> "PACKAGE_STATE_CHANGE"
                ApplicationExitInfo.REASON_PACKAGE_UPDATED -> "PACKAGE_UPDATED"
                else -> "REASON_${info.reason}"
            }
            val desc = info.description?.takeIf { it.isNotBlank() }?.take(80)
            if (desc != null) "$reasonName: $desc" else reasonName
        } catch (_: Throwable) {
            null
        }
    }
}
