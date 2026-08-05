package com.app.nfctagger

import android.content.Context
import android.util.Log
import com.app.nfctagger.shared.NfcCatalog
import com.app.nfctagger.shared.NfcCatalogCodec
import com.app.nfctagger.shared.NfcCatalogContract
import com.app.nfctagger.shared.NfcNdefEncoder
import com.google.android.gms.wearable.DataEvent
import com.google.android.gms.wearable.DataEventBuffer
import com.google.android.gms.wearable.Wearable
import com.google.android.gms.wearable.WearableListenerService

class CatalogDataLayerService : WearableListenerService() {
    override fun onDataChanged(dataEvents: DataEventBuffer) {
        dataEvents.forEach { event ->
            val item = event.dataItem
            if (item.uri.path != NfcCatalogContract.DATA_PATH) {
                return@forEach
            }

            when (event.type) {
                DataEvent.TYPE_CHANGED -> {
                    val payload = item.data ?: return@forEach
                    CatalogDataLayer.applyPayload(this, payload)
                        .onFailure { error ->
                            Log.w(TAG, "Rejected synchronized NFC catalog", error)
                        }
                }

                DataEvent.TYPE_DELETED -> {
                    val currentRevision = WearCatalogStore(this).getCatalog().revision
                    WearCatalogStore(this).saveCatalog(
                        NfcCatalog(revision = currentRevision + 1)
                    )
                }
            }
        }
    }

    companion object {
        private const val TAG = "CatalogDataLayer"
    }
}

object CatalogDataLayer {
    fun applyPayload(context: Context, payload: ByteArray): Result<NfcCatalog> {
        return runCatching {
            val catalog = NfcCatalogCodec.decode(payload)
            catalog.items.forEach(NfcNdefEncoder::encode)
            check(WearCatalogStore(context).saveCatalog(catalog)) {
                "Could not persist the synchronized catalog"
            }
            catalog
        }
    }

    fun refresh(context: Context, onFinished: (Result<NfcCatalog?>) -> Unit = {}) {
        runCatching {
            Wearable.getDataClient(context.applicationContext).dataItems
        }.onFailure { error ->
            onFinished(Result.failure(error))
        }.onSuccess { task ->
            task.addOnFailureListener { error ->
                onFinished(Result.failure(error))
            }.addOnSuccessListener { buffer ->
                val result = runCatching {
                    val latest = buffer
                        .asSequence()
                        .filter { it.uri.path == NfcCatalogContract.DATA_PATH }
                        .mapNotNull { item ->
                            item.data?.let { payload ->
                                runCatching { NfcCatalogCodec.decode(payload) }.getOrNull()
                            }
                        }
                        .maxByOrNull(NfcCatalog::revision)

                    latest?.also { catalog ->
                        catalog.items.forEach(NfcNdefEncoder::encode)
                        check(WearCatalogStore(context).saveCatalog(catalog))
                    }
                }
                buffer.release()
                onFinished(result)
            }
        }
    }
}
