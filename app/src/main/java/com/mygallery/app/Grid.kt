@file:OptIn(ExperimentalFoundationApi::class)

package com.mygallery.app

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.PointerEventPass
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

class SelState {
    val ids = mutableStateListOf<Long>()
    var mode by mutableStateOf(false)

    fun toggle(id: Long) {
        if (id in ids) ids.remove(id) else ids.add(id)
    }

    fun exit() {
        ids.clear()
        mode = false
    }

    fun start(id: Long) {
        mode = true
        if (id !in ids) ids.add(id)
    }
}

private enum class Dlg { Trash, Forever, Copy, Move, Story, Tag, Gif }

private sealed interface Entry
private class Head(val key: String, val label: String, val ids: List<Long>) : Entry
private class Cell(val item: MediaItem, val index: Int) : Entry

@Composable
fun SelectDot(checked: Boolean, size: Dp = 22.dp) {
    Box(
        Modifier.size(size).clip(CircleShape)
            .background(if (checked) Color(0xFF222222) else Color(0x66FFFFFF))
            .border(1.5.dp, if (checked) Color(0xFF222222) else Color(0xFF888888), CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        if (checked) Icon(Icons.Default.Check, null, tint = Color.White, modifier = Modifier.size(size - 6.dp))
    }
}

@Composable
fun MenuItem(text: String, onClick: () -> Unit) {
    DropdownMenuItem(text = { Text(text, fontSize = 16.sp) }, onClick = onClick)
}

@Composable
fun TopBar(
    title: String,
    showTitle: Boolean,
    onBack: (() -> Unit)?,
    onSearch: (() -> Unit)?,
    menu: (@Composable ColumnScope.(() -> Unit) -> Unit)?,
) {
    var open by remember { mutableStateOf(false) }
    Row(
        Modifier.fillMaxWidth().height(52.dp).padding(horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (onBack != null) IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, null) }
        if (showTitle || onBack != null) {
            Text(title, fontSize = 20.sp, modifier = Modifier.padding(start = if (onBack != null) 4.dp else 12.dp))
        }
        Spacer(Modifier.weight(1f))
        if (onSearch != null) IconButton(onClick = onSearch) { Icon(Icons.Default.Search, null) }
        if (menu != null) {
            Box {
                IconButton(onClick = { open = true }) { Icon(Icons.Default.MoreVert, null) }
                DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
                    menu(this) { open = false }
                }
            }
        }
    }
}

@Composable
private fun BoxScope.FastScroller(state: LazyGridState, total: Int, labelAt: (Int) -> String) {
    val scope = rememberCoroutineScope()
    var dragging by remember { mutableStateOf(false) }
    var visible by remember { mutableStateOf(false) }
    var heightPx by remember { mutableIntStateOf(0) }
    val scrolling = state.isScrollInProgress
    LaunchedEffect(scrolling, dragging) {
        if (scrolling || dragging) {
            visible = true
        } else {
            delay(1200)
            visible = false
        }
    }
    if (total < 40) return
    val frac = (state.firstVisibleItemIndex.toFloat() / (total - 1)).coerceIn(0f, 1f)
    val thumbH = 56.dp
    val thumbPx = with(androidx.compose.ui.platform.LocalDensity.current) { thumbH.roundToPx() }
    Box(
        Modifier.align(Alignment.CenterEnd).fillMaxHeight().width(if (visible) 44.dp else 0.dp)
            .onSizeChanged { heightPx = it.height }
            .pointerInput(visible, total) {
                if (visible) {
                    detectVerticalDragGestures(
                        onDragStart = { dragging = true },
                        onDragEnd = { dragging = false },
                        onDragCancel = { dragging = false },
                    ) { change, _ ->
                        val f = (change.position.y / heightPx.coerceAtLeast(1)).coerceIn(0f, 1f)
                        scope.launch { state.scrollToItem((f * (total - 1)).toInt()) }
                    }
                }
            },
    ) {
        if (visible) {
            Row(
                Modifier.align(Alignment.TopEnd)
                    .offset { IntOffset(0, (frac * (heightPx - thumbPx)).toInt().coerceAtLeast(0)) }
                    .height(thumbH),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (dragging) {
                    Text(
                        labelAt(state.firstVisibleItemIndex),
                        color = Color.White,
                        fontSize = 14.sp,
                        modifier = Modifier.clip(RoundedCornerShape(16.dp)).background(Color(0xCC333333))
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                    )
                }
                Box(
                    Modifier.padding(start = 4.dp, end = 4.dp).width(8.dp).height(thumbH)
                        .clip(RoundedCornerShape(4.dp)).background(Color(0xFF888888)),
                )
            }
        }
    }
}

