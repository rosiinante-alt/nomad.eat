# nomad.eat: Complete OCR & Menu Scanning Flow

## Overview

The app transforms a camera frame into a fully decoded, visually anchored menu in one orchestrated pipeline:

```
JPEG (camera/gallery)
  ↓ [downscale to 1600px max]
  ↓ [ML Kit OCR: best of 4 scripts]
  ↓ [Firebase AI or on-device fallback]
  ↓ [Visual anchoring: match names → OCR lines]
  ↓ [Color sampling from photo pixels]
  ↓ [MenuDef JSON + photo storage]
  → Frontend renders overlay + order UI
```

**Key principle**: Coordinates come from OCR line boxes only. The AI never guesses `x,y` positions; dishes without an OCR match are dropped (filtering hallucinations).

---

## 1. Frontend Initiation

### File
- `lovable-ui/src/nomayd/Extras.tsx` (ScanScreen, lines ~180–210)

### Flow

User taps camera or gallery upload. ScanScreen captures the frame and calls the native bridge:

```typescript
const hook = window.__nomadDecode;
const result = await hook({ kind: "camera" | "gallery", dataUrl: string | null });
// Returns scan ID ("scan-MMDD-HHmmss")
```

This hook is a bridge to the native `Nomad.scan()` method via the WebView.

### Web-Shim Mediation

**File**: `app/src/main/assets/web-shim.js` (lines 221–251)

The shim translates the frontend's simple `__nomadDecode` call into native interop:

1. Converts blob/dataUrl to base64
2. Calls `window.Nomad.scan(base64, kind)` on the native thread
3. Receives acknowledgment `{id, pending: true}`
4. Waits for `"scan-result"` event from native (with 460s timeout)
5. Registers the MenuDef and returns scan ID

```javascript
window.__nomadDecode = async ({ kind, dataUrl }) => {
  // Convert to base64
  const blob = await (await fetch(dataUrl)).blob();
  const base64 = await blobToBase64(blob);
  
  // Call native scan; returns {id, pending: true}
  const ack = JSON.parse(call("scan", base64, kind || "camera") || "{}");
  
  // Wait for "scan-result" event
  const res = await new Promise((resolve, reject) => {
    const timer = setTimeout(() => { 
      reject(new Error("That scan took too long…")); 
    }, 460000);
    pendingScans.set(ack.id, { resolve, reject });
  });
  
  // Register and return ID
  window.__nomadRegisterMenu(res.menu);
  return res.menu.id;
};
```

---

## 2. Native Bridge Layer

### File
- `app/src/main/java/eat/nomad/app/web/NomadBridge.kt` (lines 100–126)

### Entry Point

```kotlin
@JavascriptInterface
fun scan(dataUrl: String, kind: String): String {
  val id = "scan-${System.nanoTime()}"
  val base64 = dataUrl.substringAfter("base64,", dataUrl)
  
  Graph.appScope.launch {
    val payload = try {
      val bytes = android.util.Base64.decode(base64, android.util.Base64.DEFAULT)
      val result = withTimeout(SCAN_TIMEOUT_MS) { 
        pipeline.scan(bytes)  // 420s timeout
      }
      json.encodeToString(result)
    } catch (e: ScanException) {
      json.encodeToString(ScanPipeline.ScanError(ok = false, error = e.message))
    } catch (e: Exception) {
      json.encodeToString(ScanPipeline.ScanError(ok = false, error = scanErrorMessage(e)))
    }
    
    // Push result back to JavaScript
    push("scan-result", "\"id\":\"$id\",\"result\":$payload")
  }
  
  return """{"id":"$id","pending":true}"""
}
```

The bridge is **non-blocking**: the method returns immediately with an ID; the scan runs asynchronously and pushes results via `nomadEvent`.

---

## 3. Main Pipeline Orchestrator

### File
- `app/src/main/java/eat/nomad/app/web/ScanPipeline.kt` (612 lines)

### Entry: `scan(jpegBytes: ByteArray): ScanOk`

