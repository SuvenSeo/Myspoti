package com.music.spotui.data.api

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.text.format.Formatter
import app.myspoti.engine.R
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import java.io.File
import java.util.concurrent.TimeUnit

/**
 * Downloads a release's APK and installs it over this app with Android's package
 * installer: the system asks the user to confirm, nothing opens in a browser.
 * The APK is signed with the same key as the installed app, or Android refuses it.
 */
object AppUpdater {
    sealed interface State {
        data object Idle : State
        data object Connecting : State
        data class Downloading(val downloaded: Long, val total: Long) : State {
            val progress: Float get() = if (total > 0) (downloaded.toDouble() / total).toFloat().coerceIn(0f, 1f) else -1f
        }
        data object Verifying : State
        /** Handed to the system installer, waiting for the user's confirmation. */
        data object Installing : State
        /** Android needs "Install unknown apps" allowed for Myspoti first. */
        data object NeedsPermission : State
        data class Failed(val message: String) : State

        val busy: Boolean get() = this is Downloading || this == Connecting || this == Verifying || this == Installing
        val indicator: Float? get() = when (this) {
            is Downloading -> progress
            Connecting, Verifying -> -1f
            else -> null
        }
    }

    private val _state = MutableStateFlow<State>(State.Idle)
    val state: StateFlow<State> = _state

    private const val ACTION = "app.myspoti.UPDATE_STATUS"
    private val http by lazy {
        app.myspoti.host.android.SharedHttp.base.newBuilder().connectTimeout(20, TimeUnit.SECONDS).readTimeout(60, TimeUnit.SECONDS).build()
    }

    /** Android lets this app install packages (the "Install unknown apps" switch). */
    fun canInstall(context: Context): Boolean = context.packageManager.canRequestPackageInstalls()