@Composable
fun TimelineGrid(
    items: List<MediaItem>,
    favorites: Set<Long>,
    state: LazyGridState,
    columns: Int,
    selecting: Boolean,
    selected: Set<Long>,
    onOpen: (List<MediaItem>, Int) -> Unit,
    onToggle: (MediaItem) -> Unit,
    onLong: (MediaItem) -> Unit,
    onGroup: (List<Long>) -> Unit,
    onPinch: (Int) -> Unit,
    modifier: Modifier = Modifier,
    header: (@Composable () -> Unit)? = null,
) {
    val entries = remember(items) {
        val out = ArrayList<Entry>()
        var idx = 0
        items.groupBy { Fmt.day(it.date) }.forEach { (day, list) ->
            out.add(Head("h$day", Fmt.dayLabel(day), list.map { it.id }))
            list.forEach { out.add(Cell(it, idx++)) }
        }
        out
    }
    val ordered = remember(entries) { entries.filterIsInstance<Cell>().map { it.item } }
    val labels = remember(entries) {
        var cur = ""
        entries.map { e ->
            if (e is Head) cur = e.label
            cur
        }
    }
    val off = if (header != null) 1 else 0
    val pinch by rememberUpdatedState(onPinch)

    Box(modifier) {
        LazyVerticalGrid(
            state = state,
            columns = GridCells.Fixed(columns),
            modifier = Modifier.fillMaxSize().pointerInput(Unit) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    var acc = 1f
                    do {
                        val ev = awaitPointerEvent(PointerEventPass.Initial)
                        if (ev.changes.size > 1) {
                            acc *= ev.calculateZoom()
                            if (acc > 1.3f) {
                                pinch(-1)
                                acc = 1f
                            } else if (acc < 0.77f) {
                                pinch(1)
                                acc = 1f
                            }
                        }
                    } while (ev.changes.any { it.pressed })
                }
            },
        ) {
            if (header != null) {
                item(key = "top", span = { GridItemSpan(maxLineSpan) }) { header() }
            }
            items(
                count = entries.size,
                key = { i ->
                    val e = entries[i]
                    if (e is Head) e.key else "c" + (e as Cell).item.id
                },
                span = { i -> GridItemSpan(if (entries[i] is Head) maxLineSpan else 1) },
            ) { i ->
                when (val e = entries[i]) {
                    is Head -> {
                        val all = e.ids.all { it in selected }
                        Row(
                            Modifier.fillMaxWidth()
                                .clickable(enabled = selecting) { onGroup(e.ids) }
                                .padding(start = 16.dp, end = 12.dp, top = 16.dp, bottom = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            if (selecting) {
                                SelectDot(all)
                                Spacer(Modifier.width(10.dp))
                            }
                            Text(e.label, fontSize = 15.sp)
                        }
                    }
                    is Cell -> {
                        val m = e.item
                        Box(
                            Modifier.aspectRatio(1f).padding(1.dp).background(Color(0xFFDDDDDD))
                                .combinedClickable(
                                    onClick = { if (selecting) onToggle(m) else onOpen(ordered, e.index) },
                                    onLongClick = { onLong(m) },
                                ),
                        ) {
                            AsyncImage(
                                model = m.uri,
                                contentDescription = null,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize(),
                            )
                            if (m.isVideo) {
                                Row(
                                    Modifier.align(Alignment.BottomStart).padding(4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Icon(Icons.Default.PlayArrow, null, tint = Color.White, modifier = Modifier.size(14.dp))
                                    Text(Fmt.duration(m.duration), color = Color.White, fontSize = 11.sp)
                                }
                            }
                            if (m.id in favorites) {
                                Icon(
                                    Icons.Default.Favorite, null, tint = Color(0xFFFF3B30),
                                    modifier = Modifier.align(Alignment.TopEnd).padding(4.dp).size(14.dp),
                                )
                            }
                            if (selecting) {
                                Box(Modifier.align(Alignment.TopStart).padding(5.dp)) { SelectDot(m.id in selected) }
                            }
                        }
                    }
                }
            }
        }
        FastScroller(state, entries.size + off) { idx -> labels.getOrElse(idx - off) { "" } }
    }
}