```kotlin
suspend fun scan(jpegBytes: ByteArray): ScanOk {
  val id = "scan-" + SimpleDateFormat("MMdd-HHmmss", Locale.US).format(Date())
  val dir = File(context.filesDir, "scans").apply { mkdirs() }
  
  // 1. Decode and downscale to max 1600px
  val bitmap = decodeDownscaled(jpegBytes, MAX_DIMENSION)
    ?: throw ScanException("That photo could not be read — try again.")
  File(dir, "$id.jpg").outputStream().use { bitmap.compress(...) }
  
  // 2. OCR: best of 4 script recognizers
  val ocr = bestOcr(bitmap)
  if (ocr.text.length < 8 || ocr.lines.size < 3) {
    throw ScanException("No menu text found — hold the phone steady...")
  }
  
  // 3. Build PageLine structure for decoder
  val page = MenuPage(
    ocr.lines.map { line → 
      PageLine(
        text = line.text,
        box = PixelBox(line.box.left, ...),
        words = line.words.map { ... }
      )
    }
  )
  
  // 4. Decode: cloud preferred, on-device fallback
  val answer = decodeMenu(ocr, page)
  val decoded: DecodedMenu = answer.menu
  
  // 5. Visual anchoring + color sampling
  val anchorer = MenuAnchorer()
  val dishList = mutableListOf<Dish>()
  
  for ((index, dish) in decoded.dishes.withIndex()) {
    if (dish.confidence < 0.5) continue  // Filter low-confidence
    
    // Find OCR lines matching this dish name
    val hits = answer.lineIndex?.getOrNull(index)?.let { listOf(it) }
      ?: anchorer.match(dish.localName, ocr, taken) ?: continue
    hits.forEach { taken += it }
    
    // Union of matched OCR boxes
    val union = unionRect(hits.map { ocr.lines[it].box })
    
    // Sample colors from photo pixels at that location
    dishList += Dish(
      id = "d$index",
      page = 0,
      localName = dish.localName,
      englishName = dish.englishName,
      romanized = dish.romanized.ifBlank { dish.localName },
      priceText = dish.priceText,
      box = pixelBox(union, bitmap.width, bitmap.height),  // Pixel coords
      confidence = dish.confidence,
      allergens = dish.allergens.mapNotNull(::normalizeAllergen),
      dietaryTags = dish.dietaryTags.map { it.lowercase().replace(' ', '_') },
      spiceLevel = spiceInt(dish.spiceLevel),
      variants = dish.variants.mapIndexed { vi, v → ... },
      visual = anchoredVisual(anchorer.sampleStyle(bitmap, union))  // Sampled colors
    )
  }
  
  // 6. Section headings (non-orderable)
  for (section in decoded.sections) {
    val hits = anchorer.match(section.localName, ocr, sectionTaken) ?: continue
    // ... similar to dishes
  }
  
  // 7. Sample paper background color
  val paper = anchoredVisual(ColorSampler.sample(bitmap, Rect(0, 0, w, h)))
  
  // 8. Assemble final MenuDef
  val menu = MenuDef(
    id = id,
    name = menuName(decoded, page),
    place = "",
    cuisine = "",
    lang = normalizeLang(decoded.menuLanguage),
    langPair = "${LANG_NATIVE[lang] ?: lang.uppercase()} → EN",
    image = "/scans/$id.jpg",
    w = bitmap.width,
    h = bitmap.height,
    pages = listOf(Page("Menu", 0, h)),
    dishes = dishList,
    identity = "bodega",
    overlay = "english",
    note = "Scanned on device",
    visual = paper
  )
  
  // 9. Persist for journal
  val manifest = readManifest(dir) + ManifestEntry(id, System.currentTimeMillis(), menu)
  File(dir, "manifest.json").writeText(json.encodeToString(manifest.takeLast(24)))
  
  return ScanOk(ok = true, menu = menu, source = if (answer.source == AiSource.ON_DEVICE) "ON_DEVICE" else "IN_CLOUD")
}
```

---

## 4. OCR: Multi-Script Recognition

### File
- `app/src/main/java/eat/nomad/app/ocr/MenuTextRecognizer.kt`

### Strategy: `bestOcr(bitmap: Bitmap): OcrResult`

**Lines 397–429** in ScanPipeline.kt