    /** The system page with Myspoti's "Install unknown apps" switch. */
    fun openInstallSettings(context: Context) {
        context.startActivity(
            Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${context.packageName}"))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
        )
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val downloads by lazy { UpdateDownload(http) }

    /** The update lives outside the prompt's composition, so rotation or closing About won't cancel it. */
    @Synchronized
    fun update(context: Context, release: UpdateChecker.Release) {
        if (_state.value.busy) return
        val app = context.applicationContext
        if (!canInstall(app)) { _state.value = State.NeedsPermission; return }
        _state.value = State.Connecting
        scope.launch {
            val apk = downloads.fileFor(File(app.cacheDir, "updates"), release)
            var verifiedTransfer = false
            var outcome: State? = null
            try {
                withContext(Dispatchers.IO) {
                    fun transfer() = downloads.download(
                        release, apk,
                        connecting = { _state.value = State.Connecting },
                        downloading = { bytes, total -> _state.value = State.Downloading(bytes, total) },
                        verifying = { _state.value = State.Verifying },
                    )
                    try {
                        transfer()
                    } catch (e: java.io.IOException) {
                        // A single automatic resume for an interrupted stream. HTTP failures are
                        // still reported normally; do not spin or repeatedly redownload.
                        if (!apk.exists() || apk.length() <= 0 ||
                            e !is java.net.SocketException && e !is java.net.SocketTimeoutException &&
                            e !is java.net.ProtocolException && e !is java.io.EOFException) throw e
                        transfer()
                    }
                }
                verifiedTransfer = true
                verify(app, apk)
                install(app, apk)
            } catch (e: kotlinx.coroutines.CancellationException) {
                outcome = State.Idle
                throw e
            } catch (e: Exception) {
                android.util.Log.w("AppUpdater", "update failed", e)
                outcome = State.Failed(e.message ?: e.javaClass.simpleName)
            } finally {
                // PackageInstaller holds its own copy, and rejected complete files must not
                // be resumed. An interrupted transfer can keep only its digest-bound partial.
                if (verifiedTransfer) withContext(kotlinx.coroutines.NonCancellable + Dispatchers.IO) {
                    downloads.forget(apk)
                }
                outcome?.let { _state.value = it }
            }
        }
    }

    fun reset() { if (!_state.value.busy) _state.value = State.Idle }

    fun statusText(context: Context, state: State): String? = when (state) {
        State.Idle -> null
        State.Connecting -> context.getString(R.string.update_connecting)
        is State.Downloading -> {
            val downloaded = Formatter.formatShortFileSize(context, state.downloaded)
            if (state.total > 0) context.getString(R.string.update_download_amount,
                downloaded, Formatter.formatShortFileSize(context, state.total))
            else context.getString(R.string.update_download_unknown, downloaded)
        }
        State.Verifying -> context.getString(R.string.update_verifying)
        State.Installing -> context.getString(R.string.update_installing)
        State.NeedsPermission -> context.getString(R.string.update_needs_permission)
        is State.Failed -> context.getString(R.string.update_failed, state.message)
    }

    /**
     * The downloaded APK is this app, newer, and signed with the same key as the installed copy. Android checks the
     * key too, but only after the user confirms; this stops a wrong file before the install dialog appears.
     */
    private suspend fun verify(context: Context, apk: File) = withContext(Dispatchers.IO) {
        val pm = context.packageManager
        val info = pm.getPackageArchiveInfo(apk.path, android.content.pm.PackageManager.GET_SIGNING_CERTIFICATES)
            ?: throw java.io.IOException("the download is not an app")
        if (info.packageName != context.packageName) throw java.io.IOException("the download is another app (${info.packageName})")
        val installed = pm.getPackageInfo(context.packageName, 0)
        if (info.longVersionCode <= installed.longVersionCode) throw java.io.IOException("the download is not newer than this version")
        val signers = info.signingInfo?.apkContentsSigners.orEmpty()
        if (signers.isEmpty() || signers.any { !pm.hasSigningCertificate(context.packageName, it.toByteArray(), android.content.pm.PackageManager.CERT_INPUT_RAW_X509) })
            throw java.io.IOException("the download is not signed with this app's key")
    }

    /** Streams the APK into an installer session; [StatusReceiver] gets the outcome. */
    private suspend fun install(context: Context, apk: File) = withContext(Dispatchers.IO) {
        _state.value = State.Installing
        val installer = context.packageManager.packageInstaller
        val params = PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL).apply {
            setAppPackageName(context.packageName)
            setSize(apk.length())
            // User action stays required (the default): without the
            // UPDATE_PACKAGES_WITHOUT_USER_ACTION permission a NOT_REQUIRED flag
            // would be ignored anyway; the confirmation is the user's last check.
        }
        val id = installer.createSession(params)
        var committed = false
        try {
            installer.openSession(id).use { session ->
                session.openWrite("myspoti.apk", 0, apk.length()).use { out ->
                    apk.inputStream().use { it.copyTo(out) }
                    session.fsync(out)
                }
                val callback = PendingIntent.getBroadcast(
                    context, id,
                    Intent(ACTION).setPackage(context.packageName).setClass(context, StatusReceiver::class.java),
                    // Mutable: the installer adds the status extras.
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE,
                )
                session.commit(callback.intentSender)
                committed = true
            }
        } finally {
            // A session that never reached the commit would stay open, holding a copy of the APK.
            if (!committed) runCatching { installer.abandonSession(id) }
        }
    }

    /** The installer's answer: ask the user to confirm, or report the failure. */
    class StatusReceiver : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            when (val status = intent.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE)) {
                PackageInstaller.STATUS_PENDING_USER_ACTION -> {
                    @Suppress("DEPRECATION")
                    val confirm = if (Build.VERSION.SDK_INT >= 33) intent.getParcelableExtra(Intent.EXTRA_INTENT, Intent::class.java)
                        else intent.getParcelableExtra(Intent.EXTRA_INTENT)
                    confirm?.let { context.startActivity(it.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
                }
                // On success this process is replaced by the new version.
                PackageInstaller.STATUS_SUCCESS -> _state.value = State.Idle
                PackageInstaller.STATUS_FAILURE_ABORTED -> _state.value = State.Idle
                else -> _state.value = State.Failed(
                    intent.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE) ?: "install status $status",
                )
            }
        }
    }
}