@Composable
private fun BarBtn(icon: ImageVector, label: String, enabled: Boolean, onClick: () -> Unit) {
    Column(
        Modifier.alpha(if (enabled) 1f else 0.35f).clickable(enabled = enabled, onClick = onClick).padding(horizontal = 28.dp, vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(icon, null)
        Text(label, fontSize = 11.sp)
    }
}

@Composable
fun MediaGrid(
    vm: GalleryVM,
    items: List<MediaItem>,
    sel: SelState,
    title: String,
    onBack: (() -> Unit)?,
    header: (@Composable () -> Unit)? = null,
    trash: Boolean = false,
    topBar: Boolean = true,
    menu: (@Composable ColumnScope.(() -> Unit) -> Unit)? = null,
) {
    val actions = LocalActions.current
    val store = vm.store
    val state = rememberLazyGridState()
    var cols by remember { mutableIntStateOf(store.columns) }
    var dlg by remember { mutableStateOf<Dlg?>(null) }
    var selMenu by remember { mutableStateOf(false) }
    val selSet by remember { derivedStateOf { sel.ids.toSet() } }
    BackHandler(enabled = sel.mode) { sel.exit() }

    fun chosen() = items.filter { it.id in selSet }
    fun done(ok: Boolean) {
        if (ok) sel.exit()
    }

    Column(Modifier.fillMaxSize()) {
        if (sel.mode) {
            val allSel = items.isNotEmpty() && selSet.size == items.size
            Row(
                Modifier.fillMaxWidth().height(52.dp).padding(start = 16.dp, end = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    Modifier.clickable {
                        sel.ids.clear()
                        if (!allSel) sel.ids.addAll(items.map { it.id })
                    },
                ) { SelectDot(allSel, 24.dp) }
                Text(
                    if (selSet.isEmpty()) "Select items" else "${selSet.size}",
                    fontSize = 19.sp,
                    modifier = Modifier.padding(start = 14.dp),
                )
                Spacer(Modifier.weight(1f))
                Box {
                    IconButton(onClick = { selMenu = true }) { Icon(Icons.Default.MoreVert, null) }
                    DropdownMenu(expanded = selMenu, onDismissRequest = { selMenu = false }) {
                        if (!trash) {
                            MenuItem("Copy to album") {
                                selMenu = false
                                if (selSet.isNotEmpty()) dlg = Dlg.Copy
                            }
                            MenuItem("Move to album") {
                                selMenu = false
                                if (selSet.isNotEmpty()) dlg = Dlg.Move
                            }
                        }
                        MenuItem(if (allSel) "Deselect all" else "Select all") {
                            selMenu = false
                            sel.ids.clear()
                            if (!allSel) sel.ids.addAll(items.map { it.id })
                        }
                        if (!trash) {
                            MenuItem("Add to story") {
                                selMenu = false
                                if (selSet.isNotEmpty()) dlg = Dlg.Story
                            }
                            MenuItem("Add tag") {
                                selMenu = false
                                if (selSet.isNotEmpty()) dlg = Dlg.Tag
                            }
                            MenuItem("Create GIF") {
                                selMenu = false
                                if (selSet.size >= 2) dlg = Dlg.Gif else actions.toast("Select at least 2 pictures")
                            }
                            MenuItem("Create collage") {
                                selMenu = false
                                val c = chosen().filter { !it.isVideo }
                                if (c.size >= 2) vm.push(Screen.Collage(c.take(6))) else actions.toast("Select at least 2 pictures")
                            }
                            MenuItem("Slideshow") {
                                selMenu = false
                                val c = chosen()
                                if (c.isNotEmpty()) vm.push(Screen.Slideshow(c, 0))
                            }
                        }
                    }
                }
            }
        } else if (topBar) {
            TopBar(
                title = title,
                showTitle = state.firstVisibleItemIndex > 0,
                onBack = onBack,
                onSearch = if (trash) null else ({ vm.push(Screen.Search) }),
                menu = menu,
            )
        }

        Box(Modifier.weight(1f)) {
            if (items.isEmpty() && header == null) {
                Text(
                    "No pictures or videos",
                    color = Color.Gray,
                    modifier = Modifier.align(Alignment.Center),
                )
            } else {
                TimelineGrid(
                    items = items,
                    favorites = store.favorites,
                    state = state,
                    columns = cols,
                    selecting = sel.mode,
                    selected = selSet,
                    onOpen = { list, idx -> vm.push(Screen.Viewer(list, idx)) },
                    onToggle = { sel.toggle(it.id) },
                    onLong = { sel.start(it.id) },
                    onGroup = { ids ->
                        if (ids.all { it in selSet }) sel.ids.removeAll(ids.toSet())
                        else ids.forEach { if (it !in selSet) sel.ids.add(it) }
                    },
                    onPinch = { d ->
                        cols = (cols + d).coerceIn(2, 6)
                    },
                    modifier = Modifier.fillMaxSize(),
                    header = header,
                )
            }
        }

        if (sel.mode) {
            Row(
                Modifier.fillMaxWidth().height(60.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                val enabled = selSet.isNotEmpty()
                if (trash) {
                    BarBtn(Icons.Default.Restore, "Restore", enabled) {
                        actions.trash(chosen(), false) { ok -> done(ok) }
                    }
                } else {
                    BarBtn(Icons.Default.Share, "Share", enabled) { actions.share(chosen()) }
                }
                BarBtn(Icons.Default.Delete, "Delete", enabled) { dlg = if (trash) Dlg.Forever else Dlg.Trash }
            }
        }
    }

    val n = selSet.size
    when (dlg) {
        Dlg.Trash -> ConfirmDialog(
            "Move $n ${if (n == 1) "image" else "images"} to the Trash?",
            "Move to Trash",
            { dlg = null },
        ) {
            dlg = null
            actions.trash(chosen()) { ok -> done(ok) }
        }
        Dlg.Forever -> ConfirmDialog(
            "Permanently delete $n ${if (n == 1) "item" else "items"}? This can't be undone.",
            "Delete",
            { dlg = null },
        ) {
            dlg = null
            actions.deleteForever(chosen()) { ok -> done(ok) }
        }
        Dlg.Copy -> AlbumPickerDialog(vm, { name ->
            dlg = null
            actions.copyTo(chosen(), name) { ok -> done(ok) }
        }, { dlg = null })
        Dlg.Move -> AlbumPickerDialog(vm, { name ->
            dlg = null
            actions.moveTo(chosen(), name) { ok -> done(ok) }
        }, { dlg = null })
        Dlg.Story -> StoryPickerDialog(vm, { id ->
            dlg = null
            store.addToStory(id, chosen().map { it.id })
            sel.exit()
            actions.toast("Added to story")
        }, { dlg = null })
        Dlg.Tag -> InputDialog("Add tag", "Tag", { dlg = null }) { t ->
            dlg = null
            store.addTag(chosen().map { it.id }, t)
            sel.exit()
        }
        Dlg.Gif -> GifDialog({ dlg = null }) { d ->
            dlg = null
            val c = chosen()
            actions.toast("Creating GIF…")
            actions.createGif(c, d) { ok ->
                actions.toast(if (ok) "GIF saved in Pictures/GIFs" else "Could not create GIF")
                done(ok)
            }
        }
        else -> {}
    }
}