```kotlin
private suspend fun bestOcr(bitmap: Bitmap): OcrResult {
  // Try Latin first (fastest)
  val latin = runCatching { 
    Graph.ocr.recognizeDetailed(bitmap, "en") 
  }.getOrNull()
  
  if (latin != null && latinReadsThePage(latin, bitmap)) {
    return latin.copy(script = "en")
  }
  
  // If Latin doesn't cover the page, run all 4 scripts
  val runs = listOf("ja", "zh", "ko").map { script →
    runCatching { script to Graph.ocr.recognizeDetailed(bitmap, script) }
      .getOrNull()
  }.filterNotNull().toMutableList()
  
  if (latin != null) runs += "en" to latin
  if (runs.isEmpty()) throw ScanException("The text recognizer is not ready…")
  
  // Score by: (1) script markers present in text, (2) text volume
  val scored = runs.map { (script, result) →
    val visible = scriptOf(result.text)  // Detect script from Unicode ranges
    val bonus = when {
      visible == script → 10_000
      script == "en" && visible == "en" → 10_000
      else → 0
    }
    Triple(script, result, result.text.length + bonus)
  }
  
  val best = scored.maxByOrNull { it.third }!!
  return best.second.copy(script = best.first)
}
```

**Script detection** (lines 410–416):
- Hangul (U+AC00–U+D7AF) → Korean
- Kana (U+3040–U+30FF) → Japanese
- Hanzi (U+4E00–U+9FFF) → Chinese
- ASCII letters → English

**Ink coverage check** (lines 441–450):
Verifies the script's recognizer covered the whole page by measuring unread dark pixels on a coarse grid (every 3rd pixel). If >20% unread, other scripts run too.

**Output**: `OcrResult` with:
- `text: String` (all recognized text concatenated)
- `lines: List<OcrLine>` (each line has text + box + words)
- `script: String` (detected script)

---

## 5. AI Decode: Cloud with On-Device Fallback

### File
- `app/src/main/java/eat/nomad/app/ai/MenuDecoder.kt` (cloud)
- `app/src/main/java/eat/nomad/app/ai/LocalMenuDecoder.kt` (on-device)

### Decision Logic: `decodeMenu(ocr: OcrResult, page: MenuPage): Decoded`

**Lines 265–317** in ScanPipeline.kt

```kotlin
private suspend fun decodeMenu(ocr: OcrResult, page: MenuPage): Decoded {
  // Skip if cloud is blocked (5-min retry backoff after App Check failures)
  if (System.currentTimeMillis() > cloudBlockedUntil) {
    var answer = runCatching { 
      Graph.menuDecoder.decode(ocr.text, promptHint(ocr.script))
    }
    
    // If App Check token expires between scans, refresh and retry once
    val firstError = answer.exceptionOrNull()
    if (answer.isFailure && isCloudBlocked(firstError)) {
      refreshAppCheckToken()
      answer = runCatching { 
        Graph.menuDecoder.decode(ocr.text, promptHint(ocr.script)) 
      }
    }
    
    // Success: return cloud result
    answer.getOrNull()?.let { hit →
      return Decoded(
        hit.value,
        hit.source,
        null,
        List(hit.value.dishes.size) { "dish" }  // Cloud keeps dishes separate
      )
    }
    
    // Check if cloud is blocked (persist for 5 minutes)
    val error = answer.exceptionOrNull() ?: firstError
    if (error != null && isCloudBlocked(error)) {
      cloudBlockedUntil = System.currentTimeMillis() + 5 * 60_000L
      Log.w("NomadScan", "Cloud blocked (App Check/quota) — using on-device")
    }
  }
  
  // On-device fallback: same output shape as cloud
  val local = LocalMenuDecoder(Graph.phraseTranslator).decode(page)
  return Decoded(local.menu, AiSource.ON_DEVICE, local.lineIndex, local.kinds)
}
```

### Cloud Errors (lines 348–352)

Blocks the cloud if error contains: `"app check"`, `"401"`, `"403"`, `"permission denied"`, `"quota"`.

Does **not** block if: network error, timeout, or model unavailable (can retry next scan).

### Cloud Decode

**MenuDecoder.kt**: Routes OCR text to Firebase Gemini Nano (HybridAi).

