package com.miconvert.assetpreview

import com.intellij.ide.BrowserUtil
import com.intellij.lang.documentation.AbstractDocumentationProvider
import com.intellij.lang.documentation.ExternalDocumentationHandler
import com.intellij.openapi.application.ApplicationManager
import com.intellij.openapi.diagnostic.Logger
import com.intellij.openapi.editor.Editor
import com.intellij.openapi.project.Project
import com.intellij.psi.PsiElement
import com.intellij.psi.PsiFile
import com.intellij.psi.PsiLanguageInjectionHost
import java.util.concurrent.CompletableFuture
import java.util.concurrent.TimeUnit
import java.util.concurrent.TimeoutException

/**
 * Main DocumentationProvider that intercepts hover events on string literals
 * and displays image/color previews in the IDE tooltip popup.
 *
 * Registered with order="first" in plugin.xml so it runs before built-in providers.
 * Returns null for non-matching strings to let default providers handle them.
 *
 * Implements ExternalDocumentationHandler to intercept <a href> clicks
 * and open MiConvert URLs in the system browser.
 */
class AssetPreviewDocumentationProvider : AbstractDocumentationProvider(), ExternalDocumentationHandler {

    private val log = Logger.getInstance(AssetPreviewDocumentationProvider::class.java)

    companion object {
        private const val TIMEOUT_SECONDS = 2L
        private const val MICONVERT_URL_PREFIX = "https://miconvert.com"
    }

    // ==========================================
    // DocumentationProvider — Hover Detection
    // ==========================================

    /**
     * Called when the user hovers over an element in the editor.
     * Returns the element if it's a string literal containing a detectable asset;
     * returns null to delegate to default providers.
     */
    override fun getCustomDocumentationElement(
        editor: Editor,
        file: PsiFile,
        contextElement: PsiElement?,
        targetOffset: Int
    ): PsiElement? {
        if (contextElement == null) return null

        // Extract full string content (handling concatenation for Base64)
        val stringContent = extractStringContent(contextElement) ?: return null
        if (stringContent.isBlank()) return null

        // Run detection — only claim this element if it matches an asset pattern
        val detected = AssetDetector.detect(stringContent)
        return if (detected != null) contextElement else null
    }

    /**
     * Generate the HTML documentation popup for the hovered element.
     * Runs image loading on a pooled thread to avoid UI freezes.
     */
    override fun generateDoc(element: PsiElement?, originalElement: PsiElement?): String? {
        val target = originalElement ?: element ?: return null
        val project = target.project

        val stringContent = extractStringContent(target) ?: return null
        val detected = AssetDetector.detect(stringContent) ?: return null

        return when (detected) {
            is DetectedAsset.HexColor -> {
                HtmlTooltipBuilder.buildHexColorHtml(detected.value)
            }

            is DetectedAsset.ImagePath -> {
                generateImageDocAsync(project, target) {
                    ImagePreviewGenerator.generateFromPath(
                        detected.path, detected.extension, target, project
                    )
                }
            }

            is DetectedAsset.Base64Image -> {
                generateImageDocAsync(project, target) {
                    ImagePreviewGenerator.generateFromBase64(detected.fullString)
                }
            }
        }
    }

    /**
     * Run image generation on a pooled thread with timeout to avoid UI freezes.
     *
     * @param project The current project
     * @param element The PSI element for context
     * @param generator Lambda that performs the actual image generation
     * @return HTML string for the tooltip, or a fallback message on timeout
     */
    private fun generateImageDocAsync(
        project: Project,
        element: PsiElement,
        generator: () -> ImageInfo?
    ): String? {
        val future = CompletableFuture<ImageInfo?>()

        ApplicationManager.getApplication().executeOnPooledThread {
            try {
                val info = generator()
                future.complete(info)
            } catch (e: Exception) {
                log.warn("Image generation failed", e)
                future.complete(null)
            }
        }

        return try {
            val imageInfo = future.get(TIMEOUT_SECONDS, TimeUnit.SECONDS)
            if (imageInfo != null) {
                HtmlTooltipBuilder.buildImagePreviewHtml(imageInfo)
            } else {
                null // Let default providers handle it
            }
        } catch (e: TimeoutException) {
            log.info("Image preview generation timed out")
            "<html><body><font color='#888888'>⏳ Preview loading timed out</font></body></html>"
        }
    }

