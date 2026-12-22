package at.aktionen.app

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import at.aktionen.app.ui.AktionenAppUi
import at.aktionen.app.ui.theme.AktionenTheme

// AppCompatActivity (not ComponentActivity) so AppCompatDelegate's per-app
// language switch applies on Android < 13 too.
class MainActivity : AppCompatActivity() {
    /** List item to open, from a tapped notification. */
    private var openItemId by mutableStateOf<Long?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        // The header is red in both modes, so the status bar icons are always white.
        enableEdgeToEdge(statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT))
        super.onCreate(savedInstanceState)
        if (savedInstanceState == null) readItem(intent)
        setContent {
            AktionenTheme {
                AktionenAppUi(openItemId = openItemId, onOpenedItem = { openItemId = null })
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        readItem(intent)
    }

    private fun readItem(intent: Intent?) {
        val id = intent?.getLongExtra(EXTRA_ITEM_ID, -1L) ?: -1L
        if (id > 0) openItemId = id
        intent?.removeExtra(EXTRA_ITEM_ID)
    }

    companion object {
        const val EXTRA_ITEM_ID = "at.aktionen.app.ITEM_ID"
    }
}
