package com.app.nfctagger.shared

import android.nfc.NdefMessage
import android.nfc.NdefRecord

object NfcNdefEncoder {
    fun encode(content: NfcContent): ByteArray {
        NfcCatalogValidator.validate(content)

        val record = when (content.type) {
            NfcContentType.URI -> NdefRecord.createUri(content.value)
            NfcContentType.TEXT -> NdefRecord.createTextRecord("en", content.value)
        }

        return NdefMessage(arrayOf(record)).toByteArray().also { bytes ->
            require(bytes.size <= NfcCatalogContract.MAX_NDEF_MESSAGE_BYTES) {
                "The NDEF message exceeds the maximum tag size"
            }
        }
    }
}
