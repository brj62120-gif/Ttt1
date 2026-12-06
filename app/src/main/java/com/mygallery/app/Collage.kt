package com.mygallery.app

import android.graphics.Bitmap
import android.graphics.Canvas as ACanvas
import android.graphics.Paint
import android.graphics.RectF
import android.widget.Toast
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private fun grid(rows: Int, cols: Int): List<RectF> {
    val out = ArrayList<RectF>()
    for (i in 0 until rows) for (j in 0 until cols) {
        out.add(RectF(j / cols.toFloat(), i / rows.toFloat(), (j + 1) / cols.toFloat(), (i + 1) / rows.toFloat()))
    }
    return out
}

private fun layoutsFor(n: Int): List<List<RectF>> {
    val t = 1f / 3f
    return when (n) {
        2 -> listOf(grid(1, 2), grid(2, 1))
        3 -> listOf(
            listOf(RectF(0f, 0f, .5f, 1f), RectF(.5f, 0f, 1f, .5f), RectF(.5f, .5f, 1f, 1f)),
            listOf(RectF(0f, 0f, 1f, .5f), RectF(0f, .5f, .5f, 1f), RectF(.5f, .5f, 1f, 1f)),
            grid(1, 3), grid(3, 1),
        )
        4 -> listOf(
            grid(2, 2),
            listOf(RectF(0f, 0f, .6f, 1f), RectF(.6f, 0f, 1f, t), RectF(.6f, t, 1f, 2 * t), RectF(.6f, 2 * t, 1f, 1f)),
            listOf(RectF(0f, 0f, 1f, .6f), RectF(0f, .6f, t, 1f), RectF(t, .6f, 2 * t, 1f), RectF(2 * t, .6f, 1f, 1f)),
        )
        5 -> listOf(
            listOf(RectF(0f, 0f, .5f, .5f), RectF(.5f, 0f, 1f, .5f), RectF(0f, .5f, t, 1f), RectF(t, .5f, 2 * t, 1f), RectF(2 * t, .5f, 1f, 1f)),
            listOf(RectF(0f, 0f, t, .5f), RectF(t, 0f, 2 * t, .5f), RectF(2 * t, 0f, 1f, .5f), RectF(0f, .5f, .5f, 1f), RectF(.5f, .5f, 1f, 1f)),
            listOf(RectF(0f, 0f, .5f, 1f), RectF(.5f, 0f, .75f, .5f), RectF(.75f, 0f, 1f, .5f), RectF(.5f, .5f, .75f, 1f), RectF(.75f, .5f, 1f, 1f)),
        )
        else -> listOf(grid(2, 3), grid(3, 2))
    }
}

private fun drawCollage(c: ACanvas, w: Float, h: Float, bmps: List<Bitmap?>, layout: List<RectF>, gap: Float, bg: Int) {
    c.drawColor(bg)
    val g = gap * w
    val p = Paint(Paint.FILTER_BITMAP_FLAG)
    layout.forEachIndexed { i, r ->
        val b = bmps.getOrNull(i) ?: return@forEachIndexed
        val dst = RectF(r.left * w + g, r.top * h + g, r.right * w - g, r.bottom * h - g)
        val dw = dst.width()
        val dh = dst.height()
        if (dw <= 0f || dh <= 0f) return@forEachIndexed
        val s = maxOf(dw / b.width, dh / b.height)
        val sw = dw / s
        val sh = dh / s
        val sx = (b.width - sw) / 2f
        val sy = (b.height - sh) / 2f
        c.drawBitmap(b, android.graphics.Rect(sx.toInt(), sy.toInt(), (sx + sw).toInt(), (sy + sh).toInt()), dst, p)
    }
}

