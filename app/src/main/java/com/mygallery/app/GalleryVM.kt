package com.mygallery.app

import android.app.Application
import android.util.Size
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.google.android.gms.tasks.Tasks
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.face.FaceDetection
import com.google.mlkit.vision.face.FaceDetectorOptions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.max

class GalleryVM(app: Application) : AndroidViewModel(app) {
    val store = Store(app)

    var all by mutableStateOf<List<MediaItem>>(emptyList())
        private set
    var trashed by mutableStateOf<List<MediaItem>>(emptyList())
        private set
    var loaded by mutableStateOf(false)
        private set
    var hasPermission by mutableStateOf(false)

    var scanDone by mutableIntStateOf(0)
        private set
    var scanTotal by mutableIntStateOf(0)
        private set
    private var scanJob: Job? = null

    val stack = mutableStateListOf<Screen>()

    val visible: List<MediaItem> by derivedStateOf {
        val h = store.hidden
        all.filter { it.bucketId !in h }
    }

    fun reload() {
        viewModelScope.launch {
            val ctx = getApplication<Application>()
            val a = withContext(Dispatchers.IO) { MediaRepo.load(ctx, false) }
            val t = withContext(Dispatchers.IO) { MediaRepo.load(ctx, true) }
            all = a
            trashed = t
            loaded = true
            startScan()
        }
    }

    /** ফোনের ভেতরেই (offline) মুখ চিনে People / Expressions / Selfie সার্চের ডাটা বানায়। */
    private fun startScan() {
        if (scanJob?.isActive == true) return
        val todo = all.filter { !it.isVideo && it.id !in store.faces }
        if (todo.isEmpty()) return
        scanTotal = todo.size
        scanDone = 0
        val ctx = getApplication<Application>()
        scanJob = viewModelScope.launch(Dispatchers.Default) {
            val detector = FaceDetection.getClient(
                FaceDetectorOptions.Builder()
                    .setPerformanceMode(FaceDetectorOptions.PERFORMANCE_MODE_FAST)
                    .setClassificationMode(FaceDetectorOptions.CLASSIFICATION_MODE_ALL)
                    .build(),
            )
            var batch = HashMap<Long, FaceInfo>()
            for ((i, m) in todo.withIndex()) {
                val info = try {
                    val bmp = ctx.contentResolver.loadThumbnail(m.uri, Size(480, 480), null)
                    val faces = Tasks.await(detector.process(InputImage.fromBitmap(bmp, 0)))
                    var smile = -1
                    var area = 0
                    for (f in faces) {
                        val s: Float? = f.smilingProbability
                        if (s != null) smile = max(smile, (s * 100).toInt())
                        area = max(area, f.boundingBox.width() * 100 / bmp.width)
                    }
                    FaceInfo(faces.size, smile, area)
                } catch (e: Exception) {
                    FaceInfo(0, -1, 0)
                }
                batch[m.id] = info
                if (batch.size >= 25 || i == todo.lastIndex) {
                    val b = batch
                    batch = HashMap()
                    withContext(Dispatchers.Main) {
                        store.putFaces(b)
                        scanDone = i + 1
                    }
                }
            }
            detector.close()
        }
    }

    fun push(s: Screen) {
        stack.add(s)
    }

    fun pop() {
        if (stack.isNotEmpty()) stack.removeAt(stack.lastIndex)
    }

    fun albums(includeHidden: Boolean): List<Album> {
        val hidden = store.hidden
        val groups = all.groupBy { it.bucketId }
            .filter { includeHidden || it.key !in hidden }
            .map { (id, l) -> Album(id, l.first().bucket, l) }
        val extra = store.pending
            .filter { n -> groups.none { it.name == n } }
            .map { Album(-1L, it, emptyList()) }
        val list = groups + extra
        return when (store.albumSort) {
            0 -> list.sortedBy { it.name.lowercase() }
            2 -> list.sortedByDescending { it.items.size }
            else -> list.sortedByDescending { it.items.firstOrNull()?.date ?: Long.MAX_VALUE }
        }
    }
}
