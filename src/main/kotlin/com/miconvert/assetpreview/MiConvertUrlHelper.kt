package com.miconvert.assetpreview

/**
 * Generates dynamic MiConvert URLs based on file extension.
 */
object MiConvertUrlHelper {

    private const val BASE_URL = "https://miconvert.com/en"

    /**
     * Attribution for links opened from inside the IDE. The IDE hands the URL to
     * the system browser without a Referer header, so this query string is the
     * only thing that tells the site the visit came from this plugin. It is
     * appended at the point of use — putting it on BASE_URL would place it
     * before the path segment.
     */
    private const val UTM = "utm_source=jetbrains&utm_medium=app&utm_campaign=jetbrains-asset-preview"

    private val EXTENSION_TO_PATH = mapOf(
        "png" to "png-to-webp",
        "jpg" to "jpg-to-webp",
        "jpeg" to "jpg-to-webp",
        "gif" to "gif-to-webp",
        "bmp" to "bmp-to-webp",
        "tiff" to "tiff-to-webp",
        // `convert-to-webp` has never existed on the site — it 404s, so SVG and
        // WebP files (and every unrecognised extension, via the fallback below)
        // sent the user to a dead page. These three are verified 200.
        "svg" to "svg-to-webp",
        "webp" to "webp-to-png"
    )

    /**
     * Get the MiConvert optimization URL for the given file extension.
     * @param extension The file extension (without dot, case-insensitive)
     * @return The full MiConvert URL for converting to WebP
     */
    fun getOptimizeUrl(extension: String): String {
        val path = EXTENSION_TO_PATH[extension.lowercase()] ?: "image-converters"
        return "$BASE_URL/$path?$UTM"
    }
}