@Composable
private fun MiniLayout(l: List<RectF>, selected: Boolean, onClick: () -> Unit) {
    Box(
        Modifier.padding(end = 10.dp).size(52.dp).clip(RoundedCornerShape(8.dp)).background(Color(0xFF333333))
            .border(if (selected) 2.dp else 0.dp, if (selected) Color(0xFFFFB300) else Color.Transparent, RoundedCornerShape(8.dp))
            .clickable(onClick = onClick),
    ) {
        Canvas(Modifier.fillMaxSize().padding(6.dp)) {
            for (r in l) {
                drawRect(
                    Color.White,
                    topLeft = Offset(r.left * size.width + 2f, r.top * size.height + 2f),
                    size = Size(r.width() * size.width - 4f, r.height() * size.height - 4f),
                )
            }
        }
    }
}

@Composable
fun CollageScreen(vm: GalleryVM, s: Screen.Collage) {
    SystemBars(true)
    val ctx = LocalContext.current
    val actions = LocalActions.current
    val items = remember { s.items.filter { !it.isVideo }.take(6) }
    if (items.size < 2) {
        LaunchedEffect(Unit) {
            actions.toast("Select at least 2 pictures")
            vm.pop()
        }
        return
    }
    var bmps by remember { mutableStateOf<List<Bitmap?>>(emptyList()) }
    LaunchedEffect(Unit) {
        bmps = withContext(Dispatchers.IO) {
            items.map {
                try {
                    ctx.contentResolver.loadThumbnail(it.uri, android.util.Size(900, 900), null)
                } catch (e: Exception) {
                    null
                }
            }
        }
    }
    val layouts = remember { layoutsFor(items.size) }
    var li by remember { mutableIntStateOf(0) }
    var gap by remember { mutableFloatStateOf(0.01f) }
    var bg by remember { mutableIntStateOf(Color.White.toArgb()) }
    var ratio by remember { mutableFloatStateOf(1f) }
    var saving by remember { mutableStateOf(false) }

    fun save() {
        if (bmps.isEmpty() || saving) return
        saving = true
        val ow = 1600
        val oh = (1600 / ratio).toInt()
        val out = Bitmap.createBitmap(ow, oh, Bitmap.Config.ARGB_8888)
        drawCollage(ACanvas(out), ow.toFloat(), oh.toFloat(), bmps, layouts[li], gap, bg)
        actions.saveBitmap(out, "collage", "Pictures/Collages", "collage") { u ->
            saving = false
            Toast.makeText(ctx, if (u != null) "Collage saved in Pictures/Collages" else "Could not save", Toast.LENGTH_SHORT).show()
            if (u != null) vm.pop()
        }
    }

    Column(Modifier.fillMaxSize().background(Color.Black)) {
        Row(Modifier.fillMaxWidth().height(52.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = { vm.pop() }) { Icon(Icons.AutoMirrored.Filled.ArrowBack, null, tint = Color.White) }
            Text("Collage", color = Color.White, fontSize = 20.sp)
            Spacer(Modifier.weight(1f))
            TextButton(onClick = { save() }) {
                Text(if (saving) "Saving…" else "Save", color = Color.White, fontSize = 15.sp)
            }
        }
        Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
            Canvas(Modifier.padding(12.dp).aspectRatio(ratio)) {
                drawIntoCanvas { c ->
                    drawCollage(c.nativeCanvas, size.width, size.height, bmps, layouts[li], gap, bg)
                }
            }
        }
        Column(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            LazyRow {
                itemsIndexed(layouts) { i, l -> MiniLayout(l, i == li) { li = i } }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Spacing", color = Color.White, fontSize = 12.sp, modifier = Modifier.padding(end = 12.dp))
                Slider(value = gap, onValueChange = { gap = it }, valueRange = 0f..0.04f, modifier = Modifier.height(28.dp))
            }
            Row {
                listOf(1f to "1:1", 4f / 5f to "4:5", 3f / 4f to "3:4", 16f / 9f to "16:9").forEach { (r, label) ->
                    EdChip(label, ratio == r) { ratio = r }
                }
            }
            EdColorRow(bg) { bg = it }
        }
    }
}
