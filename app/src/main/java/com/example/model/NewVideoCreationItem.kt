package com.example.model

import android.net.Uri
import java.util.UUID

/**
 * Unified ordered item used by Zuvio Cut's in-app New Video creation sheet.
 * Supports mixing device gallery videos/photos and solid/bordered color mattes
 * inside a single 1 -> 2 -> 3 tap-order queue.
 */
sealed class NewVideoCreationItem {
    abstract val key: String
    abstract val displayName: String

    data class GalleryMedia(
        val uri: Uri,
        val isVideo: Boolean,
        val durationMs: Long = 5000L,
        override val displayName: String = if (isVideo) "Video" else "Photo"
    ) : NewVideoCreationItem() {
        override val key: String = "media_${uri}"
    }

    data class StockMatte(
        val id: String = "matte_${UUID.randomUUID().toString().take(8)}",
        val fillColorArgb: Long,
        val hasBorder: Boolean = false,
        val borderColorArgb: Long = 0xFFFFFFFFL,
        val borderWidthFraction: Float = 0.03f,
        val durationMs: Long = 5000L,
        override val displayName: String
    ) : NewVideoCreationItem() {
        override val key: String = "matte_$id"
    }
}
