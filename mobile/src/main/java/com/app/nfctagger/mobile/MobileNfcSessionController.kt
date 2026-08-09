package com.app.nfctagger.mobile

import android.app.Activity
import android.content.ComponentName
import android.content.pm.PackageManager
import android.nfc.NfcManager
import android.nfc.cardemulation.CardEmulation
import android.util.Log
import com.app.nfctagger.shared.NfcContent
import com.app.nfctagger.shared.NfcNdefEncoder

internal enum class MobileNfcSessionState {
    INACTIVE,
    ACTIVE,
    NFC_DISABLED,
    NFC_UNAVAILABLE,
    ACTIVATION_FAILED
}

internal data class MobileNfcSessionStatus(
    val state: MobileNfcSessionState
)

/**
 * Activates NFC Tagger only while its Activity is in the foreground. Outside
 * that window, the service owns only a proprietary AID that NDEF readers do
 * not select.
 */
internal class MobileNfcSessionController(
    private val activity: Activity
) {
    private val serviceComponent = ComponentName(
        activity,
        MobileNdefTagService::class.java
    )

    private var cardEmulation: CardEmulation? = null
    private var preferredServiceEnabled = false

    fun activate(content: NfcContent): MobileNfcSessionStatus {
        deactivate()

        if (!activity.packageManager.hasSystemFeature(
                PackageManager.FEATURE_NFC_HOST_CARD_EMULATION
            )
        ) {
            return MobileNfcSessionStatus(MobileNfcSessionState.NFC_UNAVAILABLE)
        }

        val adapter = activity.getSystemService(NfcManager::class.java)?.defaultAdapter
            ?: return MobileNfcSessionStatus(MobileNfcSessionState.NFC_UNAVAILABLE)

        if (!adapter.isEnabled) {
            return MobileNfcSessionStatus(MobileNfcSessionState.NFC_DISABLED)
        }

        val messageBytes = runCatching {
            NfcNdefEncoder.encode(content).copyOf()
        }.onFailure { error ->
            Log.w(TAG, "Could not encode NFC content", error)
        }.getOrNull()
            ?: return MobileNfcSessionStatus(MobileNfcSessionState.ACTIVATION_FAILED)

        val manager = runCatching {
            CardEmulation.getInstance(adapter)
        }.onFailure { error ->
            Log.w(TAG, "The card emulation API is unavailable", error)
        }.getOrNull()
            ?: return MobileNfcSessionStatus(MobileNfcSessionState.NFC_UNAVAILABLE)

        cardEmulation = manager
        MobileNfcEmissionSession.publish(messageBytes)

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
            return activationFailed(manager)
        }

        preferredServiceEnabled = runCatching {
            manager.setPreferredService(activity, serviceComponent)
        }.onFailure { error ->
            Log.w(TAG, "Could not prioritize the HCE service", error)
        }.getOrDefault(false)

        if (!preferredServiceEnabled) {
            return activationFailed(manager)
        }

        return MobileNfcSessionStatus(MobileNfcSessionState.ACTIVE)
    }

    fun deactivate() {
        MobileNfcEmissionSession.clear()

        val manager = cardEmulation ?: findCardEmulation()
        if (manager != null) {
            if (preferredServiceEnabled) {
                runCatching {
                    manager.unsetPreferredService(activity)
                }.onFailure { error ->
                    Log.w(TAG, "Could not remove HCE service priority", error)
                }
            }
            registerInactiveAid(manager)
        }

        preferredServiceEnabled = false
        cardEmulation = null
    }

    private fun findCardEmulation(): CardEmulation? {
        if (!activity.packageManager.hasSystemFeature(
                PackageManager.FEATURE_NFC_HOST_CARD_EMULATION
            )
        ) {
            return null
        }

        val adapter = activity.getSystemService(NfcManager::class.java)?.defaultAdapter
            ?: return null
        return runCatching {
            CardEmulation.getInstance(adapter)
        }.onFailure { error ->
            Log.w(TAG, "Could not access card emulation while deactivating", error)
        }.getOrNull()
    }

    private fun activationFailed(manager: CardEmulation): MobileNfcSessionStatus {
        MobileNfcEmissionSession.clear()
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
        return MobileNfcSessionStatus(MobileNfcSessionState.ACTIVATION_FAILED)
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
        private const val TAG = "MobileNfcSession"

        const val NDEF_APPLICATION_AID = "D2760000850101"
        const val INACTIVE_APPLICATION_AID = "F04E464354414747"
    }
}
