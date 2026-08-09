package com.app.nfctagger.mobile

import com.app.nfctagger.shared.NdefType4TagEmulator
import java.util.concurrent.atomic.AtomicLong
import java.util.concurrent.atomic.AtomicReference

internal data class MobileNfcEmissionPayload(
    val version: Long,
    val ndefMessage: ByteArray
)

/**
 * Process-local NFC content. Nothing is persisted, so a stopped process cannot
 * continue exposing the last selected tag.
 */
internal object MobileNfcEmissionSession {
    private val nextVersion = AtomicLong(0)
    private val currentPayload = AtomicReference<MobileNfcEmissionPayload?>(null)

    fun publish(ndefMessage: ByteArray): MobileNfcEmissionPayload {
        val payload = MobileNfcEmissionPayload(
            version = nextVersion.incrementAndGet(),
            ndefMessage = ndefMessage.copyOf()
        )
        currentPayload.set(payload)
        return payload.copy(ndefMessage = payload.ndefMessage.copyOf())
    }

    fun current(): MobileNfcEmissionPayload? {
        val payload = currentPayload.get() ?: return null
        return payload.copy(ndefMessage = payload.ndefMessage.copyOf())
    }

    fun clear() {
        currentPayload.set(null)
    }
}

/**
 * Keeps Android service code thin while allowing the APDU/session boundary to
 * be covered by regular JVM tests.
 */
internal class MobileNdefCommandProcessor(
    private val payloadProvider: () -> MobileNfcEmissionPayload? =
        MobileNfcEmissionSession::current
) {
    private var loadedVersion: Long? = null
    private var emulator: NdefType4TagEmulator? = null

    fun process(commandApdu: ByteArray): ByteArray {
        refreshPayload()
        return emulator?.process(commandApdu) ?: STATUS_NOT_FOUND.copyOf()
    }

    fun reset() {
        emulator?.reset()
    }

    private fun refreshPayload() {
        val payload = payloadProvider()
        if (loadedVersion == payload?.version) {
            return
        }

        emulator = payload?.let { NdefType4TagEmulator(it.ndefMessage) }
        loadedVersion = payload?.version
    }

    companion object {
        private val STATUS_NOT_FOUND = byteArrayOf(0x6A, 0x82.toByte())
    }
}
