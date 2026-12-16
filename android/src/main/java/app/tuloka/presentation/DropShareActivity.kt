package app.tuloka.presentation

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.content.IntentCompat
import androidx.lifecycle.lifecycleScope
import app.tuloka.R
import app.tuloka.domain.repository.DropRepository
import kotlinx.coroutines.launch
import org.koin.android.ext.android.inject

/**
 * Share-sheet target that quietly drops shared files or text into Tuloka Drop and closes, so
 * sending something from any app is two taps.
 */
class DropShareActivity : ComponentActivity() {

    private val dropRepository: DropRepository by inject()

    private var handling = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { DropShareProgress() }
        handle(intent)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handle(intent)
    }

    private fun handle(intent: Intent?) {
        if (handling) return
        handling = true
        val uris = sharedUris(intent).map(Uri::toString)
        val text = intent?.takeIf { it.action == Intent.ACTION_SEND }
            ?.getStringExtra(Intent.EXTRA_TEXT)
        lifecycleScope.launch {
            val sent = runCatching {
                when {
                    uris.isNotEmpty() -> dropRepository.send(uris).total > 0
                    !text.isNullOrBlank() -> dropRepository.sendText(text).isSuccess
                    else -> false
                }
            }.getOrDefault(false)
            Toast.makeText(
                this@DropShareActivity,
                if (sent) R.string.drop_share_done else R.string.drop_share_failed,
                Toast.LENGTH_SHORT
            ).show()
            finish()
        }
    }

    private fun sharedUris(intent: Intent?): List<Uri> {
        val direct = when (intent?.action) {
            Intent.ACTION_SEND -> listOfNotNull(
                IntentCompat.getParcelableExtra(intent, Intent.EXTRA_STREAM, Uri::class.java)
            )

            Intent.ACTION_SEND_MULTIPLE -> IntentCompat.getParcelableArrayListExtra(
                intent,
                Intent.EXTRA_STREAM,
                Uri::class.java
            ).orEmpty()

            else -> emptyList()
        }
        if (direct.isNotEmpty()) return direct
        // Plenty of file managers attach the share to the clip data only.
        val clip = intent?.clipData ?: return emptyList()
        return (0 until clip.itemCount).mapNotNull { clip.getItemAt(it).uri }
    }
}

@Composable
private fun DropShareProgress() {
    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            tonalElevation = 3.dp
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.dp)
                Text(
                    text = stringResource(R.string.drop_share_progress),
                    style = MaterialTheme.typography.bodyMedium
                )
            }
        }
    }
}
