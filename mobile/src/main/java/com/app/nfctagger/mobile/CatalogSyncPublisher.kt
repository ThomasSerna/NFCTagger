package com.app.nfctagger.mobile

import android.content.Context
import com.app.nfctagger.shared.NfcCatalog
import com.app.nfctagger.shared.NfcCatalogCodec
import com.app.nfctagger.shared.NfcCatalogContract
import com.google.android.gms.wearable.PutDataRequest
import com.google.android.gms.wearable.Wearable

internal fun interface CatalogSyncPublisher {
    fun publish(catalog: NfcCatalog, onResult: (Result<Unit>) -> Unit)
}

internal class DataLayerCatalogSyncPublisher(
    context: Context
) : CatalogSyncPublisher {
    private val appContext = context.applicationContext

    override fun publish(
        catalog: NfcCatalog,
        onResult: (Result<Unit>) -> Unit
    ) {
        val request = runCatching {
            PutDataRequest.create(NfcCatalogContract.DATA_PATH)
                .setData(NfcCatalogCodec.encode(catalog))
                .setUrgent()
        }.getOrElse { error ->
            onResult(Result.failure(error))
            return
        }

        runCatching {
            Wearable.getDataClient(appContext).putDataItem(request)
        }.onFailure { error ->
            onResult(Result.failure(error))
        }.onSuccess { task ->
            task.addOnSuccessListener {
                onResult(Result.success(Unit))
            }.addOnFailureListener { error ->
                onResult(Result.failure(error))
            }
        }
    }
}
