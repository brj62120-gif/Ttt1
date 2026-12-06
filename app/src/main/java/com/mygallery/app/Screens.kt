@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.mygallery.app

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.TextButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage

@Composable
private fun SimpleTop(title: String, vm: GalleryVM) {
    Row(Modifier.fillMaxWidth().height(52.dp), verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = { vm.pop() }) { Icon(Icons.AutoMirrored.Filled.ArrowBack, null) }
        Text(title, fontSize = 20.sp)
    }
}

/** আলবাম / স্টোরি / ভিডিও / ফেভারিট ইত্যাদির লিস্ট স্ক্রিন */
@Composable
fun GridScreen(vm: GalleryVM, s: Screen.Grid) {
    val actions = LocalActions.current
    val items = remember(vm.all, vm.store.favorites, vm.store.stories, vm.store.hidden) { s.source(vm) }
    val sel = remember { SelState() }
    MediaGrid(
        vm = vm,
        items = items,
        sel = sel,
        title = s.title,
        onBack = { vm.pop() },
        menu = { close ->
            MenuItem("Edit") { close(); sel.mode = true }
            MenuItem("Select all") {
                close()
                sel.mode = true
                sel.ids.clear()
                sel.ids.addAll(items.map { it.id })
            }
            MenuItem("Slideshow") { close(); if (items.isNotEmpty()) vm.push(Screen.Slideshow(items, 0)) }
        },
    )
}

private val SECTIONS = listOf(
    "Shot types" to listOf("Video", "Motion photo", "Selfie"),
    "People" to listOf("Faces", "Group photos"),
    "Expressions" to listOf("Happy", "Neutral", "Sad"),
)

