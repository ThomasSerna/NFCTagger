package com.app.nfctagger.tile

import android.content.Context
import androidx.wear.protolayout.ResourceBuilders.Resources
import androidx.wear.protolayout.TimelineBuilders
import androidx.wear.protolayout.material3.Typography.BODY_LARGE
import androidx.wear.protolayout.material3.materialScope
import androidx.wear.protolayout.material3.primaryLayout
import androidx.wear.protolayout.material3.text
import androidx.wear.protolayout.types.layoutString
import androidx.wear.tiles.RequestBuilders
import androidx.wear.tiles.RequestBuilders.ResourcesRequest
import androidx.wear.tiles.TileBuilders
import androidx.wear.tiles.TileService
import androidx.wear.tiles.tooling.preview.Preview
import androidx.wear.tiles.tooling.preview.TilePreviewData
import androidx.wear.tooling.preview.devices.WearDevices
import com.app.nfctagger.R
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture

private const val RESOURCES_VERSION = "1"

/**
 * Status Tile. The HCE service does not require the Tile to be visible.
 */
class MainTileService : TileService() {

    override fun onTileRequest(
        requestParams: RequestBuilders.TileRequest
    ): ListenableFuture<TileBuilders.Tile> {
        return Futures.immediateFuture(
            createTile(
                requestParams = requestParams,
                context = this
            )
        )
    }

    override fun onTileResourcesRequest(
        requestParams: ResourcesRequest
    ): ListenableFuture<Resources> {
        return Futures.immediateFuture(createResources())
    }
}

private fun createResources(): Resources {
    return Resources.Builder()
        .setVersion(RESOURCES_VERSION)
        .build()
}

private fun createTile(
    requestParams: RequestBuilders.TileRequest,
    context: Context
): TileBuilders.Tile {
    val layout = materialScope(
        context = context,
        deviceConfiguration = requestParams.deviceConfiguration
    ) {
        primaryLayout(
            mainSlot = {
                text(
                    text = context.getString(R.string.tile_open_app).layoutString,
                    typography = BODY_LARGE
                )
            }
        )
    }

    return TileBuilders.Tile.Builder()
        .setResourcesVersion(RESOURCES_VERSION)
        .setTileTimeline(
            TimelineBuilders.Timeline.fromLayoutElement(layout)
        )
        .build()
}

@Preview(device = WearDevices.SMALL_ROUND)
@Preview(device = WearDevices.LARGE_ROUND)
fun tilePreview(context: Context): TilePreviewData {
    return TilePreviewData(
        onTileResourceRequest = { createResources() },
        onTileRequest = { requestParams ->
            createTile(
                requestParams = requestParams,
                context = context
            )
        }
    )
}
