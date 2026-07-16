package com.app.nfctagger

import android.nfc.NdefMessage
import android.nfc.NdefRecord
import android.nfc.cardemulation.HostApduService
import android.os.Bundle
import android.util.Log

/**
 * Servicio HCE que presenta una URL como etiqueta NFC Forum Type 4 de solo lectura.
 */
class NdefTagService : HostApduService() {
    private lateinit var emulator: NdefType4TagEmulator
    private lateinit var linkStore: SelectedNfcLinkStore
    private var emulatedLinkId: String? = null

    override fun onCreate() {
        super.onCreate()

        linkStore = SelectedNfcLinkStore(this)
        refreshEmulatedLink()
    }

    override fun processCommandApdu(
        commandApdu: ByteArray,
        extras: Bundle?
    ): ByteArray {
        refreshEmulatedLink()

        Log.d(TAG, "C-APDU: ${commandApdu.toHexString()}")

        val response = emulator.process(commandApdu)

        Log.d(TAG, "R-APDU: ${response.toHexString()}")
        return response
    }

    override fun onDeactivated(reason: Int) {
        emulator.reset()
        Log.i(TAG, "Comunicación NFC finalizada. reason=$reason")
    }

    private fun refreshEmulatedLink() {
        val selectedLink = linkStore.getSelected()

        if (::emulator.isInitialized && emulatedLinkId == selectedLink.id) {
            return
        }

        val uriRecord = NdefRecord.createUri(selectedLink.url)
        val ndefMessage = NdefMessage(arrayOf(uriRecord))
        val messageBytes = ndefMessage.toByteArray()

        emulator = NdefType4TagEmulator(messageBytes)
        emulatedLinkId = selectedLink.id

        Log.i(
            TAG,
            "Enlace emulado: ${selectedLink.name}, URL=${selectedLink.url}, " +
                "tamaño=${messageBytes.size} bytes"
        )
    }

    private fun ByteArray.toHexString(): String {
        return joinToString(separator = " ") {
            "%02X".format(it.toInt() and 0xFF)
        }
    }

    companion object {
        private const val TAG = "NdefTagService"
    }
}
