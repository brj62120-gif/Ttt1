package com.mygallery.app

import android.app.Activity
import android.content.Context
import android.widget.MediaController
import android.widget.VideoView
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.exifinterface.media.ExifInterface
import coil.compose.AsyncImage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

@Composable
fun SystemBars(dark: Boolean) {
    val view = LocalView.current
    DisposableEffect(dark) {
        val w = (view.context as Activity).window
        val ctl = WindowCompat.getInsetsController(w, view)
        val oldS = w.statusBarColor
        val oldN = w.navigationBarColor
        val oldLightS = ctl.isAppearanceLightStatusBars
        val oldLightN = ctl.isAppearanceLightNavigationBars
        if (dark) {
            w.statusBarColor = android.graphics.Color.BLACK
            w.navigationBarColor = android.graphics.Color.BLACK
            ctl.isAppearanceLightStatusBars = false
            ctl.isAppearanceLightNavigationBars = false
        }
        onDispose {
            w.statusBarColor = oldS
            w.navigationBarColor = oldN
            ctl.isAppearanceLightStatusBars = oldLightS
            ctl.isAppearanceLightNavigationBars = oldLightN
        }
    }
}

@Composable
fun ZoomBox(onTap: () -> Unit, content: @Composable BoxScope.() -> Unit) {
    var scale by remember { mutableFloatStateOf(1f) }
    var offset by remember { mutableStateOf(Offset.Zero) }
    var size by remember { mutableStateOf(IntSize.Zero) }
    val tap by rememberUpdatedState(onTap)
    Box(
        Modifier.fillMaxSize()
            .onSizeChanged { size = it }
            .pointerInput(Unit) {
                detectTapGestures(
                    onTap = { tap() },
                    onDoubleTap = {
                        if (scale > 1f) {
                            scale = 1f
                            offset = Offset.Zero
                        } else {
                            scale = 2.5f
                        }
                    },
                )
            }
            .pointerInput(Unit) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    do {
                        val ev = awaitPointerEvent()
                        if (ev.changes.size > 1 || scale > 1f) {
                            val z = ev.calculateZoom()
                            val pan = ev.calculatePan()
                            scale = (scale * z).coerceIn(1f, 6f)
                            val mx = size.width * (scale - 1f) / 2f
                            val my = size.height * (scale - 1f) / 2f
                            offset = if (scale <= 1f) Offset.Zero
                            else Offset((offset.x + pan.x).coerceIn(-mx, mx), (offset.y + pan.y).coerceIn(-my, my))
                            ev.changes.forEach { if (it.positionChanged()) it.consume() }
                        }
                    } while (ev.changes.any { it.pressed })
                }
            }
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
                translationX = offset.x
                translationY = offset.y
            },
    ) { content() }
}

