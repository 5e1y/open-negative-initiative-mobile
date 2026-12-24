package fr.courtillon.onimobile.update

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.net.Uri
import android.provider.Settings
import android.util.Log
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import java.io.FileNotFoundException
import java.net.HttpURLConnection
import java.net.URL
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import org.json.JSONObject

/** The latest published APK: the workflow's `publish` job makes it, tagged `android-<versionCode>`. */
private const val LATEST = "https://api.github.com/repos/5e1y/open-negative-initiative-mobile/releases/latest"

internal class Release(val code: Long, val url: String, val size: Long)

/** The version code a release's tag names; none for a tag of another kind. */
internal fun codeOf(tag: String): Long? = if (tag.startsWith("android-")) tag.removePrefix("android-").toLongOrNull() else null

internal sealed interface Update {
    data object Idle : Update
    data object Checking : Update
    data class Current(val code: Long) : Update
    data class Downloading(val percent: Int) : Update
    data object Installing : Update
    data object Failed : Update
}

/**
 * The installer's question, held from its coming to its answer: Android drops without a word a screen raised by an app out
 * of sight, so one that comes then waits for the app's return, and the key raises it again.
 */
internal class Question {
    private var raise: (() -> Unit)? = null
    private var raised = false
    /** Whether the app is on the screen. */
    var inView = false
        set(on) {
            field = on
            if (on && !raised) again()
        }

    fun ask(raise: () -> Unit) {
        this.raise = raise
        raised = false
        if (inView) again()
    }

    /** The question raised, if one waits for its answer; false with none. */
    fun again(): Boolean {
        val r = raise ?: return false
        raised = true
        r()
        return true
    }

    fun answered() {
        raise = null
    }
}

/** The one update under way, read by Home's key and ended by the system's installer. */
internal object Updater {
    var state by mutableStateOf<Update>(Update.Idle)
    val question = Question()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    /** Downloads and installs the latest release if it is newer; first asks the system's leave to install, once. */
    fun start(context: Context) {
        if (state == Update.Checking || state is Update.Downloading) return
        // Downloaded already, it waits for its answer alone.
        if (state == Update.Installing && question.again()) return
        val app = context.applicationContext
        if (!app.packageManager.canRequestPackageInstalls()) {
            context.startActivity(Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${app.packageName}")))
            return
        }
        state = Update.Checking
        scope.launch {
            try {
                val mine = app.packageManager.getPackageInfo(app.packageName, 0).longVersionCode
                val release = latest()
                if (release == null || release.code <= mine) state = Update.Current(mine) else install(app, release)
            } catch (e: Exception) {
                Log.w("oni-update", e)
                state = Update.Failed
            }
        }
    }

    private fun connection(url: String) = (URL(url).openConnection() as HttpURLConnection).apply {
        connectTimeout = 15_000
        readTimeout = 30_000
    }

    /** None while nothing is published: GitHub then answers 404. */
    private fun latest(): Release? {
        val body = try {
            connection(LATEST).inputStream.bufferedReader().use { it.readText() }
        } catch (_: FileNotFoundException) {
            return null
        }
        val json = JSONObject(body)
        val code = codeOf(json.getString("tag_name")) ?: return null
        val apk = json.getJSONArray("assets").getJSONObject(0)
        return Release(code, apk.getString("browser_download_url"), apk.getLong("size"))
    }

    /** The APK streamed into an install session, which Android checks for the same signature before it replaces ONI. */
    private fun install(app: Context, release: Release) {
        val installer = app.packageManager.packageInstaller
        val params = PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL).apply {
            setAppPackageName(app.packageName)
            setSize(release.size)
        }
        state = Update.Downloading(0)
        val id = installer.createSession(params)
        try {
            installer.openSession(id).use { session ->
                session.openWrite("oni.apk", 0, release.size).use { out ->
                    connection(release.url).inputStream.use { input ->
                        val chunk = ByteArray(1 shl 16)
                        var done = 0L
                        while (true) {
                            val n = input.read(chunk)
                            if (n < 0) break
                            out.write(chunk, 0, n)
                            done += n
                            state = Update.Downloading((done * 100 / release.size).toInt())
                        }
                    }
                    session.fsync(out)
                }
                state = Update.Installing
                // Mutable: the installer writes its answer into the intent.
                val answer = PendingIntent.getBroadcast(
                    app, id, Intent(app, UpdateReceiver::class.java), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE,
                )
                session.commit(answer.intentSender)
            }
        } catch (e: Exception) {
            runCatching { installer.abandonSession(id) }
            throw e
        }
    }
}

/** The installer's answers: its question to the person, or why it stopped. A success replaces the app, unanswered. */
class UpdateReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        when (intent.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE)) {
            PackageInstaller.STATUS_PENDING_USER_ACTION -> {
                @Suppress("DEPRECATION")
                val question = intent.getParcelableExtra<Intent>(Intent.EXTRA_INTENT) ?: return
                val app = context.applicationContext
                Updater.question.ask { app.startActivity(question.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
                return
            }
            PackageInstaller.STATUS_SUCCESS -> {}
            PackageInstaller.STATUS_FAILURE_ABORTED -> Updater.state = Update.Idle
            else -> {
                Log.w("oni-update", intent.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE).orEmpty())
                Updater.state = Update.Failed
            }
        }
        Updater.question.answered()
    }
}
