package com.simohypers.limusic.wear.media

import android.net.Uri
import androidx.media3.common.C
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.TransferListener
import java.io.IOException
import kotlin.math.min

/**
 * Reads [upstream] in bounded 4 MiB byte ranges so googlevideo serves full speed instead of
 * throttling whole-file downloads to ~32 KB/s.
 */
@UnstableApi
internal class WearChunkedDataSource(
    private val upstream: DataSource,
) : DataSource {
    private var spec: DataSpec? = null
    private var position = 0L
    private var end = C.LENGTH_UNSET.toLong()
    private var chunkLeft = 0L

    override fun addTransferListener(transferListener: TransferListener) = upstream.addTransferListener(transferListener)

    override fun open(dataSpec: DataSpec): Long {
        val clean = dataSpec.withUri(Uri.parse(withoutRangeParam(dataSpec.uri.toString())))
        spec = clean
        position = clean.position
        end = if (clean.length != C.LENGTH_UNSET.toLong()) clean.position + clean.length else C.LENGTH_UNSET.toLong()
        val opened = openChunk()
        if (end == C.LENGTH_UNSET.toLong()) {
            val total =
                upstream.responseHeaders.entries
                    .firstOrNull { it.key.equals("Content-Range", ignoreCase = true) }
                    ?.value
                    ?.firstOrNull()
            end =
                totalFromContentRange(total)
                    ?: run {
                        chunkLeft = Long.MAX_VALUE
                        return opened
                    }
        }
        return end - clean.position
    }

    private fun openChunk(): Long {
        val length = if (end == C.LENGTH_UNSET.toLong()) CHUNK else min(CHUNK, end - position)
        val opened = upstream.open(spec!!.buildUpon().setPosition(position).setLength(length).build())
        chunkLeft = if (opened == C.LENGTH_UNSET.toLong()) length else opened
        return opened
    }

    override fun read(
        buffer: ByteArray,
        offset: Int,
        length: Int,
    ): Int {
        if (length == 0) return 0
        if (end != C.LENGTH_UNSET.toLong() && position >= end) return C.RESULT_END_OF_INPUT
        if (chunkLeft == 0L) {
            upstream.close()
            openChunk()
        }
        val read = upstream.read(buffer, offset, min(length.toLong(), chunkLeft).toInt())
        if (read == C.RESULT_END_OF_INPUT) {
            if (end != C.LENGTH_UNSET.toLong() && position < end) throw IOException("Range ended at $position of $end")
            return C.RESULT_END_OF_INPUT
        }
        position += read
        chunkLeft -= read
        return read
    }

    override fun getUri() = upstream.uri

    override fun getResponseHeaders(): Map<String, List<String>> = upstream.responseHeaders

    override fun close() {
        spec = null
        upstream.close()
    }

    class Factory(
        private val upstream: DataSource.Factory,
    ) : DataSource.Factory {
        override fun createDataSource() = WearChunkedDataSource(upstream.createDataSource())
    }

    companion object {
        const val CHUNK = 4L * 1024 * 1024
    }
}

private val RANGE_PARAM = Regex("([?&])range=\\d+-\\d*(&?)")

private fun withoutRangeParam(url: String): String =
    RANGE_PARAM.replace(url) { m -> if (m.groupValues[2].isNotEmpty()) m.groupValues[1] else "" }

private fun totalFromContentRange(value: String?): Long? = value?.substringAfterLast('/', "")?.toLongOrNull()
