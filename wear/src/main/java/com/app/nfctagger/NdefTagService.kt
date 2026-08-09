package com.app.nfctagger

import android.nfc.cardemulation.HostApduService
import android.os.Bundle
import android.util.Log
import com.app.nfctagger.shared.NfcContent
import com.app.nfctagger.shared.NfcNdefEncoder
import com.app.nfctagger.shared.NdefType4TagEmulator

internal data class EmulatedContentKey(
    val revision: Long,
    val content: NfcContent
)

/**
 * HCE service that presents a URL as a read-only NFC Forum Type 4 tag.
 */
class NdefTagService : HostApduService() {
    private var emulator: NdefType4TagEmulator? = null
    private lateinit var catalogStore: WearCatalogStore
    private var emulatedKey: EmulatedContentKey? = null

    override fun onCreate() {
        super.onCreate()

        catalogStore = WearCatalogStore(this)
        refreshEmulatedContent()
    }

    override fun processCommandApdu(
        commandApdu: ByteArray,
        extras: Bundle?
    ): ByteArray {
        refreshEmulatedContent()

        Log.d(TAG, "C-APDU: ${commandApdu.toHexString()}")

        val response = emulator?.process(commandApdu) ?: STATUS_NOT_FOUND

        Log.d(TAG, "R-APDU: ${response.toHexString()}")
        return response
    }

    override fun onDeactivated(reason: Int) {
        emulator?.reset()
        Log.i(TAG, "NFC communication ended. reason=$reason")
    }

    private fun refreshEmulatedContent() {
        val catalog = catalogStore.getCatalog()
        val selectedContent = catalogStore.getSelected()
        val key = selectedContent?.let {
            EmulatedContentKey(catalog.revision, it)
        }

        if (emulatedKey == key) {
            return
        }

        emulator = selectedContent?.let { content ->
            runCatching {
                val messageBytes = NfcNdefEncoder.encode(content)
                NdefType4TagEmulator(messageBytes).also {
                    Log.i(TAG, "Updated emulated NFC content (${messageBytes.size} bytes)")
                }
            }.onFailure { error ->
                Log.w(TAG, "Could not encode selected NFC content", error)
            }.getOrNull()
        }
        emulatedKey = key
    }

    private fun ByteArray.toHexString(): String {
        return joinToString(separator = " ") {
            "%02X".format(it.toInt() and 0xFF)
        }
    }

    companion object {
        private const val TAG = "NdefTagService"
        private val STATUS_NOT_FOUND = byteArrayOf(0x6A, 0x82.toByte())
    }

}
