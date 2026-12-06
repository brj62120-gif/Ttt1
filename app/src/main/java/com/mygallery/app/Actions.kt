package com.mygallery.app

import android.app.Activity
import android.content.ContentValues
import android.content.Intent
import android.content.IntentSender
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.util.Size
import android.net.Uri
import android.provider.MediaStore
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.print.PrintHelper

/** ফাইল delete / move / copy / share / print ইত্যাদি সিস্টেম অ্যাকশন। */
class Actions(private val activity: ComponentActivity, private val vm: GalleryVM) {
    private var pendingCb: ((Boolean) -> Unit)? = null

    private val launcher = activity.registerForActivityResult(
        ActivityResultContracts.StartIntentSenderForResult(),
    ) { r ->
        val cb = pendingCb
        pendingCb = null
        cb?.invoke(r.resultCode == Activity.RESULT_OK)
    }

    private val cr get() = activity.contentResolver

    fun toast(s: String) = Toast.makeText(activity, s, Toast.LENGTH_SHORT).show()

    private fun ask(sender: IntentSender, done: (Boolean) -> Unit) {
        pendingCb = done
        launcher.launch(IntentSenderRequest.Builder(sender).build())
    }

    fun trash(items: List<MediaItem>, on: Boolean = true, done: (Boolean) -> Unit = {}) {
        if (items.isEmpty()) return
        ask(MediaStore.createTrashRequest(cr, items.map { it.uri }, on).intentSender) { ok ->
            if (ok) vm.reload()
            done(ok)
        }
    }

    fun deleteForever(items: List<MediaItem>, done: (Boolean) -> Unit = {}) {
        if (items.isEmpty()) return
        ask(MediaStore.createDeleteRequest(cr, items.map { it.uri }).intentSender) { ok ->
            if (ok) vm.reload()
            done(ok)
        }
    }

    private fun relFor(m: MediaItem, album: String) = (if (m.isVideo) "Movies/" else "Pictures/") + album

    fun moveTo(items: List<MediaItem>, album: String, done: (Boolean) -> Unit = {}) {
        if (items.isEmpty()) return
        ask(MediaStore.createWriteRequest(cr, items.map { it.uri }).intentSender) { ok ->
            if (!ok) {
                done(false)
            } else {
                Thread {
                    for (m in items) {
                        try {
                            val cv = ContentValues().apply {
                                put(MediaStore.MediaColumns.RELATIVE_PATH, relFor(m, album))
                            }
                            cr.update(m.uri, cv, null, null)
                        } catch (e: Exception) {
                        }
                    }
                    activity.runOnUiThread {
                        vm.store.removePending(album)
                        vm.reload()
                        toast("Moved")
                        done(true)
                    }
                }.start()
            }
        }
    }

    fun copyTo(items: List<MediaItem>, album: String, done: (Boolean) -> Unit = {}) {
        Thread {
            var n = 0
            for (m in items) {
                try {
                    val coll = if (m.isVideo) MediaStore.Video.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
                    else MediaStore.Images.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
                    val cv = ContentValues().apply {
                        put(MediaStore.MediaColumns.DISPLAY_NAME, m.name)
                        put(MediaStore.MediaColumns.MIME_TYPE, m.mime)
                        put(MediaStore.MediaColumns.RELATIVE_PATH, relFor(m, album))
                        put(MediaStore.MediaColumns.IS_PENDING, 1)
                    }
                    val dst = cr.insert(coll, cv) ?: continue
                    cr.openInputStream(m.uri)!!.use { i -> cr.openOutputStream(dst)!!.use { o -> i.copyTo(o) } }
                    cr.update(dst, ContentValues().apply { put(MediaStore.MediaColumns.IS_PENDING, 0) }, null, null)
                    n++
                } catch (e: Exception) {
                }
            }
            activity.runOnUiThread {
                vm.store.removePending(album)
                vm.reload()
                toast("Copied $n item(s)")
                done(n > 0)
            }
        }.start()
    }

    fun share(items: List<MediaItem>) {
        if (items.isEmpty()) return
        val i = if (items.size == 1) {
            Intent(Intent.ACTION_SEND).putExtra(Intent.EXTRA_STREAM, items[0].uri).setType(items[0].mime)
        } else {
            Intent(Intent.ACTION_SEND_MULTIPLE)
                .putParcelableArrayListExtra(Intent.EXTRA_STREAM, ArrayList<Uri>(items.map { it.uri }))
                .setType("*/*")
        }
        i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        activity.startActivity(Intent.createChooser(i, "Share"))
    }

