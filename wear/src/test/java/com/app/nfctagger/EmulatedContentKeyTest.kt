package com.app.nfctagger

import com.app.nfctagger.shared.NfcContent
import com.app.nfctagger.shared.NfcContentType
import org.junit.Assert.assertNotEquals
import org.junit.Test

class EmulatedContentKeyTest {
    @Test
    fun editingContentWithTheSameIdInvalidatesTheEmulatorCache() {
        val original = NfcContent(
            id = "stable-id",
            name = "Website",
            type = NfcContentType.URI,
            value = "https://example.com/old"
        )
        val edited = original.copy(value = "https://example.com/new")

        assertNotEquals(
            EmulatedContentKey(revision = 3, content = original),
            EmulatedContentKey(revision = 4, content = edited)
        )
    }
}
