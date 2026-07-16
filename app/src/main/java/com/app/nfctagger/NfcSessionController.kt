package com.app.nfctagger

import android.app.Activity
import android.content.ComponentName
import android.nfc.NfcAdapter
import android.nfc.cardemulation.CardEmulation
import android.util.Log

enum class NfcSessionState {
    INACTIVE,
    ACTIVE,
    NFC_DISABLED,
    NFC_UNAVAILABLE,
    ACTIVATION_FAILED
}

data class NfcSessionStatus(
    val state: NfcSessionState,
    val preferredService: Boolean = false
)

/**
 * Registers the NDEF AID and prioritizes NFC Tagger only while the Activity is
 * in the foreground. It restores an inactive proprietary AID when leaving.
 */
class NfcSessionController(
    private val activity: Activity
) {
    private val serviceComponent = ComponentName(
        activity,
        NdefTagService::class.java
    )

    private var cardEmulation: CardEmulation? = null
    private var preferredServiceEnabled = false

    fun activate(): NfcSessionStatus {
        val adapter = NfcAdapter.getDefaultAdapter(activity)
            ?: return NfcSessionStatus(NfcSessionState.NFC_UNAVAILABLE)

        if (!adapter.isEnabled) {
            return NfcSessionStatus(NfcSessionState.NFC_DISABLED)
        }

        val manager = runCatching {
            CardEmulation.getInstance(adapter)
        }.onFailure { error ->
            Log.w(TAG, "The card emulation API is unavailable", error)
        }.getOrNull()
            ?: return NfcSessionStatus(NfcSessionState.NFC_UNAVAILABLE)

        cardEmulation = manager

        val aidRegistered = runCatching {
            manager.registerAidsForService(
                serviceComponent,
                CardEmulation.CATEGORY_OTHER,
                listOf(NDEF_APPLICATION_AID)
            )
        }.onFailure { error ->
            Log.w(TAG, "Could not register the NDEF AID", error)
        }.getOrDefault(false)

        if (!aidRegistered) {
            return NfcSessionStatus(NfcSessionState.ACTIVATION_FAILED)
        }

        preferredServiceEnabled = runCatching {
            manager.setPreferredService(activity, serviceComponent)
        }.onFailure { error ->
            Log.w(TAG, "Could not prioritize the HCE service", error)
        }.getOrDefault(false)

        if (!preferredServiceEnabled) {
            registerInactiveAid(manager)
            return NfcSessionStatus(NfcSessionState.ACTIVATION_FAILED)
        }

        return NfcSessionStatus(
            state = NfcSessionState.ACTIVE,
            preferredService = true
        )
    }

    fun deactivate() {
        val manager = cardEmulation ?: return

        if (preferredServiceEnabled) {
            runCatching {
                manager.unsetPreferredService(activity)
            }.onFailure { error ->
                Log.w(TAG, "Could not remove HCE service priority", error)
            }
        }

        registerInactiveAid(manager)
        preferredServiceEnabled = false
        cardEmulation = null
    }

    private fun registerInactiveAid(manager: CardEmulation) {
        runCatching {
            manager.registerAidsForService(
                serviceComponent,
                CardEmulation.CATEGORY_OTHER,
                listOf(INACTIVE_APPLICATION_AID)
            )
        }.onFailure { error ->
            Log.w(TAG, "Could not deactivate the NDEF AID", error)
        }
    }

    companion object {
        private const val TAG = "NfcSessionController"

        const val NDEF_APPLICATION_AID = "D2760000850101"

        /**
         * Proprietary AID that normal NDEF readers will not select.
         */
        const val INACTIVE_APPLICATION_AID = "F04E464354414747"
    }
}