Returns: `DecodedMenu` with:
```kotlin
data class DecodedMenu(
  val restaurantName: String,
  val restaurantContext: String,  // Place description
  val menuLanguage: String,       // ISO 639-1 (e.g., "ja", "zh")
  val dishes: List<DecodedDish>,
  val sections: List<MenuSection>
)

data class DecodedDish(
  val localName: String,
  val englishName: String,
  val romanized: String,
  val priceText: String,
  val confidence: Double,         // 0.0–1.0
  val allergens: List<String>,
  val dietaryTags: List<String>,
  val spiceLevel: String,
  val variants: List<DishVariant>
)

data class DishVariant(
  val localLabel: String,
  val englishLabel: String,
  val romanized: String,
  val priceText: String
)
```

### On-Device Decode

**LocalMenuDecoder.kt** (1147 lines):

Runs ML Kit Translate on OCR text, parses structure from heuristics:
- Detects headings by: indentation, font size transitions, common heading patterns
- Extracts prices from rightmost numbers
- Parses variants from sub-items
- **Returns the same `DecodedMenu` shape**, plus:
  - `lineIndex: List<Int>` — which OCR line each dish came from (for direct anchoring)
  - `kinds: List<String>` — `"dish"` or `"heading"` for each item

---

## 6. Visual Anchoring

### File
- `app/src/main/java/eat/nomad/app/visual/DishAnchors.kt` (MenuAnchorer class)
- `app/src/main/java/eat/nomad/app/visual/ColorSampler.kt` (color extraction)

### Matching & Positioning: `MenuAnchorer.match(dishName: String, ocr: OcrResult, taken: Set<Int>): List<Int>?`

Finds OCR lines matching the decoded dish name:

1. **Fuzzy matching**: distance-based string similarity (handles OCR errors)
2. **Multi-line dishes**: if no single line matches, tries pairs of consecutive lines
3. **Taken tracking**: marks lines as used so each OCR line maps to one dish only
4. **Fallback for cloud**: cloud decode already knows line indices, so direct lookup works

Returns: list of OCR line indices for this dish, or `null` if no match.

### Color Sampling: `ColorSampler.sample(bitmap: Bitmap, rect: Rect): StyleProfile`

Extracts colors from the photo region behind the dish:

```kotlin
data class StyleProfile(
  val background: Int,  // ARGB of paper color
  val ink: Int          // ARGB of text color (darkest pixels in region)
)
```

Converted to hex strings in ScanPipeline:
```kotlin
private fun anchoredVisual(style: StyleProfile?): Visual? =
  style?.let { Visual(hex(it.background), hex(it.ink)) }

private fun hex(argb: Int): String = String.format("#%06x", 0xFFFFFF and argb)
```

---

## 7. Final MenuDef JSON Structure

### File
- `lovable-ui/src/nomayd/data.ts` (TypeScript definitions)

### ScanPipeline.MenuDef (Kotlin)

```kotlin
@Serializable
data class MenuDef(
  val id: String,                    // "scan-1130-123456"
  val name: String,                  // Restaurant name
  val place: String,
  val cuisine: String,
  val lang: String,                  // ISO 639-1: "ja", "zh", "ko", "en"
  val langPair: String,              // "日本語 → EN"
  val image: String,                 // "/scans/{id}.jpg"
  val w: Int,                        // Photo width
  val h: Int,                        // Photo height
  val pages: List<Page>,             // [Page("Menu", 0, h)]
  val dishes: List<Dish>,
  val identity: String = "bodega",   // UI style hint
  val overlay: String = "english",   // Translation target
  val note: String,                  // "Scanned on device"
  val visual: Visual? = null         // Paper color
)

data class Dish(
  val id: String,                    // "d0", "d1", ...
  val page: Int,
  val localName: String,             // 刺身盛合わせ
  val englishName: String,           // "Sashimi Assortment"
  val romanized: String,             // "Sashimi Moriawaase" (for pronunciation)
  val priceText: String,             // "¥2,800"
  val box: Box,                      // Pixel coords from OCR
  val kind: String? = null,          // "dish" or "heading"
  val confidence: Double = 1.0,
  val allergens: List<String>,       // ["fish", "shellfish"]
  val dietaryTags: List<String>,     // ["vegan", "gluten_free"]
  val spiceLevel: Int = 0,           // 0=none, 1=medium, 2=hot, 3=very_hot
  val variants: List<Variant>,
  val visual: Visual? = null         // Sampled colors behind dish
)

data class Box(val x: Int, val y: Int, val w: Int, val h: Int)
data class Visual(val bg: String, val fg: String)  // Hex colors

data class Variant(
  val id: String,                    // "d0v0", "d0v1"
  val label: String,                 // "Medium" (English)
  val localLabel: String,             // "中盛"
  val localName: String,              // Full local name with variant
  val romanized: String,
  val englishName: String,           // Full English with variant
  val priceText: String
)
```

