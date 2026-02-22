package com.miconvert.assetpreview

/**
 * Generates dynamic MiConvert URLs based on file extension.
 */
object MiConvertUrlHelper {

    private const val BASE_URL = "https://miconvert.com/en"

    private val EXTENSION_TO_PATH = mapOf(
        "png" to "png-to-webp",
        "jpg" to "jpg-to-webp",
        "jpeg" to "jpg-to-webp",
        "gif" to "gif-to-webp",
        "bmp" to "bmp-to-webp",
        "tiff" to "tiff-to-webp",
        "svg" to "convert-to-webp",
        "webp" to "convert-to-webp"
    )

    /**
     * Get the MiConvert optimization URL for the given file extension.
     * @param extension The file extension (without dot, case-insensitive)
     * @return The full MiConvert URL for converting to WebP
     */
    fun getOptimizeUrl(extension: String): String {
        val path = EXTENSION_TO_PATH[extension.lowercase()] ?: "convert-to-webp"
        return "$BASE_URL/$path"
    }
}
