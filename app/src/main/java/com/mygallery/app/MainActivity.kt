package com.mygallery.app

import android.Manifest
import android.app.Application
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import coil.ImageLoader
import coil.ImageLoaderFactory
import coil.decode.ImageDecoderDecoder
import coil.decode.VideoFrameDecoder

val LocalActions = staticCompositionLocalOf<Actions> { error("Actions not provided") }

class GalleryApp : Application(), ImageLoaderFactory {
    override fun newImageLoader(): ImageLoader =
        ImageLoader.Builder(this)
            .components {
                add(VideoFrameDecoder.Factory())
                add(ImageDecoderDecoder.Factory())
            }
            .build()
}

class MainActivity : ComponentActivity() {
    private val vm: GalleryVM by viewModels()
    private lateinit var actions: Actions

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        actions = Actions(this, vm)
        setContent {
            MaterialTheme(
                colorScheme = lightColorScheme(
                    primary = Color(0xFF222222),
                    background = Bg,
                    surface = Color.White,
                    surfaceContainer = Color.White,
                ),
            ) {
                CompositionLocalProvider(LocalActions provides actions) { Root(vm) }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        if (vm.hasPermission) vm.reload()
    }
}

@Composable
fun Root(vm: GalleryVM) {
    val ctx = LocalContext.current
    val perms = if (Build.VERSION.SDK_INT >= 33) {
        arrayOf(Manifest.permission.READ_MEDIA_IMAGES, Manifest.permission.READ_MEDIA_VIDEO)
    } else {
        arrayOf(Manifest.permission.READ_EXTERNAL_STORAGE)
    }

    fun granted() = perms.any { ContextCompat.checkSelfPermission(ctx, it) == PackageManager.PERMISSION_GRANTED }

    var ok by remember { mutableStateOf(granted()) }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        ok = granted()
    }
    LaunchedEffect(Unit) { if (!ok) launcher.launch(perms) }
    LaunchedEffect(ok) {
        vm.hasPermission = ok
        if (ok) vm.reload()
    }

    if (!ok) {
        Column(
            Modifier.fillMaxSize().background(Bg).padding(32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = androidx.compose.foundation.layout.Arrangement.Center,
        ) {
            Text("Gallery needs access to your photos and videos.", fontSize = 18.sp, textAlign = TextAlign.Center)
            Spacer(Modifier.height(20.dp))
            Button(onClick = { launcher.launch(perms) }) { Text("Allow access") }
        }
        return
    }

    BackHandler(enabled = vm.stack.isNotEmpty()) { vm.pop() }

    Box(Modifier.fillMaxSize()) {
        Home(vm)
        val top = vm.stack.lastOrNull()
        if (top != null) {
            Box(
                Modifier.fillMaxSize().background(Bg).pointerInput(Unit) { detectTapGestures { } },
            ) {
                when (top) {
                    is Screen.Viewer -> ViewerScreen(vm, top)
                    is Screen.Collage -> CollageScreen(vm, top)
                    is Screen.Grid -> GridScreen(vm, top)
                    is Screen.Editor -> EditorScreen(vm, top.item)
                    is Screen.Details -> DetailsScreen(vm, top.item)
                    is Screen.Slideshow -> SlideshowScreen(vm, top)
                    is Screen.Player -> PlayerScreen(vm, top.item)
                    Screen.Search -> SearchScreen(vm)
                    Screen.Trash -> TrashScreen(vm)
                    Screen.Settings -> SettingsScreen(vm)
                    Screen.HideAlbums -> HideAlbumsScreen(vm)
                    Screen.Suggested -> SuggestedScreen(vm)
                }
            }
        }
    }
}
