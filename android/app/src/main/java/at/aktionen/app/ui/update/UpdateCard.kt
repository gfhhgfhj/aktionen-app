package at.aktionen.app.ui.update

import android.content.Intent
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import at.aktionen.app.R
import at.aktionen.app.data.update.Releases
import at.aktionen.app.data.update.UpdateInfo
import at.aktionen.app.data.update.UpdateState
import at.aktionen.app.ui.format.Formats
import at.aktionen.app.ui.format.displayLocale
import kotlin.math.roundToInt

/** "Neue Version ist da": what is new, and one button that does the rest. */
@Composable
fun UpdateCard(state: UpdateState, onUpdate: () -> Unit, modifier: Modifier = Modifier) {
    val info: UpdateInfo = when (state) {
        UpdateState.None -> return
        is UpdateState.Available -> state.info
        is UpdateState.Downloading -> state.info
        is UpdateState.Installing -> state.info
        is UpdateState.Ready -> state.info
    }
    val context = LocalContext.current
    val locale = displayLocale()
    var explain by rememberSaveable { mutableStateOf(false) }
    // Back from Android's setting: go on by itself if it was switched on.
    val allow = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        if (context.packageManager.canRequestPackageInstalls()) onUpdate()
    }

    if (explain) {
        AlertDialog(
            onDismissRequest = { explain = false },
            title = { Text(stringResource(R.string.update_allow_title), style = MaterialTheme.typography.titleLarge) },
            text = { Text(stringResource(R.string.update_allow_body, stringResource(R.string.app_name)), style = MaterialTheme.typography.bodyLarge) },
            confirmButton = {
                TextButton(
                    onClick = {
                        explain = false
                        allow.launch(Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, "package:${context.packageName}".toUri()))
                    },
                    modifier = Modifier.heightIn(min = 48.dp),
                ) { Text(stringResource(R.string.update_allow_next)) }
            },
            dismissButton = {
                TextButton(onClick = { explain = false }, modifier = Modifier.heightIn(min = 48.dp)) { Text(stringResource(R.string.action_cancel)) }
            },
        )
    }

    Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.secondaryContainer,
        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(stringResource(R.string.update_title), style = MaterialTheme.typography.titleMedium)
            when (state) {
                is UpdateState.Downloading -> {
                    val percent = Formats.percent((state.progress * 100).roundToInt(), locale)
                    Text(stringResource(R.string.update_downloading, percent), style = MaterialTheme.typography.bodyMedium)
                    LinearProgressIndicator(progress = { state.progress }, modifier = Modifier.fillMaxWidth())
                }
                is UpdateState.Installing -> {
                    Text(stringResource(R.string.update_installing), style = MaterialTheme.typography.bodyMedium)
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                }
                is UpdateState.Ready -> Text(stringResource(R.string.update_ready), style = MaterialTheme.typography.bodyMedium)
                else -> {
                    if (state is UpdateState.Available && state.failed) {
                        Text(stringResource(R.string.update_failed), style = MaterialTheme.typography.titleSmall)
                    }
                    Releases.notes(info.notes, german = locale.language == "de").take(MAX_NOTES).forEach {
                        Text("• $it", style = MaterialTheme.typography.bodyMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    }
                    Text(stringResource(R.string.update_list_kept), style = MaterialTheme.typography.bodyMedium)
                }
            }
            if (state is UpdateState.Available || state is UpdateState.Ready) {
                Button(
                    onClick = { if (context.packageManager.canRequestPackageInstalls()) onUpdate() else explain = true },
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
                ) {
                    Text(stringResource(if (state is UpdateState.Ready) R.string.update_install else R.string.update_button))
                }
            }
        }
    }
}

private const val MAX_NOTES = 3