@Composable
fun SearchScreen(vm: GalleryVM) {
    var q by remember { mutableStateOf("") }
    var chip by remember { mutableStateOf<String?>(null) }
    var cat by remember { mutableStateOf<String?>(null) }
    val sel = remember { SelState() }
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { focus.requestFocus() }
    val faces = vm.store.faces

    val results = remember(q, chip, cat, vm.visible, vm.store.tags, vm.store.favorites, faces) {
        if (q.isBlank() && chip == null && cat == null) {
            emptyList()
        } else {
            val k = q.trim().lowercase()
            vm.visible.filter { m ->
                val chipOk = when (chip) {
                    "Videos" -> m.isVideo
                    "Photos" -> !m.isVideo
                    "Screenshots" -> m.path.contains("screenshot", true) || m.bucket.contains("screenshot", true)
                    "Favorites" -> m.id in vm.store.favorites
                    else -> true
                }
                val catOk = cat == null || catMatch(cat!!, m, faces[m.id])
                val textOk = k.isEmpty() ||
                    m.name.lowercase().contains(k) ||
                    m.bucket.lowercase().contains(k) ||
                    (vm.store.tags[m.id] ?: emptyList()).any { it.lowercase().contains(k) } ||
                    Fmt.full(m.date).lowercase().contains(k)
                chipOk && catOk && textOk
            }
        }
    }

    // প্রতিটা category-র কভার ছবি আর সংখ্যা
    val catInfo = remember(vm.visible, faces) {
        SECTIONS.flatMap { it.second }.associateWith { c ->
            val list = vm.visible.filter { catMatch(c, it, faces[it.id]) }
            list.firstOrNull() to list.size
        }
    }
    val browsing = q.isBlank() && chip == null && cat == null

    Column(Modifier.fillMaxSize()) {
        if (!sel.mode) {
            Row(Modifier.fillMaxWidth().padding(end = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { vm.pop() }) { Icon(Icons.AutoMirrored.Filled.ArrowBack, null) }
                OutlinedTextField(
                    value = q,
                    onValueChange = { q = it },
                    singleLine = true,
                    placeholder = { Text("Search") },
                    shape = RoundedCornerShape(26.dp),
                    modifier = Modifier.weight(1f).focusRequester(focus),
                    trailingIcon = {
                        if (q.isNotEmpty()) IconButton(onClick = { q = "" }) { Icon(Icons.Default.Close, null) }
                    },
                )
            }
            LazyRow(Modifier.padding(horizontal = 12.dp)) {
                if (cat != null) {
                    item {
                        FilterChip(
                            selected = true,
                            onClick = { cat = null },
                            label = { Text("${cat} ✕") },
                            modifier = Modifier.padding(end = 8.dp),
                        )
                    }
                }
                items(listOf("Videos", "Photos", "Screenshots", "Favorites")) { c ->
                    FilterChip(
                        selected = chip == c,
                        onClick = { chip = if (chip == c) null else c },
                        label = { Text(c) },
                        modifier = Modifier.padding(end = 8.dp),
                    )
                }
            }
        }
        if (browsing) {
            LazyColumn(Modifier.fillMaxSize().padding(top = 8.dp)) {
                if (vm.scanTotal > 0 && vm.scanDone < vm.scanTotal) {
                    item {
                        Text(
                            "Analyzing pictures… ${vm.scanDone}/${vm.scanTotal}",
                            color = Color.Gray, fontSize = 12.sp,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                        )
                    }
                }
                for ((title, names) in SECTIONS) {
                    val shown = names.filter { (catInfo[it]?.second ?: 0) > 0 }
                    if (shown.isEmpty()) continue
                    item(key = "sec$title") {
                        Column(Modifier.padding(top = 12.dp)) {
                            Text(title, fontSize = 15.sp, modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp))
                            LazyRow(Modifier.padding(horizontal = 12.dp)) {
                                items(shown) { name ->
                                    val info = catInfo[name]
                                    Column(
                                        Modifier.padding(end = 14.dp).clickable { cat = name },
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                    ) {
                                        Box(Modifier.size(76.dp).clip(CircleShape).background(Color(0xFFDDDDDD))) {
                                            info?.first?.let {
                                                AsyncImage(it.uri, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                                            }
                                        }
                                        Text(name, fontSize = 12.sp, modifier = Modifier.padding(top = 4.dp))
                                        Text("${info?.second ?: 0}", fontSize = 11.sp, color = Color.Gray)
                                    }
                                }
                            }
                        }
                    }
                }
                item {
                    Text(
                        "Faces are detected on this phone only. People are not grouped by identity, and expressions (Happy / Neutral / Sad) are estimated from smiles.",
                        color = Color.Gray, fontSize = 11.sp,
                        modifier = Modifier.padding(16.dp),
                    )
                }
            }
        } else if (results.isEmpty() && !sel.mode) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("No results", color = Color.Gray)
            }
        } else {
            MediaGrid(vm, results, sel, "Search", onBack = null, topBar = false)
        }
    }
}

@Composable
fun TrashScreen(vm: GalleryVM) {
    val sel = remember { SelState() }
    MediaGrid(
        vm = vm,
        items = vm.trashed,
        sel = sel,
        title = "Trash",
        onBack = { vm.pop() },
        trash = true,
        header = {
            Text(
                "Items in the Trash are deleted automatically after about 30 days. Long-press to select.",
                color = Color.Gray, fontSize = 13.sp,
                modifier = Modifier.padding(16.dp),
            )
        },
        menu = { close ->
            MenuItem("Edit") { close(); sel.mode = true }
            MenuItem("Select all") {
                close()
                sel.mode = true
                sel.ids.clear()
                sel.ids.addAll(vm.trashed.map { it.id })
            }
        },
    )
}

