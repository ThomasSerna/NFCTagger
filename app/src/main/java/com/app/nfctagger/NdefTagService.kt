package com.app.nfctagger

import android.nfc.NdefMessage
import android.nfc.NdefRecord
import android.nfc.cardemulation.HostApduService
import android.os.Bundle
import android.util.Log

/**
 * HCE service that presents a URL as a read-only NFC Forum Type 4 tag.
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
        Log.i(TAG, "NFC communication ended. reason=$reason")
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
            "Emulated link: ${selectedLink.name}, URL=${selectedLink.url}, " +
                "size=${messageBytes.size} bytes"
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
