package com.app.nfctagger

import android.content.Context
import androidx.core.content.edit

data class NfcLink(
    val id: String,
    val name: String,
    val url: String
)

/**
 * Add entries to this list to make more links available in the app.
 */
object NfcLinkCatalog {
    val options = listOf(
        NfcLink(
            id = "youtube",
            name = "YouTube",
            url = "https://www.youtube.com/"
        ),
        NfcLink(
            id = "google",
            name = "Google",
            url = "https://www.google.com/"
        ),
        NfcLink(
            id = "whatsapp",
            name = "WhatsApp",
            url = "https://wa.me/12345?text=Hi"
        ),
        NfcLink(
            id = "call",
            name = "Call",
            url = "tel:12345"
        )
    )

    val default: NfcLink = options.first()

    fun findById(id: String?): NfcLink {
        return options.firstOrNull { it.id == id } ?: default
    }
}

class SelectedNfcLinkStore(context: Context) {
    private val preferences = context.getSharedPreferences(
        PREFERENCES_NAME,
        Context.MODE_PRIVATE
    )

    fun getSelected(): NfcLink {
        return NfcLinkCatalog.findById(
            preferences.getString(KEY_SELECTED_LINK_ID, null)
        )
    }

    fun select(link: NfcLink) {
        require(link in NfcLinkCatalog.options) {
            "The link must belong to NfcLinkCatalog.options"
        }

        preferences.edit {
            putString(KEY_SELECTED_LINK_ID, link.id)
        }
    }

    companion object {
        private const val PREFERENCES_NAME = "nfc_link_preferences"
        private const val KEY_SELECTED_LINK_ID = "selected_link_id"
    }
}
