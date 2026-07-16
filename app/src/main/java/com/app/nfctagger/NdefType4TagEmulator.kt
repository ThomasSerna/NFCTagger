package com.app.nfctagger

/**
 * Implementa la parte ISO-DEP/NDEF de una etiqueta NFC Forum Type 4 de solo lectura.
 *
 * La clase no depende de Android para que la secuencia APDU pueda probarse con tests JVM.
 */
internal class NdefType4TagEmulator(
    ndefMessage: ByteArray
) {
    private enum class SelectedFile {
        NONE,
        CAPABILITY_CONTAINER,
        NDEF
    }

    private var ndefApplicationSelected = false
    private var selectedFile = SelectedFile.NONE

    private val ndefFile: ByteArray

    init {
        require(ndefMessage.size <= MAX_NDEF_FILE_SIZE - NLEN_SIZE) {
            "El mensaje NDEF supera el tamaño máximo de la etiqueta"
        }

        ndefFile = byteArrayOf(
            ((ndefMessage.size shr 8) and 0xFF).toByte(),
            (ndefMessage.size and 0xFF).toByte()
        ) + ndefMessage
    }

    fun process(commandApdu: ByteArray): ByteArray {
        if (commandApdu.size < APDU_HEADER_SIZE) {
            return STATUS_WRONG_LENGTH
        }

        if (commandApdu.unsigned(CLA_OFFSET) != ISO_CLA) {
            return STATUS_CLASS_NOT_SUPPORTED
        }

        return when (commandApdu.unsigned(INS_OFFSET)) {
            SELECT_INS -> select(commandApdu)
            READ_BINARY_INS -> readBinary(commandApdu)
            else -> STATUS_INSTRUCTION_NOT_SUPPORTED
        }
    }

    fun reset() {
        ndefApplicationSelected = false
        selectedFile = SelectedFile.NONE
    }

    private fun select(apdu: ByteArray): ByteArray {
        if (apdu.size < SHORT_APDU_WITH_LENGTH_SIZE) {
            return STATUS_WRONG_LENGTH
        }

        return when (apdu.unsigned(P1_OFFSET)) {
            SELECT_BY_NAME -> selectNdefApplication(apdu)
            SELECT_BY_FILE_ID -> selectFile(apdu)
            else -> STATUS_WRONG_PARAMETERS_P1_P2
        }
    }

    private fun selectNdefApplication(apdu: ByteArray): ByteArray {
        val dataLength = apdu.unsigned(LC_OR_LE_OFFSET)

        if (!apdu.hasShortCommandDataLength(dataLength)) {
            return STATUS_WRONG_LENGTH
        }

        if (apdu.unsigned(P2_OFFSET) != FIRST_OR_ONLY_OCCURRENCE ||
            dataLength != NDEF_APPLICATION_AID.size
        ) {
            return STATUS_WRONG_PARAMETERS_P1_P2
        }

        val receivedAid = apdu.copyOfRange(
            COMMAND_DATA_OFFSET,
            COMMAND_DATA_OFFSET + dataLength
        )

        if (!receivedAid.contentEquals(NDEF_APPLICATION_AID)) {
            return STATUS_FILE_OR_APPLICATION_NOT_FOUND
        }

        ndefApplicationSelected = true
        selectedFile = SelectedFile.NONE
        return STATUS_OK
    }

    private fun selectFile(apdu: ByteArray): ByteArray {
        if (!ndefApplicationSelected) {
            return STATUS_COMMAND_NOT_ALLOWED
        }

        val dataLength = apdu.unsigned(LC_OR_LE_OFFSET)

        if (!apdu.hasShortCommandDataLength(dataLength)) {
            return STATUS_WRONG_LENGTH
        }

        if (apdu.unsigned(P2_OFFSET) != NO_RESPONSE_DATA ||
            dataLength != FILE_ID_SIZE
        ) {
            return STATUS_WRONG_PARAMETERS_P1_P2
        }

        val fileId = apdu.copyOfRange(
            COMMAND_DATA_OFFSET,
            COMMAND_DATA_OFFSET + FILE_ID_SIZE
        )

        selectedFile = when {
            fileId.contentEquals(CAPABILITY_CONTAINER_FILE_ID) ->
                SelectedFile.CAPABILITY_CONTAINER

            fileId.contentEquals(NDEF_FILE_ID) ->
                SelectedFile.NDEF

            else -> return STATUS_FILE_OR_APPLICATION_NOT_FOUND
        }

        return STATUS_OK
    }

    private fun readBinary(apdu: ByteArray): ByteArray {
        if (apdu.size != SHORT_READ_BINARY_SIZE) {
            return STATUS_WRONG_LENGTH
        }

        if (!ndefApplicationSelected || selectedFile == SelectedFile.NONE) {
            return STATUS_COMMAND_NOT_ALLOWED
        }

        val sourceFile = when (selectedFile) {
            SelectedFile.CAPABILITY_CONTAINER -> CAPABILITY_CONTAINER_FILE
            SelectedFile.NDEF -> ndefFile
            SelectedFile.NONE -> return STATUS_COMMAND_NOT_ALLOWED
        }

        val offset = (apdu.unsigned(P1_OFFSET) shl 8) or apdu.unsigned(P2_OFFSET)
        val requestedLength = apdu.unsigned(LC_OR_LE_OFFSET).let { le ->
            if (le == 0) MAX_SHORT_RESPONSE_SIZE else le
        }

        if (offset > sourceFile.size) {
            return STATUS_OFFSET_OUTSIDE_FILE
        }

        val responseLength = minOf(
            requestedLength,
            sourceFile.size - offset
        )

        return sourceFile.copyOfRange(
            offset,
            offset + responseLength
        ) + STATUS_OK
    }

    private fun ByteArray.hasShortCommandDataLength(dataLength: Int): Boolean {
        val sizeWithoutLe = COMMAND_DATA_OFFSET + dataLength
        return size == sizeWithoutLe || size == sizeWithoutLe + OPTIONAL_LE_SIZE
    }

    private fun ByteArray.unsigned(index: Int): Int {
        return this[index].toInt() and 0xFF
    }

    companion object {
        private const val ISO_CLA = 0x00
        private const val SELECT_INS = 0xA4
        private const val READ_BINARY_INS = 0xB0

        private const val SELECT_BY_NAME = 0x04
        private const val SELECT_BY_FILE_ID = 0x00
        private const val FIRST_OR_ONLY_OCCURRENCE = 0x00
        private const val NO_RESPONSE_DATA = 0x0C

        private const val CLA_OFFSET = 0
        private const val INS_OFFSET = 1
        private const val P1_OFFSET = 2
        private const val P2_OFFSET = 3
        private const val LC_OR_LE_OFFSET = 4
        private const val COMMAND_DATA_OFFSET = 5

        private const val APDU_HEADER_SIZE = 4
        private const val SHORT_APDU_WITH_LENGTH_SIZE = 5
        private const val SHORT_READ_BINARY_SIZE = 5
        private const val OPTIONAL_LE_SIZE = 1
        private const val FILE_ID_SIZE = 2
        private const val NLEN_SIZE = 2
        private const val MAX_SHORT_RESPONSE_SIZE = 256
        private const val MAX_NDEF_FILE_SIZE = 1024

        private val NDEF_APPLICATION_AID = byteArrayOf(
            0xD2.toByte(),
            0x76,
            0x00,
            0x00,
            0x85.toByte(),
            0x01,
            0x01
        )

        private val CAPABILITY_CONTAINER_FILE_ID = byteArrayOf(
            0xE1.toByte(),
            0x03
        )

        private val NDEF_FILE_ID = byteArrayOf(
            0xE1.toByte(),
            0x04
        )

        /**
         * Capability Container v2.0:
         * - MLe/MLc de 255 bytes.
         * - Archivo NDEF E104 de 1024 bytes.
         * - Lectura libre y escritura deshabilitada.
         */
        private val CAPABILITY_CONTAINER_FILE = byteArrayOf(
            0x00, 0x0F,
            0x20,
            0x00, 0xFF.toByte(),
            0x00, 0xFF.toByte(),
            0x04, 0x06,
            0xE1.toByte(), 0x04,
            0x04, 0x00,
            0x00,
            0xFF.toByte()
        )

        private val STATUS_OK = byteArrayOf(0x90.toByte(), 0x00)
        private val STATUS_WRONG_LENGTH = byteArrayOf(0x67, 0x00)
        private val STATUS_COMMAND_NOT_ALLOWED = byteArrayOf(0x69, 0x86.toByte())
        private val STATUS_FILE_OR_APPLICATION_NOT_FOUND = byteArrayOf(0x6A, 0x82.toByte())
        private val STATUS_WRONG_PARAMETERS_P1_P2 = byteArrayOf(0x6A, 0x86.toByte())
        private val STATUS_OFFSET_OUTSIDE_FILE = byteArrayOf(0x6B, 0x00)
        private val STATUS_INSTRUCTION_NOT_SUPPORTED = byteArrayOf(0x6D, 0x00)
        private val STATUS_CLASS_NOT_SUPPORTED = byteArrayOf(0x6E, 0x00)
    }
}
