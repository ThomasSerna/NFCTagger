package com.app.nfctagger.presentation

import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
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
        NfcSessionStatus(NfcSessionState.INACTIVE)
    )
    private var isSharing by mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)

        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)

        sessionController = NfcSessionController(this)
        linkStore = SelectedNfcLinkStore(this)

        setContent {
            NfcTaggerApp(
                sessionStatus = sessionStatus,
                isSharing = isSharing,
                onSelectLink = ::selectLink
            )
        }
    }

    override fun onResume() {
        super.onResume()

        sessionStatus = NfcSessionStatus(NfcSessionState.INACTIVE)
        isSharing = false
    }

    override fun onPause() {
        sessionController.deactivate()
        isSharing = false
        sessionStatus = NfcSessionStatus(NfcSessionState.INACTIVE)
        super.onPause()
    }

    private fun selectLink(link: NfcLink) {
        linkStore.select(link)

        sessionStatus = sessionController.activate()
        isSharing = sessionStatus.state == NfcSessionState.ACTIVE
    }
}

@Composable
private fun NfcTaggerApp(
    sessionStatus: NfcSessionStatus,
    isSharing: Boolean,
    onSelectLink: (NfcLink) -> Unit
) {
    NfcTaggerTheme {
        if (isSharing) {
            SharingBlackScreen()
            return@NfcTaggerTheme
        }

        val title = when (sessionStatus.state) {
            NfcSessionState.INACTIVE -> stringResource(R.string.status_waiting)
            NfcSessionState.ACTIVE -> stringResource(R.string.status_ready)
            NfcSessionState.NFC_DISABLED -> stringResource(R.string.status_nfc_disabled)
            NfcSessionState.NFC_UNAVAILABLE -> stringResource(R.string.status_nfc_unavailable)
            NfcSessionState.ACTIVATION_FAILED ->
                stringResource(R.string.status_activation_failed)
        }

        val instructions = when (sessionStatus.state) {
            NfcSessionState.INACTIVE -> stringResource(R.string.instructions_waiting)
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
                .verticalScroll(rememberScrollState())
                .padding(start = 26.dp, top = 34.dp, end = 26.dp, bottom = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Top
        ) {
            Text(
                text = title,
                color = when (sessionStatus.state) {
                    NfcSessionState.INACTIVE,
                    NfcSessionState.ACTIVE -> MaterialTheme.colorScheme.primary

                    NfcSessionState.NFC_DISABLED,
                    NfcSessionState.NFC_UNAVAILABLE,
                    NfcSessionState.ACTIVATION_FAILED -> MaterialTheme.colorScheme.error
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

            NfcLinkCatalog.options.forEachIndexed { index, link ->
                if (index > 0) {
                    Spacer(modifier = Modifier.height(10.dp))
                }

                Button(
                    onClick = { onSelectLink(link) },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = link.name,
                        textAlign = TextAlign.Center
                    )
                }
            }
        }
    }
}

@Composable
private fun SharingBlackScreen() {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
    )
}
