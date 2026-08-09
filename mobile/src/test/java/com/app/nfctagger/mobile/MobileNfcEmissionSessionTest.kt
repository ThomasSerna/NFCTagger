package com.app.nfctagger.mobile

import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MobileNfcEmissionSessionTest {
    @After
    fun clearSession() {
        MobileNfcEmissionSession.clear()
    }

    @Test
    fun publishedPayloadUsesDefensiveCopies() {
        val source = byteArrayOf(0x01, 0x02, 0x03)

        val published = MobileNfcEmissionSession.publish(source)
        source[0] = 0x7F
        published.ndefMessage[1] = 0x7F

        val firstRead = MobileNfcEmissionSession.current()!!
        assertArrayEquals(byteArrayOf(0x01, 0x02, 0x03), firstRead.ndefMessage)

        firstRead.ndefMessage[2] = 0x7F
        assertArrayEquals(
            byteArrayOf(0x01, 0x02, 0x03),
            MobileNfcEmissionSession.current()!!.ndefMessage
        )
    }

    @Test
    fun publishingAgainReplacesThePayloadAndVersion() {
        val first = MobileNfcEmissionSession.publish(byteArrayOf(0x01))
        val second = MobileNfcEmissionSession.publish(byteArrayOf(0x02))

        assertTrue(second.version > first.version)
        assertArrayEquals(byteArrayOf(0x02), MobileNfcEmissionSession.current()!!.ndefMessage)
    }

    @Test
    fun clearingRemovesPayloadAndProcessorStopsRespondingAsNdefTag() {
        val processor = MobileNdefCommandProcessor()

        assertArrayEquals(STATUS_NOT_FOUND, processor.process(SELECT_NDEF_APPLICATION))

        MobileNfcEmissionSession.publish(NDEF_MESSAGE)
        assertArrayEquals(STATUS_OK, processor.process(SELECT_NDEF_APPLICATION))

        MobileNfcEmissionSession.clear()
        assertNull(MobileNfcEmissionSession.current())
        assertArrayEquals(STATUS_NOT_FOUND, processor.process(SELECT_NDEF_APPLICATION))
    }

    companion object {
        private val NDEF_MESSAGE = byteArrayOf(
            0xD1.toByte(),
            0x01,
            0x04,
            0x55,
            0x04,
            0x74,
            0x65,
            0x73
        )
        private val STATUS_OK = byteArrayOf(0x90.toByte(), 0x00)
        private val STATUS_NOT_FOUND = byteArrayOf(0x6A, 0x82.toByte())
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
    }
}
