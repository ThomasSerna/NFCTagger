package com.app.nfctagger.mobile

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.app.nfctagger.shared.NfcCatalog
import com.app.nfctagger.shared.NfcCatalogEditor
import com.app.nfctagger.shared.NfcContent
import com.app.nfctagger.shared.NfcContentType
import com.app.nfctagger.shared.NfcNdefEncoder
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.util.UUID

internal data class MobileCatalogUiState(
    val catalog: NfcCatalog = NfcCatalog.empty(),
    val isLoading: Boolean = true,
    val syncMessage: String = "Loading catalog…",
    val hasError: Boolean = false
)

internal class MobileCatalogViewModel(
    application: Application
) : AndroidViewModel(application) {
    private val repository = MobileCatalogRepository(application)
    private val publisher: CatalogSyncPublisher = DataLayerCatalogSyncPublisher(application)
    private val mutationMutex = Mutex()

    private val _uiState = MutableStateFlow(MobileCatalogUiState())
    val uiState: StateFlow<MobileCatalogUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            val result = runCatching { repository.load() }
            val catalog = result.getOrDefault(NfcCatalog.empty())
            _uiState.value = MobileCatalogUiState(
                catalog = catalog,
                isLoading = false,
                syncMessage = if (result.isSuccess) {
                    "Saved on the phone. Sending to the watch…"
                } else {
                    "The saved catalog could not be read; an empty one was started."
                },
                hasError = result.isFailure
            )
            publish(catalog)
        }
    }

    fun add(name: String, type: NfcContentType, value: String) {
        mutate { catalog ->
            NfcCatalogEditor.add(
                catalog,
                NfcContent(
                    id = UUID.randomUUID().toString(),
                    name = name,
                    type = type,
                    value = value
                ).also { NfcNdefEncoder.encode(it.normalized()) }
            )
        }
    }

    fun update(id: String, name: String, type: NfcContentType, value: String) {
        mutate { catalog ->
            NfcCatalogEditor.update(
                catalog,
                NfcContent(
                    id = id,
                    name = name,
                    type = type,
                    value = value
                ).also { NfcNdefEncoder.encode(it.normalized()) }
            )
        }
    }

    fun delete(id: String) {
        mutate { catalog -> NfcCatalogEditor.delete(catalog, id) }
    }

    fun move(fromIndex: Int, toIndex: Int) {
        mutate { catalog -> NfcCatalogEditor.move(catalog, fromIndex, toIndex) }
    }

    private fun mutate(transform: (NfcCatalog) -> NfcCatalog) {
        viewModelScope.launch {
            mutationMutex.withLock {
                val result = runCatching {
                    transform(_uiState.value.catalog).also { repository.save(it) }
                }
                result.onSuccess { catalog ->
                    _uiState.value = MobileCatalogUiState(
                        catalog = catalog,
                        isLoading = false,
                        syncMessage = "Saved on the phone. Sending to the watch…"
                    )
                    publish(catalog)
                }.onFailure {
                    _uiState.value = _uiState.value.copy(
                        isLoading = false,
                        syncMessage = "Could not save: check the content and its size.",
                        hasError = true
                    )
                }
            }
        }
    }

    private fun publish(catalog: NfcCatalog) {
        publisher.publish(catalog) { result ->
            if (_uiState.value.catalog.revision == catalog.revision) {
                _uiState.value = _uiState.value.copy(
                    syncMessage = if (result.isSuccess) {
                        "Saved. Data Layer will deliver it to the watch."
                    } else {
                        "Saved; sync pending. It will retry when the app opens or the catalog changes."
                    },
                    hasError = result.isFailure
                )
            }
        }
    }
}
