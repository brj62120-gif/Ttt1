package com.mygallery.app

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

val Bg = Color(0xFFF6F6F6)
val Accent = Color(0xFF2F7BF5)

@Composable
fun ConfirmDialog(text: String, confirm: String, onDismiss: () -> Unit, onConfirm: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        text = { Text(text, fontSize = 17.sp) },
        confirmButton = { TextButton(onClick = onConfirm) { Text(confirm, color = Accent) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel", color = Accent) } },
        containerColor = Color.White,
        shape = RoundedCornerShape(24.dp),
    )
}

@Composable
fun InputDialog(title: String, hint: String, onDismiss: () -> Unit, onOk: (String) -> Unit) {
    var t by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            OutlinedTextField(
                value = t,
                onValueChange = { t = it },
                singleLine = true,
                placeholder = { Text(hint) },
            )
        },
        confirmButton = { TextButton(onClick = { if (t.isNotBlank()) onOk(t.trim()) }) { Text("OK", color = Accent) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel", color = Accent) } },
        containerColor = Color.White,
        shape = RoundedCornerShape(24.dp),
    )
}

@Composable
fun AlbumPickerDialog(vm: GalleryVM, onPick: (String) -> Unit, onDismiss: () -> Unit) {
    var create by remember { mutableStateOf(false) }
    val albums = remember(vm.all, vm.store.pending) { vm.albums(true) }
    if (create) {
        InputDialog("Create album", "Album name", { create = false }) { onPick(it) }
        return
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Select album") },
        text = {
            LazyColumn {
                item {
                    Text(
                        "+  Create album",
                        color = Accent,
                        fontSize = 16.sp,
                        modifier = Modifier.fillMaxWidth().clickable { create = true }.padding(vertical = 12.dp),
                    )
                }
                items(albums, key = { it.bucketId.toString() + it.name }) { a ->
                    Row(
                        Modifier.fillMaxWidth().clickable { onPick(a.name) }.padding(vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(a.name, fontSize = 16.sp)
                        Text("${a.items.size}", fontSize = 13.sp, color = Color.Gray)
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel", color = Accent) } },
        containerColor = Color.White,
        shape = RoundedCornerShape(24.dp),
    )
}

@Composable
fun StoryPickerDialog(vm: GalleryVM, onPick: (String) -> Unit, onDismiss: () -> Unit) {
    var create by remember { mutableStateOf(false) }
    val stories = vm.store.stories
    if (create) {
        InputDialog("Create story", "Story name", { create = false }) { name ->
            onPick(vm.store.createStory(name))
        }
        return
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add to story") },
        text = {
            LazyColumn {
                item {
                    Text(
                        "+  Create story",
                        color = Accent,
                        fontSize = 16.sp,
                        modifier = Modifier.fillMaxWidth().clickable { create = true }.padding(vertical = 12.dp),
                    )
                }
                items(stories, key = { it.id }) { s ->
                    Text(
                        s.title,
                        fontSize = 16.sp,
                        modifier = Modifier.fillMaxWidth().clickable { onPick(s.id) }.padding(vertical = 12.dp),
                    )
                }
            }
        },
        confirmButton = {},
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel", color = Accent) } },
        containerColor = Color.White,
        shape = RoundedCornerShape(24.dp),
    )
}

@Composable
fun GifDialog(onDismiss: () -> Unit, onPick: (Int) -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Create GIF") },
        text = {
            LazyColumn {
                items(listOf("Fast" to 300, "Normal" to 600, "Slow" to 1000)) { (label, ms) ->
                    Text(
                        label,
                        fontSize = 16.sp,
                        modifier = Modifier.fillMaxWidth().clickable { onPick(ms) }.padding(vertical = 12.dp),
                    )
                }
            }
        },
        confirmButton = {},
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel", color = Accent) } },
        containerColor = Color.White,
        shape = RoundedCornerShape(24.dp),
    )
}
