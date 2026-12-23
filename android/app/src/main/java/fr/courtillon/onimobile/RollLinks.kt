package fr.courtillon.onimobile

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Environment
import android.os.storage.StorageManager
import android.os.storage.StorageVolume
import android.provider.DocumentsContract
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import fr.courtillon.onimobile.ds.ButtonKind
import fr.courtillon.onimobile.ds.Dialog
import fr.courtillon.onimobile.roll.Drive
import fr.courtillon.onimobile.roll.RollModel
import kotlinx.coroutines.launch
import java.io.File

/** A roll looked for again: `old` the folder it was known at, kept across the picker, `doubt` a folder picked that is unlike it. */
@Stable
class Relink(old: String? = null, doubt: String? = null) {
    var old by mutableStateOf(old)
    var doubt by mutableStateOf(doubt)
    /** Opens the system's picker to look for the roll known at a folder. */
    var find: (String) -> Unit = {}

    fun done() {
        old = null
        doubt = null
    }
}

/** The document of the nearest folder still there above `path`: where the picker opens to look for a roll. */
private fun nearest(path: String): Uri? =
    generateSequence(File(path).parentFile) { it.parentFile }.firstOrNull { it.isDirectory }?.let { documentOf(it.path) }

/**
 * The search for a roll whose folder moved: the system's picker opened where it was; the folder picked is taken for
 * the roll when it holds enough of its photos, else it is put in doubt (see [RelinkDoubt]).
 */
@Composable
fun rememberRelink(roll: RollModel): Relink {
    val relink = rememberSaveable(saver = listSaver<Relink, String?>({ listOf(it.old, it.doubt) }, { Relink(it[0], it[1]) })) { Relink() }
    val scope = rememberCoroutineScope()
    val tree = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        val old = relink.old ?: return@rememberLauncherForActivityResult
        val found = uri?.let(::pathOf)
        // A picker left with nothing picked leaves the roll as it was.
        if (found == null) relink.done() else scope.launch {
            if (roll.unlike(old, found)) relink.doubt = found else {
                relink.done()
                roll.relink(old, found)
            }
        }
    }
    relink.find = { path ->
        relink.old = path
        relink.doubt = null
        tree.launch(nearest(path))
    }
    return relink
}

/** Asks before a folder that holds few of the roll's photos is taken for it: open it anyway, or pick another. */
@Composable
fun RelinkDoubt(roll: RollModel, relink: Relink) {
    val old = relink.old ?: return
    val found = relink.doubt ?: return
    Dialog(stringResource(R.string.relink_unlike, File(old).name), "", relink::done) {
        Key(stringResource(R.string.open_anyway), ButtonKind.ACCENT) {
            relink.done()
            roll.relink(old, found)
        }
        Key(stringResource(R.string.choose_another)) { relink.find(old) }
    }
}

private fun viewOf(folder: Uri) =
    Intent(Intent.ACTION_VIEW).setDataAndType(folder, DocumentsContract.Document.MIME_TYPE_DIR).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)

/** What shows a roll's folder in the system's Files, or null for a folder it cannot name or a phone where no app opens one. */
@Composable
fun rememberFiles(): (String) -> (() -> Unit)? {
    val context = LocalContext.current
    return remember(context) {
        // Asked once: which app opens a folder does not depend on the folder.
        val able = documentOf(Environment.getExternalStorageDirectory().path)?.let { viewOf(it).resolveActivity(context.packageManager) } != null
        // The app that answered may be gone by the time the row is pressed: nothing happens then.
        fun shown(folder: Uri): () -> Unit = {
            try {
                context.startActivity(viewOf(folder))
            } catch (_: ActivityNotFoundException) {
            }
        }
        val show: (String) -> (() -> Unit)? = { path -> documentOf(path)?.takeIf { able }?.let(::shown) }
        show
    }
}

/** Every disk the phone reads now: those plugged in first, where the rolls are, then its own storage. */
fun drivesOf(context: Context): List<Drive> =
    context.getSystemService(StorageManager::class.java)?.storageVolumes.orEmpty().mapNotNull { v ->
        val root = v.directory?.path ?: return@mapNotNull null
        Drive(if (v.isPrimary) context.getString(R.string.drive_own) else v.getDescription(context), root, own = v.isPrimary)
    }.sortedBy { it.own }

/** Where the phone's camera lays its photos. */
fun cameraFolder(): String = File(Environment.getExternalStorageDirectory(), "${Environment.DIRECTORY_DCIM}/Camera").path

/** While the home screen shows, a card put in or taken out is looked at as it happens: a ghost heals, a roll dims. */
@Composable
fun WatchCards(roll: RollModel) {
    val context = LocalContext.current
    DisposableEffect(roll, context) {
        val storage = context.getSystemService(StorageManager::class.java)
        val told = object : StorageManager.StorageVolumeCallback() {
            override fun onStateChanged(volume: StorageVolume) {
                roll.look()
                roll.folders.look()
            }
        }
        storage?.registerStorageVolumeCallback(context.mainExecutor, told)
        onDispose { storage?.unregisterStorageVolumeCallback(told) }
    }
}
