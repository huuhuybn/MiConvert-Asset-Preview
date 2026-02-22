package com.miconvert.assetpreview

import com.github.weisj.jsvg.SVGDocument
import com.github.weisj.jsvg.attributes.ViewBox
import com.github.weisj.jsvg.parser.SVGLoader
import com.intellij.openapi.diagnostic.Logger
import com.intellij.openapi.project.Project
import com.intellij.openapi.vfs.LocalFileSystem
import com.intellij.openapi.vfs.VirtualFile
import com.intellij.psi.PsiElement
import java.awt.Graphics2D
import java.awt.RenderingHints
import java.awt.image.BufferedImage
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.util.Base64
import javax.imageio.ImageIO
import javax.swing.JComponent

/**
 * Data class holding image preview information.
 *
 * @param base64Thumbnail Base64-encoded PNG thumbnail (null if skipped for large files)
 * @param width Original image width in pixels (null if not loaded)
 * @param height Original image height in pixels (null if not loaded)
 * @param fileSizeBytes Total file size in bytes
 * @param extension File extension (lowercase, without dot)
 * @param fileName Display name for the file
 */
data class ImageInfo(
    val base64Thumbnail: String?,
    val width: Int?,
    val height: Int?,
    val fileSizeBytes: Long,
    val extension: String,
    val fileName: String
)

/**
 * Handles image loading, thumbnail generation, and metadata extraction.
 *
 * Key safety features:
 * - File size checked via VirtualFile.length BEFORE loading into RAM
 * - Files >2MB bypass ImageIO entirely (only show metadata + CTA)
 * - SVG rendered directly at target size via JSVG (never full-size rasterization)
 * - WebP support via TwelveMonkeys ImageIO plugin
 */
object ImagePreviewGenerator {

    private val LOG = Logger.getInstance(ImagePreviewGenerator::class.java)
    private const val MAX_THUMBNAIL_WIDTH = 250
    private const val MAX_FILE_SIZE_FOR_PREVIEW = 2 * 1024 * 1024L // 2MB
    private const val MAX_BASE64_CHARS_FOR_PREVIEW = (2 * 1024 * 1024 * 4) / 3L // ~2.67M chars

    /**
     * Generate preview info for a local image file path.
     *
     * @param path The image file path (relative or absolute)
     * @param extension The file extension (lowercase)
     * @param element The PSI element for context (used for relative path resolution)
     * @param project The current project
     * @return ImageInfo with thumbnail and metadata, or null on failure
     */
    fun generateFromPath(
        path: String,
        extension: String,
        element: PsiElement,
        project: Project
    ): ImageInfo? {
        try {
            val virtualFile = resolveVirtualFile(path, element, project) ?: return null

            val fileSizeBytes = virtualFile.length
            val fileName = virtualFile.name

            // Phase 1: Check file size FIRST — avoid loading large files into RAM
            if (fileSizeBytes > MAX_FILE_SIZE_FOR_PREVIEW) {
                return ImageInfo(
                    base64Thumbnail = null,
                    width = null,
                    height = null,
                    fileSizeBytes = fileSizeBytes,
                    extension = extension,
                    fileName = fileName
                )
            }

            // Phase 2: Load and generate thumbnail
            val fileBytes = virtualFile.contentsToByteArray()

            return when (extension) {
                "svg" -> generateFromSvgBytes(fileBytes, fileSizeBytes, extension, fileName)
                else -> generateFromRasterBytes(fileBytes, fileSizeBytes, extension, fileName)
            }
        } catch (e: Exception) {
            LOG.warn("Failed to generate preview for path: $path", e)
            return null
        }
    }

    /**
     * Generate preview info for a Base64-encoded image string.
     *
     * @param dataUri The complete data URI (data:image/...;base64,...)
     * @return ImageInfo with thumbnail and metadata, or null on failure
     */
    fun generateFromBase64(dataUri: String): ImageInfo? {
        try {
            // Extract the MIME type and base64 data
            val commaIndex = dataUri.indexOf(',')
            if (commaIndex < 0) return null

            val header = dataUri.substring(0, commaIndex)
            val base64Data = dataUri.substring(commaIndex + 1)

            // Extract extension from MIME type (e.g., "data:image/png;base64" -> "png")
            val mimeMatch = Regex("""data:image/([^;]+);base64""").find(header)
            val extension = mimeMatch?.groupValues?.get(1)?.lowercase() ?: "png"

            // Phase 1: Estimate file size from Base64 length (cheap)
            val estimatedSize = (base64Data.length.toLong() * 3) / 4
            val fileName = "base64-image.$extension"

            // Skip preview for very large Base64 strings
            if (base64Data.length.toLong() > MAX_BASE64_CHARS_FOR_PREVIEW) {
                return ImageInfo(
                    base64Thumbnail = null,
                    width = null,
                    height = null,
                    fileSizeBytes = estimatedSize,
                    extension = extension,
                    fileName = fileName
                )
            }

            // Phase 2: Decode and generate thumbnail
            val imageBytes = Base64.getDecoder().decode(base64Data)

            return when (extension) {
                "svg+xml" -> generateFromSvgBytes(imageBytes, estimatedSize, "svg", fileName)
                else -> generateFromRasterBytes(imageBytes, estimatedSize, extension, fileName)
            }
        } catch (e: Exception) {
            LOG.warn("Failed to generate preview for Base64 image", e)
            return null
        }
    }

