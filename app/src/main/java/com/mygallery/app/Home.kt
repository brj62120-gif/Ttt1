@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.mygallery.app

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage

@Composable
fun Home(vm: GalleryVM) {
    var tab by rememberSaveable { mutableIntStateOf(0) }
    val sel = remember { SelState() }
    Column(Modifier.fillMaxSize().background(Bg)) {
        Box(Modifier.weight(1f)) {
            when (tab) {
                0 -> PicturesTab(vm, sel)
                1 -> AlbumsTab(vm)
                else -> StoriesTab(vm)
            }
        }
        if (!sel.mode) {
            Row(Modifier.fillMaxWidth().height(56.dp), verticalAlignment = Alignment.CenterVertically) {
                listOf("Pictures", "Albums", "Stories").forEachIndexed { i, name ->
                    Box(
                        Modifier.weight(1f).fillMaxSize().clickable { tab = i },
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            name,
                            fontSize = 14.sp,
                            fontWeight = if (tab == i) FontWeight.Bold else FontWeight.Normal,
                            textDecoration = if (tab == i) TextDecoration.Underline else null,
                            color = if (tab == i) Color.Black else Color(0xFF666666),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun Shortcut(icon: ImageVector, label: String, onClick: () -> Unit) {
    Column(Modifier.clickable(onClick = onClick), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.size(46.dp).clip(CircleShape).background(Color(0xFFE6E6E6)), contentAlignment = Alignment.Center) {
            Icon(icon, null, tint = Color(0xFF333333))
        }
        Text(label, fontSize = 11.sp, modifier = Modifier.padding(top = 4.dp))
    }
}

@Composable
fun BigHeader(title: String, subtitle: String?, shortcuts: Boolean, vm: GalleryVM) {
    Column(
        Modifier.fillMaxWidth().padding(top = 28.dp, bottom = 14.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(title, fontSize = 30.sp, fontWeight = FontWeight.Light)
        if (subtitle != null) Text(subtitle, fontSize = 14.sp, color = Color.Gray, modifier = Modifier.padding(top = 4.dp))
        if (shortcuts) {
            Row(Modifier.padding(top = 22.dp), horizontalArrangement = Arrangement.spacedBy(22.dp)) {
                Shortcut(Icons.Default.Videocam, "Videos") {
                    vm.push(Screen.Grid("Videos") { v -> v.visible.filter { it.isVideo } })
                }
                Shortcut(Icons.Default.FavoriteBorder, "Favorites") {
                    vm.push(Screen.Grid("Favorites") { v -> v.visible.filter { it.id in v.store.favorites } })
                }
                Shortcut(Icons.Default.Schedule, "Recent") {
                    vm.push(
                        Screen.Grid("Recent") { v ->
                            val cutoff = System.currentTimeMillis() - 14L * 24 * 3600_000
                            v.visible.filter { it.added >= cutoff }
                        },
                    )
                }
                Shortcut(Icons.Default.AutoAwesome, "Suggested") { vm.push(Screen.Suggested) }
            }
        }
    }
}

@Composable
fun PicturesTab(vm: GalleryVM, sel: SelState) {
    val actions = LocalActions.current
    val items = vm.visible
    MediaGrid(
        vm = vm,
        items = items,
        sel = sel,
        title = "Pictures",
        onBack = null,
        header = { BigHeader("Pictures", null, true, vm) },
        menu = { close ->
            MenuItem("Camera") { close(); actions.camera() }
            MenuItem("Edit") { close(); sel.mode = true }
            MenuItem("Select all") {
                close()
                sel.mode = true
                sel.ids.clear()
                sel.ids.addAll(items.map { it.id })
            }
            MenuItem("Slideshow") { close(); if (items.isNotEmpty()) vm.push(Screen.Slideshow(items, 0)) }
            MenuItem("Create GIF") {
                close()
                sel.mode = true
                actions.toast("Select 2 or more pictures, then ⋮ > Create GIF")
            }
            MenuItem("Create collage") {
                close()
                sel.mode = true
                actions.toast("Select 2 or more pictures, then ⋮ > Create collage")
            }
            MenuItem("View duplicates") {
                close()
                vm.push(Screen.Grid("Duplicates") { v -> duplicates(v.visible) })
            }
            MenuItem("Trash") { close(); vm.push(Screen.Trash) }
            MenuItem("Settings") { close(); vm.push(Screen.Settings) }
        },
    )
}

@Composable
fun AlbumsTab(vm: GalleryVM) {
    val actions = LocalActions.current
    val store = vm.store
    val albums = remember(vm.all, store.hidden, store.pending, store.albumSort) { vm.albums(false) }
    val state = rememberLazyGridState()
    var dlg by remember { mutableIntStateOf(0) } // 1 = create album, 2 = sort

    Column(Modifier.fillMaxSize()) {
        TopBar(
            title = "Albums",
            showTitle = state.firstVisibleItemIndex > 0,
            onBack = null,
            onSearch = { vm.push(Screen.Search) },
            menu = { close ->
                MenuItem("Camera") { close(); actions.camera() }
                MenuItem("Sort") { close(); dlg = 2 }
                MenuItem("Create album") { close(); dlg = 1 }
                MenuItem("Hide or unhide albums") { close(); vm.push(Screen.HideAlbums) }
                MenuItem("Trash") { close(); vm.push(Screen.Trash) }
                MenuItem("Settings") { close(); vm.push(Screen.Settings) }
            },
        )
        LazyVerticalGrid(
            state = state,
            columns = GridCells.Fixed(3),
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.fillMaxSize(),
        ) {
            item(span = { GridItemSpan(maxLineSpan) }) { BigHeader("Albums", null, true, vm) }
            items(albums, key = { it.bucketId.toString() + it.name }) { a ->
                Column(
                    Modifier.clickable {
                        vm.push(Screen.Grid(a.name) { v -> v.all.filter { it.bucketId == a.bucketId } })
                    },
                ) {
                    Box(
                        Modifier.fillMaxWidth().height(100.dp).clip(RoundedCornerShape(18.dp))
                            .background(Color(0xFFDDDDDD)),
                    ) {
                        val cover = a.items.firstOrNull()
                        if (cover != null) {
                            AsyncImage(
                                model = cover.uri,
                                contentDescription = null,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize(),
                            )
                        }
                    }
                    Text(
                        a.name, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                    )
                    Text(
                        "${a.items.size}", fontSize = 11.sp, color = Color.Gray,
                        textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }
    }

    if (dlg == 1) {
        InputDialog("Create album", "Album name", { dlg = 0 }) {
            store.addPending(it)
            dlg = 0
        }
    }
    if (dlg == 2) {
        AlertDialog(
            onDismissRequest = { dlg = 0 },
            title = { Text("Sort albums") },
            text = {
                Column {
                    listOf("Name", "Recently updated", "Number of items").forEachIndexed { i, label ->
                        val value = when (i) { 0 -> 0; 1 -> 1; else -> 2 }
                        Row(
                            Modifier.fillMaxWidth().clickable { store.setAlbumSort(value); dlg = 0 },
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            RadioButton(selected = store.albumSort == value, onClick = { store.setAlbumSort(value); dlg = 0 })
                            Text(label)
                        }
                    }
                }
            },
            confirmButton = {},
            dismissButton = { TextButton(onClick = { dlg = 0 }) { Text("Cancel", color = Accent) } },
            containerColor = Color.White,
            shape = RoundedCornerShape(24.dp),
        )
    }
}

@Composable
fun StoriesTab(vm: GalleryVM) {
    val actions = LocalActions.current
    val store = vm.store
    val stories = remember(vm.visible, store.stories) { buildStories(vm.visible, store.stories) }
    val state = rememberLazyListState()
    var create by remember { mutableStateOf(false) }

    Column(Modifier.fillMaxSize()) {
        TopBar(
            title = "Stories",
            showTitle = state.firstVisibleItemIndex > 0,
            onBack = null,
            onSearch = { vm.push(Screen.Search) },
            menu = { close ->
                MenuItem("Camera") { close(); actions.camera() }
                MenuItem("Create story") { close(); create = true }
                MenuItem("Trash") { close(); vm.push(Screen.Trash) }
                MenuItem("Settings") { close(); vm.push(Screen.Settings) }
            },
        )
        LazyColumn(
            state = state,
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.fillMaxSize(),
        ) {
            item { BigHeader("Stories", "${stories.size} stories", false, vm) }
            items(stories, key = { it.id }) { s ->
                Box(
                    Modifier.fillMaxWidth().height(190.dp).clip(RoundedCornerShape(22.dp))
                        .background(Color(0xFF999999))
                        .clickable {
                            vm.push(
                                Screen.Grid(s.title) { v ->
                                    buildStories(v.visible, v.store.stories).firstOrNull { it.id == s.id }?.items
                                        ?: emptyList()
                                },
                            )
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    val cover = s.items.firstOrNull()
                    if (cover != null) {
                        AsyncImage(
                            model = cover.uri,
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                    Box(Modifier.fillMaxSize().background(Color(0x44000000)))
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(s.title, color = Color.White, fontSize = 19.sp)
                        Text(s.range, color = Color.White, fontSize = 12.sp)
                    }
                }
            }
        }
    }

    if (create) {
        InputDialog("Create story", "Story name", { create = false }) {
            store.createStory(it)
            create = false
        }
    }
}
