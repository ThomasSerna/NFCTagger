package com.app.nfctagger

import android.annotation.SuppressLint
import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit
import com.app.nfctagger.shared.NfcCatalog
import com.app.nfctagger.shared.NfcCatalogCodec
import com.app.nfctagger.shared.NfcContent
import com.app.nfctagger.shared.NfcNdefEncoder
import java.util.Base64

class WearCatalogStore(context: Context) {
    private val preferences = context.getSharedPreferences(
        PREFERENCES_NAME,
        Context.MODE_PRIVATE
    )

    fun getCatalog(): NfcCatalog {
        val encoded = preferences.getString(KEY_CATALOG, null)
            ?: return NfcCatalog.empty()

        return runCatching {
            NfcCatalogCodec.decode(Base64.getDecoder().decode(encoded))
        }.getOrDefault(NfcCatalog.empty())
    }

    @SuppressLint("UseKtx")
    fun saveCatalog(catalog: NfcCatalog): Boolean {
        catalog.items.forEach(NfcNdefEncoder::encode)
        val encoded = Base64.getEncoder().encodeToString(
            NfcCatalogCodec.encode(catalog)
        )
        val selectedId = preferences.getString(KEY_SELECTED_CONTENT_ID, null)
        val selectionStillExists = catalog.items.any { it.id == selectedId }

        return preferences.edit().run {
            putString(KEY_CATALOG, encoded)
            if (!selectionStillExists) {
                remove(KEY_SELECTED_CONTENT_ID)
            }
            commit()
        }
    }

    fun getSelected(): NfcContent? {
        val selectedId = preferences.getString(KEY_SELECTED_CONTENT_ID, null)
            ?: return null
        return getCatalog().items.firstOrNull { it.id == selectedId }
    }

    fun select(content: NfcContent) {
        require(getCatalog().items.any { it.id == content.id }) {
            "The selected content must belong to the synchronized catalog"
        }
        preferences.edit {
            putString(KEY_SELECTED_CONTENT_ID, content.id)
        }
    }

    fun registerCatalogListener(
        onCatalogChanged: (NfcCatalog) -> Unit
    ): SharedPreferences.OnSharedPreferenceChangeListener {
        return SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
            if (key == KEY_CATALOG) {
                onCatalogChanged(getCatalog())
            }
        }.also(preferences::registerOnSharedPreferenceChangeListener)
    }

    fun unregisterCatalogListener(
        listener: SharedPreferences.OnSharedPreferenceChangeListener
    ) {
        preferences.unregisterOnSharedPreferenceChangeListener(listener)
    }

    companion object {
        private const val PREFERENCES_NAME = "wear_nfc_catalog"
        private const val KEY_CATALOG = "catalog_payload"
        private const val KEY_SELECTED_CONTENT_ID = "selected_content_id"
    }
}