    // ==========================================
    // ExternalDocumentationHandler — Link Clicks
    // ==========================================

    /**
     * Handle clicks on links within the documentation popup.
     * Opens MiConvert URLs in the system browser.
     */
    override fun handleExternalLink(psiManager: com.intellij.psi.PsiManager?, link: String?, context: PsiElement?): Boolean {
        if (link != null && link.startsWith(MICONVERT_URL_PREFIX)) {
            BrowserUtil.browse(link)
            return true
        }
        return false
    }

    override fun canHandleExternal(element: PsiElement?, originalElement: PsiElement?): Boolean {
        return false
    }

    override fun handleExternal(element: PsiElement?, originalElement: PsiElement?): Boolean {
        return false
    }

    // ==========================================
    // String Content Extraction
    // ==========================================

    /**
     * Extract the text content of a string literal PSI element.
     *
     * Handles:
     * - Simple string literals: "hello.png"
     * - String concatenation: "data:image/png;base64," + "iVBOR..." + "w0KGgo..."
     *   (common in IDE for long Base64 strings)
     *
     * Uses IntelliJ's PsiLanguageInjectionHost for clean string literal detection.
     */
    private fun extractStringContent(element: PsiElement): String? {
        // Walk up to find the string literal parent if we're inside one
        var current: PsiElement? = element

        // Try to find a string literal element
        while (current != null) {
            val text = current.text

            // Check if this is a quoted string literal
            if (isQuotedStringLiteral(text)) {
                return stripQuotes(text)
            }

            // Check for PsiLanguageInjectionHost (standard way to identify string literals)
            if (current is PsiLanguageInjectionHost) {
                return stripQuotes(current.text)
            }

            // Check for string concatenation (parent is a binary/polyadic expression)
            val parentText = current.parent?.text
            if (parentText != null && isStringConcatenation(current.parent)) {
                return extractConcatenatedString(current.parent)
            }

            // Only go up a few levels to avoid performance issues
            if (current == element.parent?.parent) break
            current = current.parent
        }

        // Fallback: try the element itself
        val text = element.text
        if (isQuotedStringLiteral(text)) {
            return stripQuotes(text)
        }

        return null
    }

    /**
     * Check if an element represents string concatenation (e.g., "a" + "b").
     */
    private fun isStringConcatenation(element: PsiElement?): Boolean {
        if (element == null) return false
        val className = element.javaClass.simpleName.lowercase()
        // Matches various IDE PSI types: PsiPolyadicExpression, PsiBinaryExpression, etc.
        return className.contains("polyadic") ||
                className.contains("binary") ||
                className.contains("concatenat")
    }

    /**
     * Extract the full concatenated string from a polyadic/binary expression.
     * Collects all string literal children and joins them.
     */
    private fun extractConcatenatedString(expression: PsiElement): String? {
        val parts = StringBuilder()
        var foundStringPart = false

        for (child in expression.children) {
            val text = child.text.trim()
            if (isQuotedStringLiteral(text)) {
                parts.append(stripQuotes(text))
                foundStringPart = true
            }
            // Skip operators (+) and whitespace
        }

        return if (foundStringPart) parts.toString() else null
    }

    /**
     * Check if the text looks like a quoted string literal.
     */
    private fun isQuotedStringLiteral(text: String): Boolean {
        if (text.length < 2) return false
        return (text.startsWith("\"") && text.endsWith("\"")) ||
                (text.startsWith("'") && text.endsWith("'"))
    }

    /**
     * Strip surrounding quotes from a string literal.
     */
    private fun stripQuotes(text: String): String {
        if (text.length < 2) return text
        val start = if (text.startsWith("\"\"\"")) 3 else 1 // Handle triple-quoted strings
        val end = if (text.endsWith("\"\"\"")) text.length - 3 else text.length - 1
        return if (start < end) text.substring(start, end) else ""
    }
}