---

## 8. Frontend Registration & Display

### File
- `lovable-ui/src/routes/index.tsx` (MenuScreen component)
- `lovable-ui/src/nomayd/data.ts` (DecodedDish, cartKey utilities)

### Bridge Callback: `window.__nomadRegisterMenu(menu: MenuDef)`

Called by the web-shim after scan completes:

```typescript
// From web-shim.js line 249
if (!window.__nomadRegisterMenu || registered.has(res.menu.id)) return res.menu.id;
registered.add(res.menu.id);
window.__nomadRegisterMenu(res.menu);
return res.menu.id;
```

Triggers Lovable state update:
```typescript
<ScanScreen
  onScanned={(id) => {
    setMenuId(id);              // Open this menu
    setPage(0);
    setSelected([]);             // Clear cart
    saveMeta(id, { opened: Date.now() });
    setScreen("menu");
  }}
/>
```

### Menu Display: Overlay Rendering

**MenuScreen component** (lines 213–340 in index.tsx):

```typescript
function MenuScreen(p: { 
  menu: MenuDef; 
  page: number; 
  selected: string[];
  // ...
}) {
  return (
    <div style={{ backgroundImage: `url(${menu.image})` }}>
      {/* Background: original menu photo */}
      
      {menu.dishes.map((dish, index) => (
        <OverlayPill
          key={dish.id}
          menu={menu}
          dish={dish}
          visual={dish.visual}
          y0={dish.box.y}
          cropH={dish.box.h}
          on={selected.includes(dish.id)}
          onClick={() => toggle(dish)}
          index={index}
        />
      ))}
      {/* Pills positioned at dish.box coords with sampled colors */}
    </div>
  );
}
```

**OverlayPill** (lines 400–430):
- Positioned absolutely at `(dish.box.x, dish.box.y)`
- Sized to `(dish.box.w, dish.box.h)`
- Styled with `visual.bg` (background) and `visual.fg` (text)
- Shows `localName` with `englishName` beneath
- Tap to add to cart (uses `cartKey(id, variantId?)` for indexing)

### Cart Management

**cartKey utility** (data.ts, line 39):
```typescript
export const cartKey = (dishId: string, variantId?: string) => 
  variantId ? `${dishId}|${variantId}` : dishId;
```

Variants are ordered separately:
```typescript
const k = v ? cartKey(d.id, v.id) : d.id;  // "d0|d0v1" or "d0"
setQty(k, qty);  // Track quantity by [dish][variant]
```

---

## 9. Persistence & Journal

### Manifest Storage

**Lines 244–246** in ScanPipeline.kt:

```kotlin
val manifest = readManifest(dir) + ManifestEntry(id, System.currentTimeMillis(), menu)
File(dir, "manifest.json").writeText(json.encodeToString(manifest.takeLast(24)))
```

Keeps last 24 scanned menus. Each entry:
```kotlin
data class ManifestEntry(
  val id: String,
  val savedAt: Long,
  val def: MenuDef
)
```

**Boot-time restore** (lines 251–255):
```kotlin
fun savedMenus(): List<MenuDef> =
  readManifest(File(context.filesDir, "scans"))
    .filter { File(context.filesDir, "scans/${it.id}.jpg").exists() }
    .map { it.def }
```

The web-shim calls `savedMenus()` on page load and re-registers them (lines 255–263):

```javascript
function restoreScanned() {
  let list = [];
  try { list = JSON.parse(call("savedMenus") || "[]"); } catch (e) {}
  for (const def of list) {
    if (!def || !def.id || registered.has(def.id)) continue;
    registered.add(def.id);
    try { window.__nomadRegisterMenu(def); } catch (e) {}
  }
}

window.addEventListener("nomad:menus-ready", restoreScanned);
```

---

## 10. Error Handling & User Messaging

### Error Classes

**ScanException** (line 612 in ScanPipeline.kt): Thrown with user-readable message.

