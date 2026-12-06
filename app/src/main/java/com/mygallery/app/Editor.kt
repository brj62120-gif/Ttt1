@file:OptIn(ExperimentalMaterial3Api::class)

package com.mygallery.app

import android.graphics.Bitmap
import android.graphics.Canvas as ACanvas
import android.graphics.ColorMatrix as AColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.ImageDecoder
import android.graphics.Matrix as AMatrix
import android.graphics.Paint
import android.graphics.Path as APath
import android.graphics.RectF
import android.widget.Toast
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.Brush
import androidx.compose.material.icons.filled.Crop
import androidx.compose.material.icons.filled.EmojiEmotions
import androidx.compose.material.icons.filled.Flip
import androidx.compose.material.icons.filled.RotateRight
import androidx.compose.material.icons.filled.TextFields
import androidx.compose.material.icons.filled.Undo
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.max

// সব annotation-এর অবস্থান "base" ছবির normalized (0..1) কোঅর্ডিনেটে থাকে।
// তাই crop / rotate / flip বদলালেও আঁকা, লেখা আর স্টিকার মুছে যায় না।
private class StrokeData(val color: Int, var width: Float) {
    val pts = mutableStateListOf<Offset>()
}

private class TextData(val text: String, val color: Int, var size: Float) {
    var pos by mutableStateOf(Offset(0.5f, 0.5f))
}

private class StickerData(val glyph: String, val color: Int, var size: Float) {
    var pos by mutableStateOf(Offset(0.5f, 0.5f))
}

private val FILTERS: List<Pair<String, FloatArray>> = listOf(
    "Original" to floatArrayOf(1f, 0f, 0f, 0f, 0f, 0f, 1f, 0f, 0f, 0f, 0f, 0f, 1f, 0f, 0f, 0f, 0f, 0f, 1f, 0f),
    "Warm" to floatArrayOf(1.1f, 0f, 0f, 0f, 10f, 0f, 1f, 0f, 0f, 0f, 0f, 0f, 0.85f, 0f, 0f, 0f, 0f, 0f, 1f, 0f),
    "Cool" to floatArrayOf(0.9f, 0f, 0f, 0f, 0f, 0f, 1f, 0f, 0f, 0f, 0f, 0f, 1.15f, 0f, 10f, 0f, 0f, 0f, 1f, 0f),
    "Mono" to floatArrayOf(0.33f, 0.59f, 0.11f, 0f, 0f, 0.33f, 0.59f, 0.11f, 0f, 0f, 0.33f, 0.59f, 0.11f, 0f, 0f, 0f, 0f, 0f, 1f, 0f),
    "Sepia" to floatArrayOf(0.393f, 0.769f, 0.189f, 0f, 0f, 0.349f, 0.686f, 0.168f, 0f, 0f, 0.272f, 0.534f, 0.131f, 0f, 0f, 0f, 0f, 0f, 1f, 0f),
    "Vivid" to floatArrayOf(1.3f, -0.15f, -0.15f, 0f, 0f, -0.15f, 1.3f, -0.15f, 0f, 0f, -0.15f, -0.15f, 1.3f, 0f, 0f, 0f, 0f, 0f, 1f, 0f),
    "Fade" to floatArrayOf(0.85f, 0f, 0f, 0f, 30f, 0f, 0.85f, 0f, 0f, 30f, 0f, 0f, 0.85f, 0f, 30f, 0f, 0f, 0f, 1f, 0f),
    "Negative" to floatArrayOf(-1f, 0f, 0f, 0f, 255f, 0f, -1f, 0f, 0f, 255f, 0f, 0f, -1f, 0f, 255f, 0f, 0f, 0f, 1f, 0f),
)

private val ASPECTS: List<Pair<String, Float?>> = listOf(
    "Free" to null, "1:1" to 1f, "4:3" to 4f / 3f, "3:4" to 3f / 4f, "16:9" to 16f / 9f, "9:16" to 9f / 16f,
)