@Composable
private fun ViewerBtn(icon: ImageVector, tint: Color = Color.White, onClick: () -> Unit) {
    IconButton(onClick = onClick) { Icon(icon, null, tint = tint) }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ViewerScreen(vm: GalleryVM, s: Screen.Viewer) {
    SystemBars(true)
    val actions = LocalActions.current
    var list by remember { mutableStateOf(s.items) }
    val pager = rememberPagerState(initialPage = s.index.coerceIn(0, (s.items.size - 1).coerceAtLeast(0))) { list.size }
    var bars by remember { mutableStateOf(true) }
    var menu by remember { mutableStateOf(false) }
    var confirm by remember { mutableStateOf(false) }

    if (list.isEmpty()) {
        LaunchedEffect(Unit) { vm.pop() }
        return
    }
    val cur = list[pager.currentPage.coerceIn(0, list.size - 1)]
    val fav = cur.id in vm.store.favorites

    Box(Modifier.fillMaxSize().background(Color.Black)) {
        HorizontalPager(state = pager, modifier = Modifier.fillMaxSize(), key = { list[it].id }) { p ->
            val m = list[p]
            ZoomBox(onTap = { bars = !bars }) {
                AsyncImage(
                    model = m.uri,
                    contentDescription = null,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxSize(),
                )
                if (m.isVideo) {
                    Row(
                        Modifier.align(Alignment.BottomCenter).padding(bottom = 96.dp)
                            .clip(RoundedCornerShape(50)).background(Color(0x66FFFFFF))
                            .clickable { vm.push(Screen.Player(m)) }
                            .padding(horizontal = 18.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(Icons.Default.PlayArrow, null, tint = Color.White)
                        Text("Play video", color = Color.White, fontSize = 15.sp)
                    }
                }
            }
        }

        AnimatedVisibility(bars, Modifier.align(Alignment.TopCenter)) {
            Row(Modifier.fillMaxWidth().height(52.dp).background(Color(0x66000000)), verticalAlignment = Alignment.CenterVertically) {
                ViewerBtn(Icons.AutoMirrored.Filled.ArrowBack) { vm.pop() }
                Spacer(Modifier.weight(1f))
                Box {
                    ViewerBtn(Icons.Default.MoreVert) { menu = true }
                    DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                        MenuItem("Details") { menu = false; vm.push(Screen.Details(cur)) }
                        if (!cur.isVideo) {
                            MenuItem("Set as wallpaper") { menu = false; actions.wallpaper(cur) }
                            MenuItem("Print") { menu = false; actions.print(cur) }
                        }
                    }
                }
            }
        }

        AnimatedVisibility(bars, Modifier.align(Alignment.BottomCenter)) {
            Row(
                Modifier.fillMaxWidth().height(60.dp).background(Color(0x66000000)),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                    ViewerBtn(
                        if (fav) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                        if (fav) Color(0xFFFF3B30) else Color.White,
                    ) { vm.store.toggleFav(cur.id) }
                }
                if (!cur.isVideo) {
                    Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                        ViewerBtn(Icons.Default.Edit) { vm.push(Screen.Editor(cur)) }
                    }
                }
                Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                    ViewerBtn(Icons.Default.Share) { actions.share(listOf(cur)) }
                }
                Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                    ViewerBtn(Icons.Default.Delete) { confirm = true }
                }
            }
        }
    }

    if (confirm) {
        ConfirmDialog(
            "Move 1 ${if (cur.isVideo) "video" else "image"} to the Trash?",
            "Move to Trash",
            { confirm = false },
        ) {
            confirm = false
            actions.trash(listOf(cur)) { ok -> if (ok) list = list.filter { it.id != cur.id } }
        }
    }
}

private fun frac(s: String?): Double? {
    if (s == null) return null
    val p = s.split("/")
    return if (p.size == 2) {
        val a = p[0].toDoubleOrNull()
        val b = p[1].toDoubleOrNull()
        if (a != null && b != null && b != 0.0) a / b else null
    } else s.toDoubleOrNull()
}

private fun readExif(ctx: Context, m: MediaItem): Pair<String?, String?> {
    if (m.isVideo) return null to null
    return try {
        ctx.contentResolver.openInputStream(m.uri)?.use { st ->
            val e = ExifInterface(st)
            val model = listOfNotNull(e.getAttribute(ExifInterface.TAG_MAKE), e.getAttribute(ExifInterface.TAG_MODEL))
                .joinToString(" ").ifBlank { null }
            val parts = ArrayList<String>()
            frac(e.getAttribute(ExifInterface.TAG_F_NUMBER))?.let { parts.add("F" + "%.1f".format(it)) }
            frac(e.getAttribute(ExifInterface.TAG_EXPOSURE_TIME))?.let {
                parts.add(if (it in 0.0001..0.99) "1/${(1 / it).roundToInt()} s" else "%.1f s".format(it))
            }
            frac(e.getAttribute(ExifInterface.TAG_FOCAL_LENGTH))?.let { parts.add("%.2fmm".format(it)) }
            e.getAttribute(ExifInterface.TAG_PHOTOGRAPHIC_SENSITIVITY)?.let { parts.add("ISO $it") }
            val loc = e.latLong?.let { "%.5f, %.5f".format(it[0], it[1]) }
            (model to parts.joinToString("   ").ifBlank { null }).let { (a, b) ->
                if (loc != null) a to ((b ?: "") + "\n" + loc) else a to b
            }
        } ?: (null to null)
    } catch (e: Exception) {
        null to null
    }
}

@Composable
private fun InfoRow(icon: ImageVector, main: String, sub: String? = null) {
    Row(Modifier.fillMaxWidth().padding(vertical = 14.dp), verticalAlignment = Alignment.Top) {
        Icon(icon, null, tint = Color(0xFFBBBBBB), modifier = Modifier.size(22.dp))
        Column(Modifier.padding(start = 16.dp)) {
            Text(main, color = Color.White, fontSize = 15.sp)
            if (sub != null) Text(sub, color = Color(0xFFAAAAAA), fontSize = 13.sp, modifier = Modifier.padding(top = 2.dp))
        }
    }
}

