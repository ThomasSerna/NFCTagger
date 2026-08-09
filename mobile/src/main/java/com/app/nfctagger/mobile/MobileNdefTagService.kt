package com.app.nfctagger.mobile

import android.nfc.cardemulation.HostApduService
import android.os.Bundle
import android.util.Log

/**
 * Presents the process-local mobile selection as a read-only NFC Forum Type 4
 * tag. The standard NDEF AID is registered only by the foreground controller.
 */
class MobileNdefTagService : HostApduService() {
    private val commandProcessor = MobileNdefCommandProcessor()

    override fun processCommandApdu(
        commandApdu: ByteArray,
        extras: Bundle?
    ): ByteArray {
        return commandProcessor.process(commandApdu)
    }

    override fun onDeactivated(reason: Int) {
        commandProcessor.reset()
        Log.i(TAG, "NFC communication ended. reason=$reason")
    }

    companion object {
        private const val TAG = "MobileNdefTagService"
    }
}