**ScanError response** (lines 114–115):
```kotlin
@Serializable
data class ScanError(val ok: Boolean, val error: String)
```

### Common Errors

| Error | Cause | Recovery |
|-------|-------|----------|
| "No menu text found" | OCR found <8 chars or <3 lines | Try steadier, closer shot |
| "That photo could not be read" | JPEG decode fails | Try different photo |
| "Found text but no dishes" | No OCR line matched decoded dishes | Try straighter angle |
| "Cloud AI blocked" | App Check, auth, or quota | Falls back to on-device (5-min retry) |
| "Text recognizer not ready" | ML Kit OCR not initialized | Wait and retry |
| *Cloud timeout* | Network issue (not "blocked") | Falls back to on-device immediately |
| "That scan took too long" | Scan exceeds 420s timeout | Unlikely; indicates system under load |

### Confidence Filtering

**Line 168** in ScanPipeline.kt:
```kotlin
if (dish.confidence < MIN_CONFIDENCE) continue  // 0.5 threshold
```

Low-confidence dishes are dropped; prevents hallucinated items.

### Connection Status Hook

**web-shim.js, line 216–219**:

```javascript
function pushConnection(source) {
  if (!window.__nomadSetConnection) return;
  window.__nomadSetConnection(
    source === "IN_CLOUD" ? { mode: "cloud" } : { mode: "on-device" }
  );
}
```

Updates top badge (connection.ts) showing which decoder was used.

---

## 11. Data Flow Diagram

```
┌─────────────────────────────────────────────────────────────────┐
│ Frontend (Lovable React)                                         │
│                                                                   │
│  ScanScreen ──(camera/gallery)──→ __nomadDecode()               │
│                                           ↓ (web-shim.js)       │
└─────────────────────────────────────────────────────────────────┘
                                      ↓
                        ┌────────────────────────────┐
                        │ NomadBridge.scan()         │
                        │ (Android Native Bridge)    │
                        └────────────────────────────┘
                                      ↓
        ┌──────────────────────────────────────────────────────┐
        │ ScanPipeline.scan(jpegBytes)                         │
        │                                                       │
        │  1. Downscale JPEG → Bitmap (1600px max)             │
        │  2. ML Kit OCR (4 scripts) → OcrResult               │
        │     - Text, lines (box + words), script detected     │
        │  3. Build PageLine structure                         │
        │  4. decodeMenu() ──→ Cloud (Gemini Nano) or          │
        │                      LocalMenuDecoder                │
        │     Returns: DecodedMenu + source                    │
        │  5. MenuAnchorer.match() → OCR line indices          │
        │  6. ColorSampler.sample() → Sampled colors           │
        │  7. Assemble Dish[] with boxes, colors, allergens    │
        │  8. Build MenuDef JSON                               │
        │  9. Store photo + manifest                           │
        │ 10. Return ScanOk(menu, source)                      │
        └──────────────────────────────────────────────────────┘
                                      ↓
        ┌──────────────────────────────────────────────────────┐
        │ NomadBridge.push("scan-result", ...)                 │
        │ → push event back to JavaScript                      │
        └──────────────────────────────────────────────────────┘
                                      ↓
        ┌──────────────────────────────────────────────────────┐
        │ web-shim.js event router                             │
        │ window.nomadEvent({t:"scan-result", ...})            │
        │ → resolves pending promise                           │
        │ → calls __nomadRegisterMenu(MenuDef)                 │
        │ → returns scan ID to ScanScreen                      │
        └──────────────────────────────────────────────────────┘
                                      ↓
        ┌──────────────────────────────────────────────────────┐
        │ React State Update                                    │
        │ setMenuId(id)                                         │
        │ setScreen("menu")                                     │
        │ → MenuScreen renders                                 │
        └──────────────────────────────────────────────────────┘
                                      ↓
        ┌──────────────────────────────────────────────────────┐
        │ MenuScreen                                            │
        │                                                       │
        │  - Background: menu photo (image URL)               │
        │  - For each dish:                                   │
        │    - OverlayPill at (box.x, box.y)                  │
        │    - Styled with visual.bg + visual.fg              │
        │    - Shows localName + englishName                  │
        │    - Tap → add variant to cart                      │
        │                                                       │
        │  - Cart indexed by cartKey(dishId, variantId?)      │
        │  - Quantities tracked per dish/variant              │
        └──────────────────────────────────────────────────────┘
```

