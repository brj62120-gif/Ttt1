package com.mygallery.app

import android.content.ContentResolver
import android.content.ContentUris
import android.content.Context
import android.net.Uri
import android.os.Bundle
import android.provider.MediaStore
import android.provider.MediaStore.MediaColumns as MC
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

data class MediaItem(
    val id: Long,
    val uri: Uri,
    val name: String,
    val isVideo: Boolean,
    val mime: String,
    val date: Long,
    val added: Long,
    val size: Long,
    val width: Int,
    val height: Int,
    val duration: Long,
    val bucketId: Long,
    val bucket: String,
    val path: String,
)

data class Album(val bucketId: Long, val name: String, val items: List<MediaItem>)

data class Story(val id: String, val title: String, val range: String, val items: List<MediaItem>)

sealed interface Screen {
    class Viewer(val items: List<MediaItem>, val index: Int) : Screen
    class Collage(val items: List<MediaItem>) : Screen
    class Grid(val title: String, val source: (GalleryVM) -> List<MediaItem>) : Screen
    class Editor(val item: MediaItem) : Screen
    class Details(val item: MediaItem) : Screen
    class Slideshow(val items: List<MediaItem>, val start: Int) : Screen
    class Player(val item: MediaItem) : Screen
    data object Search : Screen
    data object Trash : Screen
    data object Settings : Screen
    data object HideAlbums : Screen
    data object Suggested : Screen
}

object Fmt {
    private val zone get() = ZoneId.systemDefault()
    private fun f(p: String) = DateTimeFormatter.ofPattern(p, Locale.ENGLISH)

    fun day(ms: Long): LocalDate = Instant.ofEpochMilli(ms).atZone(zone).toLocalDate()

    fun dayLabel(d: LocalDate): String {
        val today = LocalDate.now()
        return when {
            d == today -> "Today"
            d == today.minusDays(1) -> "Yesterday"
            d.year == today.year -> d.format(f("MMM d"))
            else -> d.format(f("MMM d, yyyy"))
        }
    }

    fun shortDay(ms: Long): String = day(ms).format(f("MMM d"))

    fun full(ms: Long): String = Instant.ofEpochMilli(ms).atZone(zone).format(f("MMMM d, yyyy h:mm a"))

    fun range(a: Long, b: Long): String {
        val x = day(a)
        val y = day(b)
        if (x == y) return x.format(f("MMM d, yyyy"))
        return if (x.year == y.year) x.format(f("MMM d")) + " – " + y.format(f("MMM d, yyyy"))
        else x.format(f("MMM d, yyyy")) + " – " + y.format(f("MMM d, yyyy"))
    }

    fun duration(ms: Long): String {
        val s = ms / 1000
        val h = s / 3600
        val m = (s % 3600) / 60
        val sec = s % 60
        return if (h > 0) "%d:%02d:%02d".format(h, m, sec) else "%d:%02d".format(m, sec)
    }

    fun size(b: Long): String = when {
        b >= 1024L * 1024 -> "%.2f MB".format(b / 1048576.0)
        b >= 1024 -> "%.2f KB".format(b / 1024.0)
        else -> "$b B"
    }
}