@Composable
fun DetailsScreen(vm: GalleryVM, m: MediaItem) {
    SystemBars(true)
    val ctx = LocalContext.current
    var exif by remember { mutableStateOf<Pair<String?, String?>>(null to null) }
    var addTag by remember { mutableStateOf(false) }
    LaunchedEffect(m.id) { exif = withContext(Dispatchers.IO) { readExif(ctx, m) } }
    val tags = vm.store.tags[m.id] ?: emptyList()

    Column(Modifier.fillMaxSize().background(Color.Black)) {
        Row(Modifier.fillMaxWidth().height(52.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = { vm.pop() }) { Icon(Icons.AutoMirrored.Filled.ArrowBack, null, tint = Color.White) }
            Text("Details", color = Color.White, fontSize = 20.sp)
        }
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp)) {
            InfoRow(Icons.Default.CalendarToday, Fmt.full(m.date))
            InfoRow(
                Icons.Default.Image, m.name,
                listOf(
                    "/internal storage/" + m.path.trimEnd('/'),
                    "${Fmt.size(m.size)}   ${m.width}x${m.height}",
                ).joinToString("\n"),
            )
            if (exif.first != null || exif.second != null) {
                InfoRow(Icons.Default.PhotoCamera, exif.first ?: "Camera", exif.second)
            }
            InfoRow(Icons.Default.LocationOn, "No location information")
            Spacer(Modifier.height(8.dp))
            Text("Tags", color = Color(0xFFAAAAAA), fontSize = 13.sp)
            Row(Modifier.padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                if (tags.isEmpty()) Text("No tags", color = Color.White, fontSize = 15.sp)
                tags.forEach { t ->
                    Row(
                        Modifier.padding(end = 8.dp).clip(RoundedCornerShape(16.dp)).background(Color(0xFF333333))
                            .clickable { vm.store.removeTag(m.id, t) }.padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(t, color = Color.White, fontSize = 14.sp)
                        Icon(Icons.Default.Close, null, tint = Color.Gray, modifier = Modifier.padding(start = 4.dp).size(14.dp))
                    }
                }
                IconButton(onClick = { addTag = true }) { Icon(Icons.Default.Add, null, tint = Color.White) }
            }
        }
    }
    if (addTag) {
        InputDialog("Add tag", "Tag", { addTag = false }) {
            vm.store.addTag(listOf(m.id), it)
            addTag = false
        }
    }
}

@Composable
fun PlayerScreen(vm: GalleryVM, m: MediaItem) {
    SystemBars(true)
    var error by remember { mutableStateOf(false) }
    Box(Modifier.fillMaxSize().background(Color.Black)) {
        AndroidView(
            factory = { c ->
                VideoView(c).apply {
                    val mc = MediaController(c)
                    mc.setAnchorView(this)
                    setMediaController(mc)
                    setVideoURI(m.uri)
                    setOnPreparedListener { start() }
                    setOnErrorListener { _, _, _ ->
                        error = true
                        true
                    }
                }
            },
            modifier = Modifier.fillMaxSize().align(Alignment.Center),
        )
        IconButton(onClick = { vm.pop() }, modifier = Modifier.align(Alignment.TopStart)) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, null, tint = Color.White)
        }
    }
    if (error) {
        AlertDialog(
            onDismissRequest = { vm.pop() },
            title = { Text("Cannot play video") },
            text = { Text("Sorry, this video cannot be played.") },
            confirmButton = { TextButton(onClick = { vm.pop() }) { Text("OK", color = Accent) } },
            containerColor = Color.White,
        )
    }
}

@Composable
fun SlideshowScreen(vm: GalleryVM, s: Screen.Slideshow) {
    SystemBars(true)
    val pics = remember { s.items.filter { !it.isVideo }.ifEmpty { s.items } }
    if (pics.isEmpty()) {
        LaunchedEffect(Unit) { vm.pop() }
        return
    }
    val startId = s.items.getOrNull(s.start)?.id
    var i by remember { mutableIntStateOf(pics.indexOfFirst { it.id == startId }.coerceAtLeast(0)) }
    LaunchedEffect(pics) {
        while (true) {
            delay(vm.store.slideshowSec * 1000L)
            i = (i + 1) % pics.size
        }
    }
    Box(
        Modifier.fillMaxSize().background(Color.Black)
            .clickable(indication = null, interactionSource = remember { MutableInteractionSource() }) { vm.pop() },
    ) {
        Crossfade(targetState = i, animationSpec = tween(600), label = "slide") { idx ->
            AsyncImage(
                model = pics[idx.coerceIn(0, pics.size - 1)].uri,
                contentDescription = null,
                contentScale = ContentScale.Fit,
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}