    /**
     * Generate thumbnail from raster image bytes (PNG, JPG, WebP, GIF, etc.)
     * WebP is handled transparently by TwelveMonkeys ImageIO plugin.
     */
    private fun generateFromRasterBytes(
        imageBytes: ByteArray,
        fileSizeBytes: Long,
        extension: String,
        fileName: String
    ): ImageInfo? {
        val inputStream = ByteArrayInputStream(imageBytes)
        val originalImage = ImageIO.read(inputStream) ?: return null

        val originalWidth = originalImage.width
        val originalHeight = originalImage.height

        // Scale down to max width
        val thumbnail = scaleThumbnail(originalImage)
        val base64Thumbnail = encodeToBase64Png(thumbnail)

        return ImageInfo(
            base64Thumbnail = base64Thumbnail,
            width = originalWidth,
            height = originalHeight,
            fileSizeBytes = fileSizeBytes,
            extension = extension,
            fileName = fileName
        )
    }

    /**
     * Generate thumbnail from SVG bytes using JSVG.
     * Renders directly at 250px target width — NEVER full-size rasterization.
     */
    private fun generateFromSvgBytes(
        svgBytes: ByteArray,
        fileSizeBytes: Long,
        extension: String,
        fileName: String
    ): ImageInfo? {
        try {
            val loader = SVGLoader()
            val svgDocument: SVGDocument = loader.load(ByteArrayInputStream(svgBytes)) ?: return null

            val svgSize = svgDocument.size()
            val svgWidth = svgSize.width
            val svgHeight = svgSize.height

            if (svgWidth <= 0 || svgHeight <= 0) return null

            // Calculate target dimensions (render directly at 250px max width)
            val scale = if (svgWidth > MAX_THUMBNAIL_WIDTH) {
                MAX_THUMBNAIL_WIDTH.toFloat() / svgWidth
            } else {
                1.0f
            }
            val targetWidth = (svgWidth * scale).toInt().coerceAtLeast(1)
            val targetHeight = (svgHeight * scale).toInt().coerceAtLeast(1)

            // Render directly at target size — no full-size rasterization!
            val thumbnail = BufferedImage(targetWidth, targetHeight, BufferedImage.TYPE_INT_ARGB)
            val g2d: Graphics2D = thumbnail.createGraphics()
            g2d.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON)
            g2d.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY)

            svgDocument.render(null as JComponent?, g2d, ViewBox(0f, 0f, svgWidth, svgHeight))

            g2d.dispose()

            val base64Thumbnail = encodeToBase64Png(thumbnail)

            return ImageInfo(
                base64Thumbnail = base64Thumbnail,
                width = svgWidth.toInt(),
                height = svgHeight.toInt(),
                fileSizeBytes = fileSizeBytes,
                extension = extension,
                fileName = fileName
            )
        } catch (e: Exception) {
            LOG.warn("Failed to render SVG", e)
            return null
        }
    }

    /**
     * Scale a BufferedImage to fit within MAX_THUMBNAIL_WIDTH while maintaining aspect ratio.
     */
    private fun scaleThumbnail(original: BufferedImage): BufferedImage {
        if (original.width <= MAX_THUMBNAIL_WIDTH) return original

        val scale = MAX_THUMBNAIL_WIDTH.toDouble() / original.width
        val targetWidth = MAX_THUMBNAIL_WIDTH
        val targetHeight = (original.height * scale).toInt().coerceAtLeast(1)

        val scaled = BufferedImage(targetWidth, targetHeight, BufferedImage.TYPE_INT_ARGB)
        val g2d: Graphics2D = scaled.createGraphics()
        g2d.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR)
        g2d.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY)
        g2d.drawImage(original, 0, 0, targetWidth, targetHeight, null)
        g2d.dispose()
        return scaled
    }

    /**
     * Encode a BufferedImage as a Base64 PNG string for embedding in HTML <img> tags.
     */
    private fun encodeToBase64Png(image: BufferedImage): String {
        val baos = ByteArrayOutputStream()
        ImageIO.write(image, "png", baos)
        return Base64.getEncoder().encodeToString(baos.toByteArray())
    }

    /**
     * Resolve a file path to a VirtualFile using IntelliJ's VFS.
     * Tries relative-to-containing-file first, then relative-to-project-root, then absolute.
     */
    private fun resolveVirtualFile(
        path: String,
        element: PsiElement,
        project: Project
    ): VirtualFile? {
        // 1. Try relative to the containing file's directory
        val containingVirtualFile = element.containingFile?.originalFile?.virtualFile
        if (containingVirtualFile != null) {
            val parentDir = containingVirtualFile.parent
            val resolved = parentDir?.findFileByRelativePath(path)
            if (resolved != null && resolved.isValid && !resolved.isDirectory) {
                return resolved
            }
        }

        // 2. Try relative to project base directory
        val projectDir = project.basePath
        if (projectDir != null) {
            val projectVFile = LocalFileSystem.getInstance().findFileByPath(projectDir)
            val resolved = projectVFile?.findFileByRelativePath(path)
            if (resolved != null && resolved.isValid && !resolved.isDirectory) {
                return resolved
            }
        }

        // 3. Try as absolute path
        val absoluteResolved = LocalFileSystem.getInstance().findFileByPath(path)
        if (absoluteResolved != null && absoluteResolved.isValid && !absoluteResolved.isDirectory) {
            return absoluteResolved
        }

        return null
    }
}
