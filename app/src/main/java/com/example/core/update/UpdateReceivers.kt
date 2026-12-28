package com.example.core.update

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.os.Build
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import java.io.File

sealed interface PackageInstallEvent {
    data class PendingUserAction(
        val versionCode: Int,
        val versionName: String,
        val confirmationIntent: Intent?
    ) : PackageInstallEvent

    data class Succeeded(val versionCode: Int, val versionName: String) : PackageInstallEvent

    data class Failed(
        val versionCode: Int,
        val versionName: String,
        val statusCode: Int,
        val message: String
    ) : PackageInstallEvent
}

object UpdateInstallEventBus {
    private val _events = MutableSharedFlow<PackageInstallEvent>(extraBufferCapacity = 8)
    val events: SharedFlow<PackageInstallEvent> = _events.asSharedFlow()

    fun emit(event: PackageInstallEvent) {
        _events.tryEmit(event)
    }
}

/**
 * Non-exported receiver for Android PackageInstaller session commit callbacks.
 */
class UpdateInstallResultReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != ACTION_INSTALL_RESULT) return
        val status = intent.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE)
        val statusMessage = intent.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE).orEmpty()
        val versionName = intent.getStringExtra(EXTRA_VERSION_NAME).orEmpty()
        val versionCode = intent.getIntExtra(EXTRA_VERSION_CODE, 0)

        when (status) {
            PackageInstaller.STATUS_PENDING_USER_ACTION -> {
                val confirmIntent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    intent.getParcelableExtra(Intent.EXTRA_INTENT, Intent::class.java)
                } else {
                    @Suppress("DEPRECATION")
                    intent.getParcelableExtra(Intent.EXTRA_INTENT)
                }
                UpdateInstallEventBus.emit(
                    PackageInstallEvent.PendingUserAction(versionCode, versionName, confirmIntent)
                )
            }
            PackageInstaller.STATUS_SUCCESS -> {
                UpdateInstallEventBus.emit(PackageInstallEvent.Succeeded(versionCode, versionName))
            }
            else -> {
                UpdateInstallEventBus.emit(
                    PackageInstallEvent.Failed(
                        versionCode = versionCode,
                        versionName = versionName,
                        statusCode = status,
                        message = statusMessage.ifBlank { "Installation did not complete (code $status)." }
                    )
                )
            }
        }
    }

    companion object {
        const val ACTION_INSTALL_RESULT = "com.aistudio.momenta.lvngmt.ACTION_UPDATE_INSTALL_RESULT"
        const val EXTRA_VERSION_NAME = "extra_version_name"
        const val EXTRA_VERSION_CODE = "extra_version_code"
    }
}

/**
 * Cleans up downloaded update APKs after Android successfully replaces this package.
 */
class UpdateReplacedReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_MY_PACKAGE_REPLACED) return
        runCatching {
            val dir = File(context.filesDir, "updates")
            if (dir.exists()) {
                dir.listFiles()?.forEach { runCatching { it.delete() } }
            }
        }
    }
}
