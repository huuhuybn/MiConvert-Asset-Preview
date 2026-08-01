# 🖼️ MiConvert Asset Preview — IntelliJ Plugin

<p align="center">
  <img src="src/main/resources/META-INF/pluginIcon.svg" alt="MiConvert Asset Preview" width="80"/>
</p>

<p align="center">
  <b>Preview image assets & colors directly in your code editor on hover.</b><br/>
  Built for all JetBrains IDEs — IntelliJ IDEA, WebStorm, Android Studio, PyCharm, and more.
</p>

<p align="center">
  <a href="https://miconvert.com?utm_source=jetbrains&utm_medium=readme&utm_campaign=jetbrains-asset-preview">🌐 MiConvert.com</a> •
  <a href="https://miconvert.com/en/image-converters?utm_source=jetbrains&utm_medium=readme&utm_campaign=jetbrains-asset-preview">⚡ Optimize Images</a> •
  <a href="https://plugins.jetbrains.com">📦 JetBrains Marketplace</a>
</p>

---

## ✨ Features

### 🖼️ Image Path Preview
Hover over any image path string (`.png`, `.jpg`, `.jpeg`, `.webp`, `.svg`, `.gif`) to instantly see a thumbnail preview with dimensions and file size.

```kotlin
val logo = "images/logo.png"  // 👈 Hover here to preview!
```

### 🎨 HEX Color Preview
Hover over HEX color codes to see a live color swatch — supports `#RGB`, `#RGBA`, `#RRGGBB`, and `#RRGGBBAA` formats.

```css
color: "#FF5733"   /* 👈 Hover to see the color! */
background: "#FFF" /* 👈 Works with short hex too */
```

### 📦 Base64 Image Preview
Hover over Base64-encoded image strings to see the decoded image preview.

```html
<img src="data:image/png;base64,iVBORw0KGgo..." />  <!-- 👈 Hover to preview! -->
```

### 🚨 Smart Large File Detection
When an image exceeds **500KB**, the plugin shows a warning with a **one-click optimization link** to [MiConvert.com](https://miconvert.com?utm_source=jetbrains&utm_medium=readme&utm_campaign=jetbrains-asset-preview) — convert to WebP for dramatically smaller file sizes.

```
🚨 Large file detected (1.2 MB)
⚡ Optimize to WebP via MiConvert →
```

---

## 🛡️ Safety & Performance

| Feature | Detail |
|---|---|
| **File size first** | `VirtualFile.length` checked before loading into RAM |
| **2MB cutoff** | Files >2MB show metadata only (no thumbnail) to prevent OOM |
| **Async rendering** | All image IO runs on a pooled thread with 2s timeout |
| **SVG direct render** | SVGs rasterized at 250px target via JSVG — never full-size |
| **Default docs preserved** | Returns `null` for non-asset strings — your JavaDoc/KDoc still works |
| **Base64 concatenation** | Handles `"..." + "..."` split strings across multiple lines |

---

## 🔧 Supported Formats

| Format | Preview | Optimization Link |
|---|---|---|
| `.png` | ✅ Thumbnail | [png-to-webp](https://miconvert.com/en/png-to-webp?utm_source=jetbrains&utm_medium=readme&utm_campaign=jetbrains-asset-preview) |
| `.jpg` / `.jpeg` | ✅ Thumbnail | [jpg-to-webp](https://miconvert.com/en/jpg-to-webp?utm_source=jetbrains&utm_medium=readme&utm_campaign=jetbrains-asset-preview) |
| `.webp` | ✅ Thumbnail (TwelveMonkeys) | [webp-to-png](https://miconvert.com/en/webp-to-png?utm_source=jetbrains&utm_medium=readme&utm_campaign=jetbrains-asset-preview) |
| `.svg` | ✅ Rasterized preview (JSVG) | [webp-to-png](https://miconvert.com/en/webp-to-png?utm_source=jetbrains&utm_medium=readme&utm_campaign=jetbrains-asset-preview) |
| `.gif` | ✅ First frame | [gif-to-webp](https://miconvert.com/en/gif-to-webp?utm_source=jetbrains&utm_medium=readme&utm_campaign=jetbrains-asset-preview) |
| HEX Colors | ✅ Color swatch | — |
| Base64 Images | ✅ Decoded preview | — |

---

## 🚀 Installation

### From JetBrains Marketplace
1. Open your JetBrains IDE → **Settings** → **Plugins** → **Marketplace**
2. Search for **"MiConvert Asset Preview"**
3. Click **Install** → Restart IDE

### From Source
```bash
git clone https://github.com/huuhuybn/MiConvert-Asset-Preview.git
cd MiConvert-Asset-Preview
./gradlew buildPlugin
# Plugin ZIP: build/distributions/miconvert-asset-preview-1.0.0.zip
```

---

## 🏗️ Architecture

```
src/main/kotlin/com/miconvert/assetpreview/
├── AssetDetector.kt                    # Regex detection: paths, Base64, HEX
├── ImagePreviewGenerator.kt            # Two-phase image loading + thumbnails
├── HtmlTooltipBuilder.kt               # Swing-compatible HTML popups
├── MiConvertUrlHelper.kt               # Extension → miconvert.com URL mapping
└── AssetPreviewDocumentationProvider.kt # Main DocumentationProvider entry point
```

---

## 🔗 MiConvert Ecosystem

This plugin is part of the **MiConvert** family of developer tools:

| Product | Description | Link |
|---|---|---|
| 🌐 **MiConvert Web** | Free online file converter | [miconvert.com](https://miconvert.com?utm_source=jetbrains&utm_medium=readme&utm_campaign=jetbrains-asset-preview) |
| 🖼️ **Image Converters** | PNG, JPG, WebP, HEIC, SVG, GIF | [Image Tools](https://miconvert.com/en/image-converters?utm_source=jetbrains&utm_medium=readme&utm_campaign=jetbrains-asset-preview) |
| 🎬 **Video Converters** | MP4, MOV, AVI, MKV, WebM | [Video Tools](https://miconvert.com/en/video-converters?utm_source=jetbrains&utm_medium=readme&utm_campaign=jetbrains-asset-preview) |
| 📄 **PDF Tools** | Merge, compress, convert | [PDF Tools](https://miconvert.com/en/pdf-tools?utm_source=jetbrains&utm_medium=readme&utm_campaign=jetbrains-asset-preview) |
| 🧩 **Browser Extensions** | Quick convert from toolbar | Chrome, Firefox, Edge, Opera |
| 🖥️ **Desktop App** | Bulk offline conversion | Electron + Sharp |
| **🔌 IDE Plugin** | **This project!** | JetBrains Marketplace |

---

## 📄 License

MIT License — see [LICENSE](LICENSE) for details.

---

<p align="center">
  Made with ❤️ by <a href="https://miconvert.com?utm_source=jetbrains&utm_medium=readme&utm_campaign=jetbrains-asset-preview">MiConvert</a>
</p>
