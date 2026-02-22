package com.miconvert.assetpreview

/**
 * Builds Swing-compatible HTML for IntelliJ tooltip popups.
 *
 * Uses only basic HTML tags compatible with IntelliJ's limited Swing HTML renderer:
 * <html>, <body>, <table>, <tr>, <td>, <img>, <b>, <br>, <a>, <font>
 * Uses <table bgcolor="..."> instead of CSS background-color for color blocks.
 */
object HtmlTooltipBuilder {

    private const val LARGE_FILE_THRESHOLD = 500 * 1024L // 500KB

    /**
     * Build HTML popup for a HEX color preview.
     * Shows a 20x20 color swatch and the hex value.
     */
    fun buildHexColorHtml(hexValue: String): String {
        // Normalize short hex to 6-char for bgcolor compatibility
        val normalizedHex = normalizeHex(hexValue)

        return buildString {
            append("<html><body>")
            append("<table cellpadding='4' cellspacing='0' border='0'>")
            append("<tr>")
            // Color swatch cell
            append("<td width='24' height='24' bgcolor='$normalizedHex'")
            append(" style='border: 1px solid #888;'>&nbsp;&nbsp;&nbsp;</td>")
            // Color text cell
            append("<td>&nbsp;<b><font face='monospaced' size='4'>$hexValue</font></b></td>")
            append("</tr>")
            append("</table>")
            append("<br><font size='2' color='#888888'>MiConvert Asset Preview</font>")
            append("</body></html>")
        }
    }

    /**
     * Build HTML popup for an image preview.
     * Shows: thumbnail (if available), dimensions, file size, and CTA for large files.
     */
    fun buildImagePreviewHtml(imageInfo: ImageInfo): String {
        return buildString {
            append("<html><body>")

            // Image thumbnail (if available)
            if (imageInfo.base64Thumbnail != null) {
                append("<img src='data:image/png;base64,${imageInfo.base64Thumbnail}'")
                append(" width='${calculateDisplayWidth(imageInfo)}'")
                append(" /><br>")
            }

            // File name
            append("<b>${escapeHtml(imageInfo.fileName)}</b><br>")

            // Metadata: dimensions + size
            if (imageInfo.width != null && imageInfo.height != null) {
                append("<font size='2' color='#AAAAAA'>")
                append("📐 ${imageInfo.width} × ${imageInfo.height} px")
                append("</font><br>")
            }

            append("<font size='2' color='#AAAAAA'>")
            append("📦 ${formatFileSize(imageInfo.fileSizeBytes)}")
            append("</font><br>")

            // No thumbnail warning for very large files
            if (imageInfo.base64Thumbnail == null) {
                append("<br>")
                append("<font size='2' color='#FFA500'>")
                append("⚠️ File too large to preview (>2MB)")
                append("</font><br>")
            }

            // CTA for large files (>500KB)
            if (imageInfo.fileSizeBytes > LARGE_FILE_THRESHOLD) {
                val url = MiConvertUrlHelper.getOptimizeUrl(imageInfo.extension)
                val sizeStr = formatFileSize(imageInfo.fileSizeBytes)

                append("<br>")
                append("<table cellpadding='6' cellspacing='0' border='0' width='100%'>")
                append("<tr><td bgcolor='#2D1117'>")
                append("<font color='#FF6B6B' size='3'>")
                append("🚨 <b>Large file detected</b> ($sizeStr)")
                append("</font><br>")
                append("<a href='$url'>")
                append("<font color='#58A6FF' size='3'>")
                append("⚡ Optimize to WebP via MiConvert →")
                append("</font></a>")
                append("</td></tr>")
                append("</table>")
            }

            append("<br><font size='2' color='#888888'>MiConvert Asset Preview</font>")
            append("</body></html>")
        }
    }

    /**
     * Calculate display width for the thumbnail in the popup.
     */
    private fun calculateDisplayWidth(imageInfo: ImageInfo): Int {
        if (imageInfo.width == null) return 250
        return imageInfo.width.coerceAtMost(250)
    }

    /**
     * Format file size in human-readable form.
     */
    fun formatFileSize(bytes: Long): String {
        return when {
            bytes < 1024 -> "$bytes B"
            bytes < 1024 * 1024 -> String.format("%.1f KB", bytes / 1024.0)
            else -> String.format("%.2f MB", bytes / (1024.0 * 1024.0))
        }
    }

    /**
     * Normalize short hex codes (#FFF -> #FFFFFF, #FFFA -> #FFFFFF)
     * for bgcolor attribute compatibility.
     */
    private fun normalizeHex(hex: String): String {
        val raw = hex.removePrefix("#")
        return when (raw.length) {
            3 -> "#${raw[0]}${raw[0]}${raw[1]}${raw[1]}${raw[2]}${raw[2]}"
            4 -> "#${raw[0]}${raw[0]}${raw[1]}${raw[1]}${raw[2]}${raw[2]}" // drop alpha for bgcolor
            8 -> "#${raw.substring(0, 6)}" // drop alpha for bgcolor
            else -> hex
        }
    }

    /**
     * Escape HTML special characters.
     */
    private fun escapeHtml(text: String): String {
        return text
            .replace("&", "&amp;")
            .replace("<", "&lt;")
            .replace(">", "&gt;")
            .replace("\"", "&quot;")
    }
}