private val STICKERS = listOf(
    "😀", "😍", "😎", "🔥", "❤️", "⭐", "🎉", "👍", "🌈", "💯", "🌸", "👑",
    "shape:circle", "shape:square", "shape:triangle", "shape:heart", "shape:star", "shape:arrow",
)

private fun stickerLabel(g: String): String = when (g) {
    "shape:circle" -> "○"
    "shape:square" -> "□"
    "shape:triangle" -> "△"
    "shape:heart" -> "♡"
    "shape:star" -> "☆"
    "shape:arrow" -> "→"
    else -> g
}

val PALETTE = listOf(
    Color.Red, Color(0xFFFF9800), Color.Yellow, Color(0xFF4CAF50), Color(0xFF2196F3), Color(0xFF9C27B0), Color.White, Color.Black,
)

private fun buildMatrix(filter: Int, bright: Float, contrast: Float, sat: Float): AColorMatrix {
    val cm = AColorMatrix()
    cm.setSaturation(sat)
    val t = 128f * (1f - contrast) + bright * 80f
    cm.postConcat(
        AColorMatrix(
            floatArrayOf(
                contrast, 0f, 0f, 0f, t,
                0f, contrast, 0f, 0f, t,
                0f, 0f, contrast, 0f, t,
                0f, 0f, 0f, 1f, 0f,
            ),
        ),
    )
    cm.postConcat(AColorMatrix(FILTERS[filter].second))
    return cm
}

private fun cropRect(b: Bitmap, aspect: Float?): RectF {
    val w = b.width.toFloat()
    val h = b.height.toFloat()
    if (aspect == null) return RectF(0f, 0f, w, h)
    return if (w / h > aspect) {
        val nw = h * aspect
        RectF((w - nw) / 2f, 0f, (w + nw) / 2f, h)
    } else {
        val nh = w / aspect
        RectF(0f, (h - nh) / 2f, w, (h + nh) / 2f)
    }
}

private fun drawSticker(c: ACanvas, st: StickerData, cx: Float, cy: Float, size: Float) {
    if (!st.glyph.startsWith("shape:")) {
        val tp = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textAlign = Paint.Align.CENTER
            textSize = size
        }
        c.drawText(st.glyph, cx, cy + size * 0.35f, tp)
        return
    }
    val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = size * 0.08f
        color = st.color
        strokeJoin = Paint.Join.ROUND
        strokeCap = Paint.Cap.ROUND
    }
    val r = size / 2f
    when (st.glyph.removePrefix("shape:")) {
        "circle" -> c.drawCircle(cx, cy, r, p)
        "square" -> c.drawRect(cx - r, cy - r, cx + r, cy + r, p)
        "triangle" -> {
            val pa = APath()
            pa.moveTo(cx, cy - r)
            pa.lineTo(cx + r, cy + r)
            pa.lineTo(cx - r, cy + r)
            pa.close()
            c.drawPath(pa, p)
        }
        "heart" -> {
            val pa = APath()
            pa.moveTo(cx, cy + r * 0.8f)
            pa.cubicTo(cx - r * 1.4f, cy - r * 0.1f, cx - r * 0.7f, cy - r * 1.0f, cx, cy - r * 0.4f)
            pa.cubicTo(cx + r * 0.7f, cy - r * 1.0f, cx + r * 1.4f, cy - r * 0.1f, cx, cy + r * 0.8f)
            pa.close()
            c.drawPath(pa, p)
        }
        "star" -> {
            val pa = APath()
            for (i in 0 until 10) {
                val ang = Math.PI / 5 * i - Math.PI / 2
                val rr = if (i % 2 == 0) r else r * 0.45f
                val x = cx + (rr * Math.cos(ang)).toFloat()
                val y = cy + (rr * Math.sin(ang)).toFloat()
                if (i == 0) pa.moveTo(x, y) else pa.lineTo(x, y)
            }
            pa.close()
            c.drawPath(pa, p)
        }
        "arrow" -> {
            c.drawLine(cx - r, cy, cx + r, cy, p)
            c.drawLine(cx + r, cy, cx + r * 0.3f, cy - r * 0.5f, p)
            c.drawLine(cx + r, cy, cx + r * 0.3f, cy + r * 0.5f, p)
        }
    }
}

