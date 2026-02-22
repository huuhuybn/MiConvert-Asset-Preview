package com.miconvert.assetpreview

/**
 * Detects whether a string literal contains an image path, Base64 image, or HEX color.
 */
object AssetDetector {

    private val IMAGE_PATH_REGEX = Regex(
        """.*\.(png|jpg|jpeg|webp|svg|gif)(\?.*)?$""",
        RegexOption.IGNORE_CASE
    )

    private val BASE64_IMAGE_REGEX = Regex(
        """^data:image/[^;]+;base64,.+""",
        RegexOption.DOT_MATCHES_ALL
    )

    private val HEX_COLOR_REGEX = Regex(
        """^#([0-9A-Fa-f]{3,4}|[0-9A-Fa-f]{6}|[0-9A-Fa-f]{8})$"""
    )

    /**
     * Analyze the given string and return the detected asset type, or null if not recognized.
     */
    fun detect(text: String): DetectedAsset? {
        val trimmed = text.trim()

        if (trimmed.isEmpty()) return null

        // Check Base64 first (most specific prefix match)
        if (BASE64_IMAGE_REGEX.matches(trimmed)) {
            return DetectedAsset.Base64Image(trimmed)
        }

        // Check HEX color
        if (HEX_COLOR_REGEX.matches(trimmed)) {
            return DetectedAsset.HexColor(trimmed)
        }

        // Check image file path
        val pathMatch = IMAGE_PATH_REGEX.matchEntire(trimmed)
        if (pathMatch != null) {
            val extension = pathMatch.groupValues[1].lowercase()
            return DetectedAsset.ImagePath(trimmed, extension)
        }

        return null
    }
}

/**
 * Sealed class representing the type of asset detected in a string literal.
 */
sealed class DetectedAsset {
    /**
     * A local or relative image file path.
     * @param path The raw path string
     * @param extension The file extension (lowercase, without dot)
     */
    data class ImagePath(val path: String, val extension: String) : DetectedAsset()

    /**
     * A Base64-encoded image string (data:image/...;base64,...).
     * @param fullString The complete data URI
     */
    data class Base64Image(val fullString: String) : DetectedAsset()

    /**
     * A HEX color code (e.g., #FFF, #FF5733, #FF573380).
     * @param value The full hex string including #
     */
    data class HexColor(val value: String) : DetectedAsset()
}
