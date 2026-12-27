package io.github.tobipeterg.brushcompanion.ui.settings

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavHostController
import io.github.tobipeterg.brushcompanion.R
import io.github.tobipeterg.brushcompanion.BrushCompanionApp
import io.github.tobipeterg.brushcompanion.ble.BleLog
import io.github.tobipeterg.brushcompanion.data.buildDebugReport
import io.github.tobipeterg.brushcompanion.ui.home.RawLogCard
import java.io.File

/** Debug page: last crash and the raw BLE log, both selectable and copyable in one go. */
@Composable
fun DebugScreen(nav: NavHostController) {
    val context = LocalContext.current
    val crashFile = File(context.filesDir, BrushCompanionApp.CRASH_FILE)
    val crashText = if (crashFile.exists()) crashFile.readText() else null

    SubScreen(
        title = stringResource(R.string.debug_title),
        nav = nav,
        actions = {
            IconButton(onClick = {
                val report = buildDebugReport(crashText, BleLog.entries.value)
                copyToClipboard(context, report)
                Toast.makeText(context, R.string.debug_copied, Toast.LENGTH_SHORT).show()
            }) {
                Icon(
                    painterResource(R.drawable.ic_copy),
                    contentDescription = stringResource(R.string.debug_copy),
                    modifier = Modifier.size(20.dp),
                )
            }
        },
    ) {
        SelectionContainer {
            RawLogCard()
        }
        if (crashText != null) {
            Text(
                stringResource(R.string.debug_last_crash),
                style = MaterialTheme.typography.titleSmall,
            )
            // Shown shortened to keep the page fast; the copy button takes the whole file.
            SelectionContainer {
                Text(
                    crashText.take(DISPLAY_CRASH_CHARS),
                    fontFamily = FontFamily.Monospace,
                    fontSize = 10.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        } else {
            Text(
                stringResource(R.string.debug_no_crash),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

private const val DISPLAY_CRASH_CHARS = 4000

private fun copyToClipboard(context: Context, text: String) {
    val clipboard = context.getSystemService(ClipboardManager::class.java) ?: return
    clipboard.setPrimaryClip(ClipData.newPlainText(context.getString(R.string.debug_title), text))
}
