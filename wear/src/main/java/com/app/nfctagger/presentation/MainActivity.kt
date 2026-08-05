package com.app.nfctagger.presentation

import android.content.SharedPreferences
import android.os.Bundle
import android.util.Log
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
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
import com.app.nfctagger.CatalogDataLayer
import com.app.nfctagger.NfcSessionController
import com.app.nfctagger.NfcSessionState
import com.app.nfctagger.NfcSessionStatus
import com.app.nfctagger.R
import com.app.nfctagger.WearCatalogStore
import com.app.nfctagger.presentation.theme.NfcTaggerTheme
import com.app.nfctagger.shared.NfcCatalog
import com.app.nfctagger.shared.NfcContent
import com.app.nfctagger.shared.NfcContentType

class MainActivity : ComponentActivity() {
    private lateinit var sessionController: NfcSessionController
    private lateinit var catalogStore: WearCatalogStore
    private var catalogListener: SharedPreferences.OnSharedPreferenceChangeListener? = null

    private var catalog by mutableStateOf(NfcCatalog.empty())
    private var sessionStatus by mutableStateOf(
        NfcSessionStatus(NfcSessionState.INACTIVE)
    )
    private var isSharing by mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)

        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        sessionController = NfcSessionController(this)
        catalogStore = WearCatalogStore(this)
        catalog = catalogStore.getCatalog()

        setContent {
            NfcTaggerApp(
                catalog = catalog,
                sessionStatus = sessionStatus,
                isSharing = isSharing,
                onSelectContent = ::selectContent
            )
        }
    }

    override fun onStart() {
        super.onStart()
        catalogListener = catalogStore.registerCatalogListener(::onCatalogChanged)
        CatalogDataLayer.refresh(this) { result ->
            result.onFailure { error ->
                Log.w(TAG, "Could not refresh catalog from Data Layer", error)
            }
            runOnUiThread {
                catalog = catalogStore.getCatalog()
            }
        }
    }

    override fun onResume() {
        super.onResume()
        catalog = catalogStore.getCatalog()
        sessionStatus = NfcSessionStatus(NfcSessionState.INACTIVE)
        isSharing = false
    }

    override fun onPause() {
        sessionController.deactivate()
        isSharing = false
        sessionStatus = NfcSessionStatus(NfcSessionState.INACTIVE)
        super.onPause()
    }

    override fun onStop() {
        catalogListener?.let(catalogStore::unregisterCatalogListener)
        catalogListener = null
        super.onStop()
    }

    private fun onCatalogChanged(updatedCatalog: NfcCatalog) {
        runOnUiThread {
            catalog = updatedCatalog
            if (isSharing && catalogStore.getSelected() == null) {
                sessionController.deactivate()
                isSharing = false
                sessionStatus = NfcSessionStatus(NfcSessionState.INACTIVE)
            }
        }
    }

    private fun selectContent(content: NfcContent) {
        catalogStore.select(content)
        sessionStatus = sessionController.activate()
        isSharing = sessionStatus.state == NfcSessionState.ACTIVE
    }

    companion object {
        private const val TAG = "WearMainActivity"
    }
}

@Composable
private fun NfcTaggerApp(
    catalog: NfcCatalog,
    sessionStatus: NfcSessionStatus,
    isSharing: Boolean,
    onSelectContent: (NfcContent) -> Unit
) {
    NfcTaggerTheme {
        if (isSharing) {
            SharingBlackScreen()
            return@NfcTaggerTheme
        }

        val title = when (sessionStatus.state) {
            NfcSessionState.INACTIVE -> if (catalog.items.isEmpty()) {
                stringResource(R.string.status_empty)
            } else {
                stringResource(R.string.status_waiting)
            }
            NfcSessionState.ACTIVE -> stringResource(R.string.status_ready)
            NfcSessionState.NFC_DISABLED -> stringResource(R.string.status_nfc_disabled)
            NfcSessionState.NFC_UNAVAILABLE -> stringResource(R.string.status_nfc_unavailable)
            NfcSessionState.ACTIVATION_FAILED ->
                stringResource(R.string.status_activation_failed)
        }

        val instructions = when {
            catalog.items.isEmpty() -> stringResource(R.string.instructions_empty)
            sessionStatus.state == NfcSessionState.INACTIVE ->
                stringResource(R.string.instructions_waiting)
            sessionStatus.state == NfcSessionState.ACTIVE ->
                stringResource(R.string.instructions_ready)
            sessionStatus.state == NfcSessionState.NFC_DISABLED ->
                stringResource(R.string.instructions_nfc_disabled)
            sessionStatus.state == NfcSessionState.NFC_UNAVAILABLE ->
                stringResource(R.string.instructions_nfc_unavailable)
            else -> stringResource(R.string.instructions_activation_failed)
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
                    else -> MaterialTheme.colorScheme.error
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

            if (catalog.items.isNotEmpty()) {
                Text(
                    text = stringResource(R.string.select_content),
                    modifier = Modifier.padding(bottom = 4.dp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.labelSmall,
                    textAlign = TextAlign.Center
                )
            }

            catalog.items.forEachIndexed { index, content ->
                if (index > 0) {
                    Spacer(modifier = Modifier.height(10.dp))
                }
                Button(
                    onClick = { onSelectContent(content) },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(text = content.name, textAlign = TextAlign.Center)
                        Text(
                            text = if (content.type == NfcContentType.URI) {
                                stringResource(R.string.type_link)
                            } else {
                                stringResource(R.string.type_text)
                            },
                            style = MaterialTheme.typography.labelSmall
                        )
                    }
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