private fun renderEdits(
    c: ACanvas,
    base: Bitmap,
    crop: RectF,
    w: Float,
    h: Float,
    cm: AColorMatrix,
    strokes: List<StrokeData>,
    texts: List<TextData>,
    stickers: List<StickerData>,
) {
    val p = Paint(Paint.FILTER_BITMAP_FLAG)
    p.colorFilter = ColorMatrixColorFilter(cm)
    val src = android.graphics.Rect(crop.left.toInt(), crop.top.toInt(), crop.right.toInt(), crop.bottom.toInt())
    c.drawBitmap(base, src, RectF(0f, 0f, w, h), p)

    val bw = base.width.toFloat()
    val bh = base.height.toFloat()
    val k = w / crop.width()
    fun px(x: Float) = (x * bw - crop.left) * k
    fun py(y: Float) = (y * bh - crop.top) * k

    val sp = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    for (s in strokes) {
        if (s.pts.isEmpty()) continue
        sp.color = s.color
        sp.strokeWidth = s.width * bw * k
        if (s.pts.size == 1) {
            c.drawPoint(px(s.pts[0].x), py(s.pts[0].y), sp)
        } else {
            val path = APath()
            path.moveTo(px(s.pts[0].x), py(s.pts[0].y))
            for (i in 1 until s.pts.size) path.lineTo(px(s.pts[i].x), py(s.pts[i].y))
            c.drawPath(path, sp)
        }
    }
    val tp = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        setShadowLayer(4f, 0f, 0f, android.graphics.Color.BLACK)
    }
    for (t in texts) {
        tp.color = t.color
        tp.textSize = t.size * bw * k
        c.drawText(t.text, px(t.pos.x), py(t.pos.y), tp)
    }
    for (s in stickers) drawSticker(c, s, px(s.pos.x), py(s.pos.y), s.size * bw * k)
}

