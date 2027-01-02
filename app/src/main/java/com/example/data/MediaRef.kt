package com.example.data

/**
 * How a database field points at stored media. Several items are joined with '|'.
 * One item is "goatm:<p|v|a>:<width>:<height>:<size>:<id>.<key>;<id>.<key>...", a file cut
 * into pieces of [PIECE_BYTES], each with its own key. Older items are "goat:<id>:<key>"
 * (or "goatv:" for a video), one file of unrecorded size.
 */
data class MediaRef(
    val video: Boolean,
    val width: Int,
    val height: Int,
    val size: Long,
    val parts: List<Part>,
) {
    data class Part(val id: Long, val key: String)

    companion object {
        const val PIECE_BYTES = 32L * 1024 * 1024

        fun items(value: String): List<String> = value.split('|').filter { it.isNotBlank() }

        fun format(kind: Char, width: Int, height: Int, size: Long, parts: List<Part>) =
            "goatm:$kind:$width:$height:$size:" + parts.joinToString(";") { "${it.id}.${it.key}" }

        fun parse(item: String): MediaRef {
            val f = item.split(':')
            return if (f[0] == "goatm") {
                val parts = f[5].split(';').map { Part(it.substringBefore('.').toLong(), it.substringAfter('.')) }
                MediaRef(f[1] == "v", f[2].toInt(), f[3].toInt(), f[4].toLong(), parts)
            } else {
                MediaRef(f[0] == "goatv", 0, 0, -1L, listOf(Part(f[1].toLong(), f[2])))
            }
        }
    }
}