@Composable
fun SettingsScreen(vm: GalleryVM) {
    val st = vm.store
    Column(Modifier.fillMaxSize()) {
        SimpleTop("Settings", vm)
        Column(Modifier.padding(horizontal = 20.dp, vertical = 8.dp)) {
            Text("Default grid columns", fontSize = 16.sp, modifier = Modifier.padding(top = 12.dp))
            Row(Modifier.padding(top = 8.dp)) {
                listOf(3, 4, 5).forEach { c ->
                    FilterChip(
                        selected = st.columns == c,
                        onClick = { st.setColumns(c) },
                        label = { Text("$c") },
                        modifier = Modifier.padding(end = 8.dp),
                    )
                }
            }
            Text("Slideshow interval", fontSize = 16.sp, modifier = Modifier.padding(top = 24.dp))
            Row(Modifier.padding(top = 8.dp)) {
                listOf(2, 3, 5, 8).forEach { c ->
                    FilterChip(
                        selected = st.slideshowSec == c,
                        onClick = { st.setSlideshow(c) },
                        label = { Text("${c}s") },
                        modifier = Modifier.padding(end = 8.dp),
                    )
                }
            }
            Text("About", fontSize = 16.sp, modifier = Modifier.padding(top = 28.dp))
            Text(
                "Gallery 1.0 – works fully offline. Favorites, tags and stories are stored only on this phone. No cloud sync.",
                color = Color.Gray, fontSize = 13.sp, modifier = Modifier.padding(top = 6.dp),
            )
        }
    }
}

@Composable
fun HideAlbumsScreen(vm: GalleryVM) {
    val albums = remember(vm.all) { vm.albums(true).filter { it.bucketId != -1L } }
    Column(Modifier.fillMaxSize()) {
        SimpleTop("Hide albums", vm)
        Text(
            "Select the albums to hide in Gallery.",
            color = Color.Gray, fontSize = 13.sp,
            modifier = Modifier.padding(start = 20.dp, bottom = 8.dp),
        )
        LazyColumn(Modifier.fillMaxSize()) {
            items(albums, key = { it.bucketId }) { a ->
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(Modifier.size(46.dp).clip(RoundedCornerShape(10.dp)).background(Color(0xFFDDDDDD))) {
                        a.items.firstOrNull()?.let {
                            AsyncImage(it.uri, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                        }
                    }
                    Column(Modifier.weight(1f).padding(start = 14.dp)) {
                        Text(a.name, fontSize = 16.sp)
                        Text("${a.items.size}", fontSize = 12.sp, color = Color.Gray)
                    }
                    Switch(checked = a.bucketId in vm.store.hidden, onCheckedChange = { vm.store.toggleHidden(a.bucketId) })
                }
            }
        }
    }
}

@Composable
fun SuggestedScreen(vm: GalleryVM) {
    val actions = LocalActions.current
    val days = remember(vm.visible) {
        vm.visible.filter { !it.isVideo }
            .groupBy { Fmt.day(it.date) }
            .filter { it.value.size >= 3 }
            .entries.take(15)
    }
    var gifFor by remember { mutableStateOf<List<MediaItem>?>(null) }
    Column(Modifier.fillMaxSize()) {
        SimpleTop("Suggested", vm)
        if (days.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("No suggestions", fontSize = 20.sp)
                    Text(
                        "New collages and GIFs made from your pictures will appear here.",
                        color = Color.Gray, fontSize = 13.sp, textAlign = TextAlign.Center,
                        modifier = Modifier.padding(32.dp),
                    )
                }
            }
        } else {
            LazyColumn(Modifier.fillMaxSize()) {
                items(days, key = { it.key.toString() }) { e ->
                    Row(
                        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(Modifier.size(72.dp).clip(RoundedCornerShape(14.dp)).background(Color(0xFFDDDDDD))) {
                            AsyncImage(e.value.first().uri, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                        }
                        Column(Modifier.weight(1f).padding(start = 14.dp)) {
                            Text(Fmt.dayLabel(e.key), fontSize = 16.sp)
                            Text("${e.value.size} pictures", fontSize = 12.sp, color = Color.Gray)
                            Row {
                                TextButton(onClick = { vm.push(Screen.Collage(e.value.take(6))) }) {
                                    Text("Collage", color = Accent)
                                }
                                TextButton(onClick = { gifFor = e.value.take(12) }) { Text("GIF", color = Accent) }
                            }
                        }
                    }
                }
            }
        }
    }
    gifFor?.let { list ->
        GifDialog({ gifFor = null }) { d ->
            gifFor = null
            actions.toast("Creating GIF…")
            actions.createGif(list, d) { ok ->
                actions.toast(if (ok) "GIF saved in Pictures/GIFs" else "Could not create GIF")
            }
        }
    }
}