---

## 12. Key Design Decisions

### 1. **Coordinates from OCR Only**
- **Why**: AI models hallucinate positions; OCR boxes are grounded in real pixels.
- **Trade-off**: Dishes without OCR matches are dropped (feature, not bug — filters hallucinations).

### 2. **Colors Sampled, Not Requested**
- **Why**: AI tokens are expensive; sampling pixels is free and accurate.
- **Implementation**: For each matched OCR line region, extract background and ink colors.

### 3. **Cloud-First, On-Device Fallback**
- **Cloud**: Gemini Nano (structured output, faster, better for multi-script/cultural context)
- **On-Device**: ML Kit Translate + heuristic parsing (works offline, no App Check required)
- **Blocking**: 5-minute retry after App Check/auth/quota failures (not network errors).

### 4. **Multi-Script Recognition**
- **Latin first** (fastest); if doesn't cover the page, run all 4 (Japanese, Chinese, Korean, English).
- **Scoring**: Prioritize recognizer whose script markers appear in result text.

### 5. **Manifest Persistence**
- **Goal**: Restore dining journal across app restarts without re-scanning.
- **Limit**: Last 24 scans to avoid bloat; expired if photo deleted.

### 6. **Variant Handling**
- **Storage**: Variants in DecodedDish, indexed separately in cart (d0|d0v1 means dish 0, variant 0).
- **Naming**: Constructed language-sensitively (Japanese: "名前サイズ", Chinese: "名前（サイズ）").

---

## 13. File References Summary

| Component | File |
|-----------|------|
| **Frontend UI** | `lovable-ui/src/routes/index.tsx` (MenuScreen, DishList, OverlayPill) |
| **Frontend Data** | `lovable-ui/src/nomayd/data.ts` (DecodedDish, MenuDef, cartKey) |
| **Frontend ScanScreen** | `lovable-ui/src/nomayd/Extras.tsx` (camera/gallery capture) |
| **Connection Badge** | `lovable-ui/src/nomayd/connection.ts` (cloud/on-device mode) |
| **Web Shim (Bridge)** | `app/src/main/assets/web-shim.js` (native interop, event router) |
| **Native Bridge** | `app/src/main/java/eat/nomad/app/web/NomadBridge.kt` (scan entry point) |
| **Main Pipeline** | `app/src/main/java/eat/nomad/app/web/ScanPipeline.kt` (612 lines, full orchestration) |
| **OCR** | `app/src/main/java/eat/nomad/app/ocr/MenuTextRecognizer.kt` (ML Kit integration) |
| **Cloud Decode** | `app/src/main/java/eat/nomad/app/ai/MenuDecoder.kt` (Gemini Nano via HybridAi) |
| **On-Device Decode** | `app/src/main/java/eat/nomad/app/ai/LocalMenuDecoder.kt` (1147 lines, fallback) |
| **Visual Anchoring** | `app/src/main/java/eat/nomad/app/visual/DishAnchors.kt` (name→line matching) |
| **Color Sampling** | `app/src/main/java/eat/nomad/app/visual/ColorSampler.kt` (pixel extraction) |
| **Activity/WebView** | `app/src/main/java/eat/nomad/app/MainActivity.kt` (WebView setup, permissions) |

---

## 14. Constants & Thresholds

| Constant | Value | Purpose |
|----------|-------|---------|
| `MAX_DIMENSION` | 1600px | Downscale limit for OCR |
| `MIN_CONFIDENCE` | 0.5 | Minimum dish confidence to keep |
| `SCAN_TIMEOUT_MS` | 420,000ms (7 min) | Bridge call timeout |
| `CLOUD_RETRY_MS` | 300,000ms (5 min) | Backoff after App Check block |
| `UNREAD_INK_LIMIT` | 0.2 (20%) | Max unread pixels before multi-script |
| `INK_LIMIT` | 140 (luma) | Threshold for dark pixels (ink) |
| `INK_STEP` | 3 | Grid sampling (every 3rd pixel) |
| `TITLE_BAND` | 0.18 (18%) | Top band for menu name extraction |
| `MAX_SAVED` | 24 | Manifest entries kept |

