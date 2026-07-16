package com.app.nfctagger

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class NdefType4TagEmulatorTest {
    private val ndefMessage = byteArrayOf(
        0xD1.toByte(),
        0x01,
        0x04,
        0x55,
        0x04,
        0x74,
        0x65,
        0x73
    )

    @Test
    fun completeReadSequenceReturnsCapabilityContainerAndNdefMessage() {
        val emulator = NdefType4TagEmulator(ndefMessage)

        assertArrayEquals(STATUS_OK, emulator.process(SELECT_NDEF_APPLICATION))
        assertArrayEquals(STATUS_OK, emulator.process(SELECT_CAPABILITY_CONTAINER))

        val capabilityContainer = emulator.process(
            byteArrayOf(0x00, 0xB0.toByte(), 0x00, 0x00, 0x0F)
        )

        assertArrayEquals(
            byteArrayOf(
                0x00, 0x0F,
                0x20,
                0x00, 0xFF.toByte(),
                0x00, 0xFF.toByte(),
                0x04, 0x06,
                0xE1.toByte(), 0x04,
                0x04, 0x00,
                0x00,
                0xFF.toByte(),
                0x90.toByte(), 0x00
            ),
            capabilityContainer
        )

        assertArrayEquals(STATUS_OK, emulator.process(SELECT_NDEF_FILE))

        val nlen = emulator.process(
            byteArrayOf(0x00, 0xB0.toByte(), 0x00, 0x00, 0x02)
        )
        assertArrayEquals(
            byteArrayOf(0x00, ndefMessage.size.toByte(), 0x90.toByte(), 0x00),
            nlen
        )

        val payload = emulator.process(
            byteArrayOf(0x00, 0xB0.toByte(), 0x00, 0x02, ndefMessage.size.toByte())
        )
        assertArrayEquals(ndefMessage + STATUS_OK, payload)
    }

    @Test
    fun readWithoutSelectingApplicationAndFileIsRejected() {
        val emulator = NdefType4TagEmulator(ndefMessage)

        assertArrayEquals(
            byteArrayOf(0x69, 0x86.toByte()),
            emulator.process(byteArrayOf(0x00, 0xB0.toByte(), 0x00, 0x00, 0x02))
        )
    }

    @Test
    fun resetRequiresACompleteSelectionSequenceAgain() {
        val emulator = NdefType4TagEmulator(ndefMessage)

        emulator.process(SELECT_NDEF_APPLICATION)
        emulator.process(SELECT_NDEF_FILE)
        emulator.reset()

        assertArrayEquals(
            byteArrayOf(0x69, 0x86.toByte()),
            emulator.process(byteArrayOf(0x00, 0xB0.toByte(), 0x00, 0x00, 0x02))
        )
    }

    @Test
    fun malformedOrUnknownCommandsReturnIsoStatusWords() {
        val emulator = NdefType4TagEmulator(ndefMessage)

        assertArrayEquals(
            byteArrayOf(0x67, 0x00),
            emulator.process(byteArrayOf(0x00, 0xA4.toByte(), 0x04))
        )
        assertArrayEquals(
            byteArrayOf(0x6E, 0x00),
            emulator.process(byteArrayOf(0x80.toByte(), 0xA4.toByte(), 0x04, 0x00))
        )
        assertArrayEquals(
            byteArrayOf(0x6D, 0x00),
            emulator.process(byteArrayOf(0x00, 0xCA.toByte(), 0x00, 0x00))
        )
    }

    @Test
    fun linkCatalogIsReadyForAdditionalSelectableLinks() {
        assertEquals(
            NfcLinkCatalog.options.size,
            NfcLinkCatalog.options.map { it.id }.distinct().size
        )
        assertTrue(NfcLinkCatalog.options.all { it.url.startsWith("https://") })
        assertEquals("youtube", NfcLinkCatalog.default.id)
    }

    companion object {
        private val STATUS_OK = byteArrayOf(0x90.toByte(), 0x00)

        private val SELECT_NDEF_APPLICATION = byteArrayOf(
            0x00,
            0xA4.toByte(),
            0x04,
            0x00,
            0x07,
            0xD2.toByte(),
            0x76,
            0x00,
            0x00,
            0x85.toByte(),
            0x01,
            0x01
        )

        private val SELECT_CAPABILITY_CONTAINER = byteArrayOf(
            0x00,
            0xA4.toByte(),
            0x00,
            0x0C,
            0x02,
            0xE1.toByte(),
            0x03
        )

        private val SELECT_NDEF_FILE = byteArrayOf(
            0x00,
            0xA4.toByte(),
            0x00,
            0x0C,
            0x02,
            0xE1.toByte(),
            0x04
        )
    }
}
