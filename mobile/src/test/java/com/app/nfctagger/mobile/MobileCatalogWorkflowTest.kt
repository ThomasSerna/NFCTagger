package com.app.nfctagger.mobile

import com.app.nfctagger.shared.NfcCatalog
import com.app.nfctagger.shared.NfcCatalogCodec
import com.app.nfctagger.shared.NfcCatalogEditor
import com.app.nfctagger.shared.NfcContent
import com.app.nfctagger.shared.NfcContentType
import org.junit.Assert.assertEquals
import org.junit.Test

class MobileCatalogWorkflowTest {
    @Test
    fun phoneCrudWorkflowProducesTheExpectedSyncPayload() {
        val link = NfcContent(
            id = "link-id",
            name = "Website",
            type = NfcContentType.URI,
            value = "https://example.com"
        )
        val text = NfcContent(
            id = "text-id",
            name = "Message",
            type = NfcContentType.TEXT,
            value = "Hola"
        )

        val catalog = NfcCatalog.empty()
            .let { NfcCatalogEditor.add(it, link) }
            .let { NfcCatalogEditor.add(it, text) }
            .let { NfcCatalogEditor.move(it, 1, 0) }
            .let {
                NfcCatalogEditor.update(
                    it,
                    text.copy(value = "Updated text")
                )
            }

        val received = NfcCatalogCodec.decode(NfcCatalogCodec.encode(catalog))

        assertEquals(4, received.revision)
        assertEquals(listOf("text-id", "link-id"), received.items.map { it.id })
        assertEquals("Updated text", received.items.first().value)
    }

    @Test
    fun deletingTheLastItemPublishesAnEmptyCatalog() {
        val content = NfcContent(
            id = "only-id",
            name = "Only item",
            type = NfcContentType.TEXT,
            value = "Content"
        )
        val catalog = NfcCatalogEditor.delete(
            NfcCatalogEditor.add(NfcCatalog.empty(), content),
            content.id
        )

        assertEquals(emptyList<NfcContent>(), catalog.items)
        assertEquals(2, catalog.revision)
    }
}