object MediaRepo {
    fun load(ctx: Context, trashed: Boolean): List<MediaItem> {
        val out = ArrayList<MediaItem>()
        val proj = arrayOf(
            MC._ID, MC.DISPLAY_NAME, MC.MIME_TYPE, MC.DATE_TAKEN, MC.DATE_MODIFIED, MC.DATE_ADDED,
            MC.SIZE, MC.WIDTH, MC.HEIGHT, MC.DURATION, MC.BUCKET_ID, MC.BUCKET_DISPLAY_NAME,
            MC.RELATIVE_PATH, MediaStore.Files.FileColumns.MEDIA_TYPE,
        )
        val args = Bundle().apply {
            putString(
                ContentResolver.QUERY_ARG_SQL_SELECTION,
                "${MediaStore.Files.FileColumns.MEDIA_TYPE} IN (1,3)",
            )
            putInt(
                MediaStore.QUERY_ARG_MATCH_TRASHED,
                if (trashed) MediaStore.MATCH_ONLY else MediaStore.MATCH_EXCLUDE,
            )
        }
        try {
            ctx.contentResolver.query(MediaStore.Files.getContentUri("external"), proj, args, null)?.use { c ->
                val iId = c.getColumnIndexOrThrow(MC._ID)
                val iName = c.getColumnIndexOrThrow(MC.DISPLAY_NAME)
                val iMime = c.getColumnIndexOrThrow(MC.MIME_TYPE)
                val iTaken = c.getColumnIndexOrThrow(MC.DATE_TAKEN)
                val iMod = c.getColumnIndexOrThrow(MC.DATE_MODIFIED)
                val iAdded = c.getColumnIndexOrThrow(MC.DATE_ADDED)
                val iSize = c.getColumnIndexOrThrow(MC.SIZE)
                val iW = c.getColumnIndexOrThrow(MC.WIDTH)
                val iH = c.getColumnIndexOrThrow(MC.HEIGHT)
                val iDur = c.getColumnIndexOrThrow(MC.DURATION)
                val iBid = c.getColumnIndexOrThrow(MC.BUCKET_ID)
                val iBucket = c.getColumnIndexOrThrow(MC.BUCKET_DISPLAY_NAME)
                val iPath = c.getColumnIndexOrThrow(MC.RELATIVE_PATH)
                val iType = c.getColumnIndexOrThrow(MediaStore.Files.FileColumns.MEDIA_TYPE)
                while (c.moveToNext()) {
                    val id = c.getLong(iId)
                    val video = c.getInt(iType) == 3
                    val taken = c.getLong(iTaken)
                    val mod = c.getLong(iMod)
                    val base = if (video) MediaStore.Video.Media.EXTERNAL_CONTENT_URI
                    else MediaStore.Images.Media.EXTERNAL_CONTENT_URI
                    out.add(
                        MediaItem(
                            id = id,
                            uri = ContentUris.withAppendedId(base, id),
                            name = c.getString(iName) ?: "",
                            isVideo = video,
                            mime = c.getString(iMime) ?: "",
                            date = if (taken > 0) taken else mod * 1000,
                            added = c.getLong(iAdded) * 1000,
                            size = c.getLong(iSize),
                            width = c.getInt(iW),
                            height = c.getInt(iH),
                            duration = c.getLong(iDur),
                            bucketId = c.getLong(iBid),
                            bucket = c.getString(iBucket) ?: "Other",
                            path = c.getString(iPath) ?: "",
                        ),
                    )
                }
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
        out.sortByDescending { it.date }
        return out
    }
}

fun duplicates(list: List<MediaItem>): List<MediaItem> =
    list.filter { it.size > 0 }
        .groupBy { Triple(it.size, it.width, it.height) }
        .values.filter { it.size > 1 }
        .flatten()
        .sortedByDescending { it.date }

fun buildStories(items: List<MediaItem>, user: List<UserStory>): List<Story> {
    val byId = items.associateBy { it.id }
    val out = ArrayList<Story>()
    for (u in user) {
        val its = u.ids.mapNotNull { byId[it] }.sortedByDescending { it.date }
        out.add(
            Story(
                u.id, u.title,
                if (its.isEmpty()) "No items" else Fmt.range(its.last().date, its.first().date),
                its,
            ),
        )
    }
    val asc = items.sortedBy { it.date }
    val clusters = ArrayList<List<MediaItem>>()
    var cur = ArrayList<MediaItem>()
    for (m in asc) {
        if (cur.isNotEmpty() && m.date - cur.last().date > 36L * 3600_000L) {
            clusters.add(cur)
            cur = ArrayList()
        }
        cur.add(m)
    }
    if (cur.isNotEmpty()) clusters.add(cur)
    for (c in clusters.filter { it.size >= 5 }.reversed()) {
        val first = c.first()
        out.add(
            Story(
                "auto${first.id}",
                "Story on " + Fmt.shortDay(first.date),
                Fmt.range(first.date, c.last().date),
                c.reversed(),
            ),
        )
    }
    return out
}

/** n = মুখের সংখ্যা, smile = সবচেয়ে বেশি হাসির % (-1 = জানা নেই), area = সবচেয়ে বড় মুখ ছবির প্রস্থের কত % */
data class FaceInfo(val n: Int, val smile: Int, val area: Int)

fun catMatch(cat: String, m: MediaItem, f: FaceInfo?): Boolean = when (cat) {
    "Video" -> m.isVideo
    "Motion photo" -> !m.isVideo && (m.name.contains("MVIMG", true) || m.name.contains("MOTION", true))
    "Selfie" -> !m.isVideo && (m.path.contains("selfie", true) || m.bucket.contains("selfie", true) ||
        (f != null && f.n == 1 && f.area >= 28))
    "Faces" -> f != null && f.n >= 1
    "Group photos" -> f != null && f.n >= 2
    "Happy" -> f != null && f.n >= 1 && f.smile >= 70
    "Neutral" -> f != null && f.n >= 1 && f.smile in 20..69
    "Sad" -> f != null && f.n >= 1 && f.smile in 0..19
    else -> false
}