    fun wallpaper(m: MediaItem) {
        try {
            val i = Intent(Intent.ACTION_ATTACH_DATA).setDataAndType(m.uri, "image/*")
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            activity.startActivity(Intent.createChooser(i, "Set as wallpaper"))
        } catch (e: Exception) {
            toast("Cannot set wallpaper")
        }
    }

    fun print(m: MediaItem) {
        try {
            PrintHelper(activity).apply { scaleMode = PrintHelper.SCALE_MODE_FIT }.printBitmap(m.name, m.uri)
        } catch (e: Exception) {
            toast("Cannot print this file")
        }
    }

    fun createGif(items: List<MediaItem>, delayMs: Int, done: (Boolean) -> Unit) {
        Thread {
            var ok = false
            try {
                val thumbs = items.filter { !it.isVideo }.take(30).mapNotNull {
                    try { cr.loadThumbnail(it.uri, Size(480, 480), null) } catch (e: Exception) { null }
                }
                if (thumbs.size >= 2) {
                    val w = thumbs[0].width
                    val h = thumbs[0].height
                    val cv = ContentValues().apply {
                        put(MediaStore.MediaColumns.DISPLAY_NAME, "GIF_${System.currentTimeMillis()}.gif")
                        put(MediaStore.MediaColumns.MIME_TYPE, "image/gif")
                        put(MediaStore.MediaColumns.RELATIVE_PATH, "Pictures/GIFs")
                        put(MediaStore.MediaColumns.IS_PENDING, 1)
                    }
                    val u = cr.insert(MediaStore.Images.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY), cv)!!
                    cr.openOutputStream(u)!!.buffered().use { os ->
                        val g = GifWriter(os, w, h)
                        for (t in thumbs) {
                            val fb = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
                            val c = Canvas(fb)
                            c.drawColor(Color.BLACK)
                            val s = maxOf(w.toFloat() / t.width, h.toFloat() / t.height)
                            val m = Matrix()
                            m.postScale(s, s)
                            m.postTranslate((w - t.width * s) / 2f, (h - t.height * s) / 2f)
                            c.drawBitmap(t, m, null)
                            val px = IntArray(w * h)
                            fb.getPixels(px, 0, w, 0, 0, w, h)
                            g.addFrame(px, delayMs)
                        }
                        g.finish()
                    }
                    cr.update(u, ContentValues().apply { put(MediaStore.MediaColumns.IS_PENDING, 0) }, null, null)
                    ok = true
                }
            } catch (e: Exception) {
                e.printStackTrace()
            }
            val result = ok
            activity.runOnUiThread {
                if (result) vm.reload()
                done(result)
            }
        }.start()
    }

    fun camera() {
        try {
            activity.startActivity(Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA))
        } catch (e: Exception) {
            toast("No camera app found")
        }
    }

    fun saveBitmap(
        bmp: Bitmap,
        baseName: String,
        folder: String = "Pictures/Edited",
        label: String = "edited",
        done: (Uri?) -> Unit,
    ) {
        Thread {
            var out: Uri? = null
            try {
                val cv = ContentValues().apply {
                    put(MediaStore.MediaColumns.DISPLAY_NAME, "${baseName}_${label}_${System.currentTimeMillis()}.jpg")
                    put(MediaStore.MediaColumns.MIME_TYPE, "image/jpeg")
                    put(MediaStore.MediaColumns.RELATIVE_PATH, folder)
                    put(MediaStore.MediaColumns.IS_PENDING, 1)
                }
                val u = cr.insert(MediaStore.Images.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY), cv)!!
                cr.openOutputStream(u)!!.use { bmp.compress(Bitmap.CompressFormat.JPEG, 95, it) }
                cr.update(u, ContentValues().apply { put(MediaStore.MediaColumns.IS_PENDING, 0) }, null, null)
                out = u
            } catch (e: Exception) {
            }
            val result = out
            activity.runOnUiThread {
                if (result != null) vm.reload()
                done(result)
            }
        }.start()
    }
}
