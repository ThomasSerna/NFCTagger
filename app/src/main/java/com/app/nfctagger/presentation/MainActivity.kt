package com.app.nfctagger.presentation

import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.wear.compose.material3.Button
import androidx.wear.compose.material3.MaterialTheme
import androidx.wear.compose.material3.Text
import com.app.nfctagger.NfcLink
import com.app.nfctagger.NfcLinkCatalog
import com.app.nfctagger.NfcSessionController
import com.app.nfctagger.NfcSessionState
import com.app.nfctagger.NfcSessionStatus
import com.app.nfctagger.R
import com.app.nfctagger.SelectedNfcLinkStore
import com.app.nfctagger.presentation.theme.NfcTaggerTheme

class MainActivity : ComponentActivity() {
    private lateinit var sessionController: NfcSessionController
    private lateinit var linkStore: SelectedNfcLinkStore

    private var sessionStatus by mutableStateOf(
        NfcSessionStatus(NfcSessionState.NFC_UNAVAILABLE)
    )
    private var selectedLink by mutableStateOf(NfcLinkCatalog.default)

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)

        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)

        sessionController = NfcSessionController(this)
        linkStore = SelectedNfcLinkStore(this)
        selectedLink = linkStore.getSelected()

        setContent {
            NfcTaggerApp(
                sessionStatus = sessionStatus,
                selectedLink = selectedLink,
                onSelectLink = ::selectLink
            )
        }
    }

    override fun onResume() {
        super.onResume()

        selectedLink = linkStore.getSelected()
        sessionStatus = sessionController.activate()
    }

    override fun onPause() {
        sessionController.deactivate()
        super.onPause()
    }

    private fun selectLink(link: NfcLink) {
        linkStore.select(link)
        selectedLink = link
    }
}

@Composable
private fun NfcTaggerApp(
    sessionStatus: NfcSessionStatus,
    selectedLink: NfcLink,
    onSelectLink: (NfcLink) -> Unit
) {
    NfcTaggerTheme {
        val title = when (sessionStatus.state) {
            NfcSessionState.ACTIVE -> stringResource(R.string.status_ready)
            NfcSessionState.NFC_DISABLED -> stringResource(R.string.status_nfc_disabled)
            NfcSessionState.NFC_UNAVAILABLE -> stringResource(R.string.status_nfc_unavailable)
            NfcSessionState.ACTIVATION_FAILED ->
                stringResource(R.string.status_activation_failed)
        }

        val instructions = when (sessionStatus.state) {
            NfcSessionState.ACTIVE -> stringResource(R.string.instructions_ready)
            NfcSessionState.NFC_DISABLED ->
                stringResource(R.string.instructions_nfc_disabled)

            NfcSessionState.NFC_UNAVAILABLE ->
                stringResource(R.string.instructions_nfc_unavailable)

            NfcSessionState.ACTIVATION_FAILED ->
                stringResource(R.string.instructions_activation_failed)
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 22.dp, vertical = 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Text(
                text = title,
                color = if (sessionStatus.state == NfcSessionState.ACTIVE) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.error
                },
                style = MaterialTheme.typography.titleSmall,
                textAlign = TextAlign.Center
            )

            Text(
                text = instructions,
                modifier = Modifier.padding(top = 5.dp, bottom = 7.dp),
                style = MaterialTheme.typography.bodySmall,
                textAlign = TextAlign.Center
            )

            Text(
                text = stringResource(R.string.select_link),
                modifier = Modifier.padding(bottom = 4.dp),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.labelSmall,
                textAlign = TextAlign.Center
            )

            NfcLinkCatalog.options.forEach { link ->
                val buttonText = if (link.id == selectedLink.id) {
                    stringResource(R.string.selected_link_format, link.name)
                } else {
                    link.name
                }

                Button(
                    onClick = { onSelectLink(link) },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = buttonText,
                        textAlign = TextAlign.Center
                    )
                }
            }

            Text(
                text = selectedLink.url,
                modifier = Modifier.padding(top = 5.dp),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.labelSmall,
                textAlign = TextAlign.Center
            )
        }
    }
}
