package com.app.nfctagger.shared

import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.net.URI
import java.nio.charset.StandardCharsets

enum class NfcContentType(val wireValue: Int) {
    URI(1),
    TEXT(2);

    companion object {
        fun fromWireValue(value: Int): NfcContentType {
            return entries.firstOrNull { it.wireValue == value }
                ?: throw IllegalArgumentException("Unknown NFC content type: $value")
        }
    }
}

data class NfcContent(
    val id: String,
    val name: String,
    val type: NfcContentType,
    val value: String
) {
    fun normalized(): NfcContent {
        return copy(
            id = id.trim(),
            name = name.trim(),
            value = value.trim()
        )
    }
}

data class NfcCatalog(
    val schemaVersion: Int = CURRENT_SCHEMA_VERSION,
    val revision: Long = 0,
    val items: List<NfcContent> = emptyList()
) {
    companion object {
        const val CURRENT_SCHEMA_VERSION = 1

        fun empty(): NfcCatalog = NfcCatalog()
    }
}

object NfcCatalogContract {
    const val DATA_PATH = "/nfc/catalog"
    const val MAX_DATA_ITEM_BYTES = 100 * 1024
    const val MAX_NDEF_MESSAGE_BYTES = 1022
}

object NfcCatalogValidator {
    fun validate(catalog: NfcCatalog) {
        require(catalog.schemaVersion == NfcCatalog.CURRENT_SCHEMA_VERSION) {
            "Unsupported catalog schema: ${catalog.schemaVersion}"
        }
        require(catalog.revision >= 0) { "Catalog revision cannot be negative" }

        val ids = mutableSetOf<String>()
        catalog.items.forEach { item ->
            validate(item)
            require(ids.add(item.id)) { "NFC content IDs must be unique" }
        }
    }

    fun validate(content: NfcContent) {
        require(content.id.isNotBlank()) { "NFC content ID cannot be empty" }
        require(content.name.isNotBlank()) { "NFC content name cannot be empty" }
        require(content.value.isNotBlank()) { "NFC content value cannot be empty" }

        if (content.type == NfcContentType.URI) {
            val uri = runCatching { URI(content.value) }.getOrNull()
            require(uri?.isAbsolute == true && !uri.scheme.isNullOrBlank()) {
                "URI content must contain a valid scheme"
            }
        }
    }
}

object NfcCatalogEditor {
    fun add(catalog: NfcCatalog, content: NfcContent): NfcCatalog {
        val normalized = content.normalized()
        require(catalog.items.none { it.id == normalized.id }) {
            "An item with this ID already exists"
        }
        return catalog.next(catalog.items + normalized)
    }

    fun update(catalog: NfcCatalog, content: NfcContent): NfcCatalog {
        val normalized = content.normalized()
        val index = catalog.items.indexOfFirst { it.id == normalized.id }
        require(index >= 0) { "The item to update does not exist" }

        val updated = catalog.items.toMutableList().apply {
            this[index] = normalized
        }
        return catalog.next(updated)
    }

    fun delete(catalog: NfcCatalog, id: String): NfcCatalog {
        require(catalog.items.any { it.id == id }) { "The item to delete does not exist" }
        return catalog.next(catalog.items.filterNot { it.id == id })
    }

    fun move(catalog: NfcCatalog, fromIndex: Int, toIndex: Int): NfcCatalog {
        require(fromIndex in catalog.items.indices) { "Invalid source position" }
        require(toIndex in catalog.items.indices) { "Invalid destination position" }

        if (fromIndex == toIndex) {
            return catalog
        }

        val reordered = catalog.items.toMutableList()
        val item = reordered.removeAt(fromIndex)
        reordered.add(toIndex, item)
        return catalog.next(reordered)
    }

    private fun NfcCatalog.next(newItems: List<NfcContent>): NfcCatalog {
        val nextCatalog = copy(
            revision = Math.addExact(revision, 1),
            items = newItems
        )
        NfcCatalogValidator.validate(nextCatalog)
        NfcCatalogCodec.encode(nextCatalog)
        return nextCatalog
    }
}

object NfcCatalogCodec {
    private const val MAGIC = 0x4E464354 // NFCT
    private const val MAX_ITEM_COUNT = 10_000

    fun encode(catalog: NfcCatalog): ByteArray {
        NfcCatalogValidator.validate(catalog)

        val output = ByteArrayOutputStream()
        DataOutputStream(output).use { data ->
            data.writeInt(MAGIC)
            data.writeInt(catalog.schemaVersion)
            data.writeLong(catalog.revision)
            data.writeInt(catalog.items.size)
            catalog.items.forEach { item ->
                data.writeUtf8(item.id)
                data.writeUtf8(item.name)
                data.writeByte(item.type.wireValue)
                data.writeUtf8(item.value)
            }
        }

        return output.toByteArray().also { bytes ->
            require(bytes.size <= NfcCatalogContract.MAX_DATA_ITEM_BYTES) {
                "The catalog exceeds the Data Layer 100 KB limit"
            }
        }
    }

    fun decode(bytes: ByteArray): NfcCatalog {
        require(bytes.size <= NfcCatalogContract.MAX_DATA_ITEM_BYTES) {
            "The catalog exceeds the Data Layer 100 KB limit"
        }

        val input = DataInputStream(ByteArrayInputStream(bytes))
        require(input.readInt() == MAGIC) { "Invalid NFC catalog payload" }

        val schemaVersion = input.readInt()
        val revision = input.readLong()
        val count = input.readInt()
        require(count in 0..MAX_ITEM_COUNT) { "Invalid NFC catalog item count" }

        val items = buildList(count) {
            repeat(count) {
                add(
                    NfcContent(
                        id = input.readUtf8(),
                        name = input.readUtf8(),
                        type = NfcContentType.fromWireValue(input.readUnsignedByte()),
                        value = input.readUtf8()
                    )
                )
            }
        }
        require(input.available() == 0) { "Unexpected trailing catalog data" }

        return NfcCatalog(
            schemaVersion = schemaVersion,
            revision = revision,
            items = items
        ).also(NfcCatalogValidator::validate)
    }

    private fun DataOutputStream.writeUtf8(value: String) {
        val bytes = value.toByteArray(StandardCharsets.UTF_8)
        writeInt(bytes.size)
        write(bytes)
    }

    private fun DataInputStream.readUtf8(): String {
        val length = readInt()
        require(length >= 0 && length <= available()) { "Invalid catalog string length" }
        return String(ByteArray(length).also(::readFully), StandardCharsets.UTF_8)
    }
}
