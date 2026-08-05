package com.app.nfctagger.mobile

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.app.nfctagger.shared.NfcCatalog
import com.app.nfctagger.shared.NfcCatalogCodec
import kotlinx.coroutines.flow.first
import java.util.Base64

private val Context.catalogDataStore by preferencesDataStore(
    name = "mobile_nfc_catalog"
)

internal class MobileCatalogRepository(
    private val context: Context
) {
    suspend fun load(): NfcCatalog {
        val encoded = context.catalogDataStore.data.first()[KEY_CATALOG]
            ?: return NfcCatalog.empty()

        return NfcCatalogCodec.decode(
            Base64.getDecoder().decode(encoded)
        )
    }

    suspend fun save(catalog: NfcCatalog) {
        val encoded = Base64.getEncoder().encodeToString(
            NfcCatalogCodec.encode(catalog)
        )
        context.catalogDataStore.edit { preferences ->
            preferences[KEY_CATALOG] = encoded
        }
    }

    companion object {
        private val KEY_CATALOG = stringPreferencesKey("catalog_payload")
    }
}
