package com.app.nfctagger

import android.app.Activity
import android.content.ComponentName
import android.nfc.NfcAdapter
import android.nfc.cardemulation.CardEmulation
import android.util.Log

enum class NfcSessionState {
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
 * Registra el AID NDEF y prioriza NFC Tagger únicamente mientras la Activity
 * está en primer plano. Al salir, restaura un AID propietario inactivo.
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
            Log.w(TAG, "La API de emulación de tarjeta no está disponible", error)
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
            Log.w(TAG, "No se pudo registrar el AID NDEF", error)
        }.getOrDefault(false)

        if (!aidRegistered) {
            return NfcSessionStatus(NfcSessionState.ACTIVATION_FAILED)
        }

        preferredServiceEnabled = runCatching {
            manager.setPreferredService(activity, serviceComponent)
        }.onFailure { error ->
            Log.w(TAG, "No se pudo priorizar el servicio HCE", error)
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
                Log.w(TAG, "No se pudo retirar la prioridad HCE", error)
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
            Log.w(TAG, "No se pudo desactivar el AID NDEF", error)
        }
    }

    companion object {
        private const val TAG = "NfcSessionController"

        const val NDEF_APPLICATION_AID = "D2760000850101"

        /**
         * AID propietario que ningún lector NDEF normal seleccionará.
         */
        const val INACTIVE_APPLICATION_AID = "F04E464354414747"
    }
}
