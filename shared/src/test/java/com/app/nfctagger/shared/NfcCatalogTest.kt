package com.app.nfctagger.shared

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class NfcCatalogTest {
    @Test
    fun codecRoundTripPreservesCatalogAndOrder() {
        val catalog = NfcCatalog(
            revision = 7,
            items = listOf(
                content("first", NfcContentType.URI, "https://example.com"),
                content("second", NfcContentType.TEXT, "Test text")
            )
        )

        assertEquals(catalog, NfcCatalogCodec.decode(NfcCatalogCodec.encode(catalog)))
    }

    @Test
    fun emptyCatalogRoundTrips() {
        val catalog = NfcCatalog.empty()

        assertEquals(catalog, NfcCatalogCodec.decode(NfcCatalogCodec.encode(catalog)))
    }

    @Test
    fun editorKeepsIdsAndIncrementsRevision() {
        val first = content("first", NfcContentType.URI, "https://example.com")
        val second = content("second", NfcContentType.TEXT, "Hola")
        val added = NfcCatalogEditor.add(NfcCatalog.empty(), first)
        val withSecond = NfcCatalogEditor.add(added, second)
        val reordered = NfcCatalogEditor.move(withSecond, 1, 0)
        val edited = NfcCatalogEditor.update(
            reordered,
            second.copy(name = "Second", value = "New text")
        )

        assertEquals(4, edited.revision)
        assertEquals(listOf("second", "first"), edited.items.map { it.id })
        assertEquals("New text", edited.items.first().value)
    }

    @Test
    fun duplicateIdsAndRelativeUrisAreRejected() {
        val duplicate = content("same", NfcContentType.TEXT, "Uno")

        assertThrows(IllegalArgumentException::class.java) {
            NfcCatalogValidator.validate(NfcCatalog(items = listOf(duplicate, duplicate)))
        }
        assertThrows(IllegalArgumentException::class.java) {
            NfcCatalogValidator.validate(
                content("relative", NfcContentType.URI, "example.com/path")
            )
        }
    }

    @Test
    fun oversizedCatalogIsRejected() {
        val catalog = NfcCatalog(
            items = listOf(content("large", NfcContentType.TEXT, "x".repeat(102_400)))
        )

        assertThrows(IllegalArgumentException::class.java) {
            NfcCatalogCodec.encode(catalog)
        }
    }

    private fun content(
        id: String,
        type: NfcContentType,
        value: String
    ): NfcContent {
        return NfcContent(
            id = id,
            name = id.replaceFirstChar(Char::uppercase),
            type = type,
            value = value
        )
    }
}