@Composable
private fun ToolBtn(icon: ImageVector, label: String, selected: Boolean, onClick: () -> Unit) {
    Column(
        Modifier.clickable(onClick = onClick).padding(horizontal = 8.dp, vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(icon, null, tint = if (selected) Color(0xFFFFB300) else Color.White)
        Text(label, color = if (selected) Color(0xFFFFB300) else Color.White, fontSize = 10.sp)
    }
}

@Composable
fun EdColorRow(selected: Int, onPick: (Int) -> Unit) {
    Row(Modifier.padding(vertical = 4.dp)) {
        PALETTE.forEach { col ->
            val sel = col.toArgb() == selected
            Box(
                Modifier.padding(end = 10.dp).size(28.dp).clip(CircleShape).background(col)
                    .border(if (sel) 3.dp else 1.dp, if (sel) Color(0xFFFFB300) else Color.Gray, CircleShape)
                    .clickable { onPick(col.toArgb()) },
            )
        }
    }
}

@Composable
fun EdChip(text: String, selected: Boolean, onClick: () -> Unit) {
    Text(
        text,
        color = if (selected) Color.Black else Color.White,
        fontSize = 13.sp,
        textAlign = TextAlign.Center,
        modifier = Modifier.padding(end = 8.dp).clip(RoundedCornerShape(16.dp))
            .background(if (selected) Color(0xFFFFB300) else Color(0xFF333333))
            .clickable(onClick = onClick).padding(horizontal = 14.dp, vertical = 8.dp),
    )
}

@Composable
fun EditorScreen(vm: GalleryVM, item: MediaItem) {
    SystemBars(true)
    val ctx = LocalContext.current
    val actions = LocalActions.current

    var orig by remember { mutableStateOf<Bitmap?>(null) }
    var base by remember { mutableStateOf<Bitmap?>(null) }
    var failed by remember { mutableStateOf(false) }
    LaunchedEffect(item.id) {
        val bmp = withContext(Dispatchers.IO) {
            try {
                val source = ImageDecoder.createSource(ctx.contentResolver, item.uri)
                ImageDecoder.decodeBitmap(source) { dec, info, _ ->
                    dec.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                    val mx = max(info.size.width, info.size.height)
                    if (mx > 2400) {
                        val sc = 2400f / mx
                        dec.setTargetSize((info.size.width * sc).toInt(), (info.size.height * sc).toInt())
                    }
                }
            } catch (e: Exception) {
                null
            }
        }
        orig = bmp
        base = bmp
        if (bmp == null) failed = true
    }

    var tool by remember { mutableIntStateOf(1) } // 0 crop, 1 filter, 2 draw, 3 text, 4 sticker, 5 tone
    var aspect by remember { mutableStateOf<Float?>(null) }
    var filter by remember { mutableIntStateOf(0) }
    var bright by remember { mutableFloatStateOf(0f) }
    var contrast by remember { mutableFloatStateOf(1f) }
    var sat by remember { mutableFloatStateOf(1f) }
    var color by remember { mutableIntStateOf(Color.Red.toArgb()) }
    var brush by remember { mutableFloatStateOf(0.012f) }
    var stSize by remember { mutableFloatStateOf(0.15f) }
    val strokes = remember { mutableStateListOf<StrokeData>() }
    val texts = remember { mutableStateListOf<TextData>() }
    val stickers = remember { mutableStateListOf<StickerData>() }
    var addText by remember { mutableStateOf(false) }
    var saving by remember { mutableStateOf(false) }

    val b = base
    val crop = remember(b, aspect) { b?.let { cropRect(it, aspect) } }
    val cm = remember(filter, bright, contrast, sat) { buildMatrix(filter, bright, contrast, sat) }
    val rect = remember { FloatArray(4) }

    fun toBase(o: Offset): Offset {
        val bb = base ?: return Offset.Zero
        val cr = crop ?: return Offset.Zero
        val dw = (rect[2] - rect[0]).coerceAtLeast(1f)
        val dh = (rect[3] - rect[1]).coerceAtLeast(1f)
        val u = ((o.x - rect[0]) / dw).coerceIn(0f, 1f)
        val v = ((o.y - rect[1]) / dh).coerceIn(0f, 1f)
        return Offset((cr.left + u * cr.width()) / bb.width, (cr.top + v * cr.height()) / bb.height)
    }

    fun deltaToBase(d: Offset): Offset {
        val bb = base ?: return Offset.Zero
        val cr = crop ?: return Offset.Zero
        val dw = (rect[2] - rect[0]).coerceAtLeast(1f)
        val dh = (rect[3] - rect[1]).coerceAtLeast(1f)
        return Offset(d.x / dw * cr.width() / bb.width, d.y / dh * cr.height() / bb.height)
    }

    fun remap(f: (Offset) -> Offset, k: Float) {
        for (s in strokes) {
            for (i in s.pts.indices) s.pts[i] = f(s.pts[i])
            s.width *= k
        }
        for (t in texts) {
            t.pos = f(t.pos)
            t.size *= k
        }
        for (s in stickers) {
            s.pos = f(s.pos)
            s.size *= k
        }
    }

    fun rotate() {
        val bb = base ?: return
        val m = AMatrix()
        m.postRotate(90f)
        val nb = Bitmap.createBitmap(bb, 0, 0, bb.width, bb.height, m, true)
        val k = bb.width.toFloat() / nb.width
        remap({ Offset(1f - it.y, it.x) }, k)
        base = nb
    }

    fun flipH() {
        val bb = base ?: return
        val m = AMatrix()
        m.postScale(-1f, 1f)
        val nb = Bitmap.createBitmap(bb, 0, 0, bb.width, bb.height, m, true)
        remap({ Offset(1f - it.x, it.y) }, 1f)
        base = nb
    }

    fun reset() {
        base = orig
        aspect = null
        filter = 0
        bright = 0f
        contrast = 1f
        sat = 1f
        strokes.clear()
        texts.clear()
        stickers.clear()
    }

    fun save() {
        val bb = base ?: return
        val cr = crop ?: return
        saving = true
        val ow = cr.width().toInt().coerceAtLeast(1)
        val oh = cr.height().toInt().coerceAtLeast(1)
        val out = Bitmap.createBitmap(ow, oh, Bitmap.Config.ARGB_8888)
        renderEdits(ACanvas(out), bb, cr, ow.toFloat(), oh.toFloat(), cm, strokes, texts, stickers)
        actions.saveBitmap(out, item.name.substringBeforeLast('.')) { u ->
            saving = false
            Toast.makeText(ctx, if (u != null) "Saved" else "Could not save", Toast.LENGTH_SHORT).show()
            if (u != null) vm.pop()
        }
    }

    Column(Modifier.fillMaxSize().background(Color.Black)) {
        Row(Modifier.fillMaxWidth().height(52.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = { vm.pop() }) { Icon(Icons.AutoMirrored.Filled.ArrowBack, null, tint = Color.White) }
            Spacer(Modifier.weight(1f))
            TextButton(onClick = { reset() }) { Text("Reset", color = Color.White, fontSize = 15.sp) }
            TextButton(onClick = { if (!saving) save() }) {
                Text(if (saving) "Saving…" else "Save", color = Color.White, fontSize = 15.sp)
            }
        }

        Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
            if (failed) {
                Text("Cannot open this image", color = Color.White)
            } else if (b == null || crop == null) {
                Text("Loading…", color = Color.Gray)
            } else {
                Canvas(
                    Modifier.fillMaxSize().pointerInput(tool, color, brush) {
                        when (tool) {
                            2 -> detectDragGestures(
                                onDragStart = { o ->
                                    val st = StrokeData(color, brush)
                                    st.pts.add(toBase(o))
                                    strokes.add(st)
                                },
                                onDrag = { ch, _ ->
                                    strokes.lastOrNull()?.pts?.add(toBase(ch.position))
                                    ch.consume()
                                },
                            )
                            3 -> detectDragGestures { ch, d ->
                                val t = texts.lastOrNull()
                                if (t != null) {
                                    val dd = deltaToBase(d)
                                    t.pos = Offset((t.pos.x + dd.x).coerceIn(0f, 1f), (t.pos.y + dd.y).coerceIn(0f, 1f))
                                }
                                ch.consume()
                            }
                            4 -> detectDragGestures { ch, d ->
                                val t = stickers.lastOrNull()
                                if (t != null) {
                                    val dd = deltaToBase(d)
                                    t.pos = Offset((t.pos.x + dd.x).coerceIn(0f, 1f), (t.pos.y + dd.y).coerceIn(0f, 1f))
                                }
                                ch.consume()
                            }
                            else -> {}
                        }
                    },
                ) {
                    val cw = crop.width()
                    val ch = crop.height()
                    val sc = minOf(size.width / cw, size.height / ch)
                    val dw = cw * sc
                    val dh = ch * sc
                    val left = (size.width - dw) / 2f
                    val top = (size.height - dh) / 2f
                    rect[0] = left; rect[1] = top; rect[2] = left + dw; rect[3] = top + dh
                    drawIntoCanvas { c ->
                        val n = c.nativeCanvas
                        n.save()
                        n.translate(left, top)
                        renderEdits(n, b, crop, dw, dh, cm, strokes, texts, stickers)
                        n.restore()
                    }
                }
            }
        }

        Column(Modifier.fillMaxWidth().padding(horizontal = 12.dp), verticalArrangement = Arrangement.Center) {
            when (tool) {
                0 -> Row(verticalAlignment = Alignment.CenterVertically) {
                    LazyRow(Modifier.weight(1f)) {
                        itemsIndexed(ASPECTS) { _, a -> EdChip(a.first, aspect == a.second) { aspect = a.second } }
                    }
                    IconButton(onClick = { rotate() }) { Icon(Icons.Default.RotateRight, null, tint = Color.White) }
                    IconButton(onClick = { flipH() }) { Icon(Icons.Default.Flip, null, tint = Color.White) }
                }
                1 -> LazyRow {
                    itemsIndexed(FILTERS) { i, f -> EdChip(f.first, filter == i) { filter = i } }
                }
                2 -> Column {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.weight(1f)) { EdColorRow(color) { color = it } }
                        IconButton(onClick = { if (strokes.isNotEmpty()) strokes.removeAt(strokes.lastIndex) }) {
                            Icon(Icons.Default.Undo, null, tint = Color.White)
                        }
                    }
                    Slider(value = brush, onValueChange = { brush = it }, valueRange = 0.004f..0.04f)
                }
                3 -> Column {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.weight(1f)) { EdColorRow(color) { color = it } }
                        TextButton(onClick = { addText = true }) { Text("Add text", color = Color(0xFFFFB300)) }
                        IconButton(onClick = { if (texts.isNotEmpty()) texts.removeAt(texts.lastIndex) }) {
                            Icon(Icons.Default.Undo, null, tint = Color.White)
                        }
                    }
                    Text("Drag on the picture to move the last text", color = Color.Gray, fontSize = 12.sp)
                }
                4 -> Column {
                    LazyRow {
                        items(STICKERS) { g ->
                            Text(
                                stickerLabel(g),
                                fontSize = 26.sp,
                                color = Color.White,
                                modifier = Modifier.clickable { stickers.add(StickerData(g, color, stSize)) }.padding(8.dp),
                            )
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.weight(1f)) { EdColorRow(color) { color = it } }
                        IconButton(onClick = { if (stickers.isNotEmpty()) stickers.removeAt(stickers.lastIndex) }) {
                            Icon(Icons.Default.Undo, null, tint = Color.White)
                        }
                    }
                    Slider(value = stSize, onValueChange = { stSize = it }, valueRange = 0.05f..0.4f)
                    Text("Tap a sticker to add it, drag to move the last one", color = Color.Gray, fontSize = 12.sp)
                }
                else -> Column {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Brightness", color = Color.White, fontSize = 12.sp, modifier = Modifier.width(78.dp))
                        Slider(value = bright, onValueChange = { bright = it }, valueRange = -1f..1f, modifier = Modifier.height(28.dp))
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Contrast", color = Color.White, fontSize = 12.sp, modifier = Modifier.width(78.dp))
                        Slider(value = contrast, onValueChange = { contrast = it }, valueRange = 0.5f..1.5f, modifier = Modifier.height(28.dp))
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Saturation", color = Color.White, fontSize = 12.sp, modifier = Modifier.width(78.dp))
                        Slider(value = sat, onValueChange = { sat = it }, valueRange = 0f..2f, modifier = Modifier.height(28.dp))
                    }
                }
            }
        }

        Row(Modifier.fillMaxWidth().padding(bottom = 4.dp), horizontalArrangement = Arrangement.SpaceEvenly) {
            ToolBtn(Icons.Default.Crop, "Crop", tool == 0) { tool = 0 }
            ToolBtn(Icons.Default.AutoFixHigh, "Filters", tool == 1) { tool = 1 }
            ToolBtn(Icons.Default.Brush, "Draw", tool == 2) { tool = 2 }
            ToolBtn(Icons.Default.TextFields, "Text", tool == 3) { tool = 3 }
            ToolBtn(Icons.Default.EmojiEmotions, "Stickers", tool == 4) { tool = 4 }
            ToolBtn(Icons.Default.WbSunny, "Tone", tool == 5) { tool = 5 }
        }
    }

    if (addText) {
        InputDialog("Add text", "Type here", { addText = false }) {
            texts.add(TextData(it, color, 0.07f))
            addText = false
        }
    }
}
