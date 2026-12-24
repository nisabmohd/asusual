package app.sprout.habits.ui.more

import app.sprout.habits.ui.components.LocalPendingUndo
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import app.sprout.habits.R
import app.sprout.habits.data.backup.DriveAuth
import app.sprout.habits.data.backup.DriveBackup
import app.sprout.habits.data.backup.DriveResult
import kotlinx.coroutines.launch

/** Connecting Google Drive from the extras sheet: [busy] from the tap until it worked or not. */
class DriveConnect(val busy: Boolean, val connect: () -> Unit)

/**
 * Asks Google for the account and Drive, and remembers the account; [onConnected] then gets the
 * token for the first backup.
 */
@Composable
fun rememberDriveConnect(drive: DriveBackup, onConnected: (token: String) -> Unit, onMessage: (String) -> Unit): DriveConnect {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val app = LocalPendingUndo.current
    // Saveable: the activity can be recreated while Google's screen is open.
    var waiting by rememberSaveable { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    fun failed(message: Int) { busy = false; onMessage(context.getString(message)) }
    fun finish(token: String) {
        busy = true
        // To the end, also when the sheet is closed meanwhile: Google has already said yes.
        app.launch {
            val result = drive.finishConnect(token)
            busy = false
            if (result == DriveResult.DONE) onConnected(token) else onMessage(context.driveMessage(result))
        }
    }
    val consent = rememberLauncherForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) { result ->
        if (!waiting) return@rememberLauncherForActivityResult
        waiting = false
        val token = drive.tokenFrom(result.data)
        when {
            token != null -> finish(token)
            drive.driveRefused(result.data) -> failed(R.string.drive_refused)
            // Backed out of Google's screen: nothing to say.
            drive.backedOut(result.resultCode, result.data) -> busy = false
            else -> failed(R.string.drive_failed)
        }
    }
    return DriveConnect(busy) {
        when {
            busy -> Unit
            !drive.online() -> onMessage(context.driveMessage(DriveResult.OFFLINE))
            else -> {
                busy = true
                scope.launch {
                    when (val auth = drive.connect()) {
                        is DriveAuth.Token -> finish(auth.value)
                        is DriveAuth.NeedsConsent -> { waiting = true; consent.launch(auth.request) }
                        DriveAuth.DriveRefused -> failed(R.string.drive_refused)
                        DriveAuth.Failed -> failed(R.string.drive_failed)
                    }
                }
            }
        }
    }
}
