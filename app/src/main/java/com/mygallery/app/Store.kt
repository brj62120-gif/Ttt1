package com.mygallery.app

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import org.json.JSONArray
import org.json.JSONObject

data class UserStory(val id: String, val title: String, val ids: List<Long>)

/** সব ডাটা শুধু ফোনের ভেতরে (SharedPreferences) থাকে। কোনো cloud sync নেই। */
class Store(ctx: Context) {
    private val sp = ctx.getSharedPreferences("gallery_store", Context.MODE_PRIVATE)

    private fun longSet(key: String): Set<Long> =
        (sp.getStringSet(key, emptySet()) ?: emptySet()).mapNotNull { it.toLongOrNull() }.toSet()

    var favorites by mutableStateOf(longSet("fav"))
        private set
    var hidden by mutableStateOf(longSet("hidden"))
        private set
    var pending by mutableStateOf((sp.getStringSet("pending", emptySet()) ?: emptySet()).toSet())
        private set
    var tags by mutableStateOf(readTags())
        private set
    var stories by mutableStateOf(readStories())
        private set
    var slideshowSec by mutableStateOf(sp.getInt("slide", 3))
        private set
    var columns by mutableStateOf(sp.getInt("cols", 4))
        private set
    var albumSort by mutableStateOf(sp.getInt("asort", 1))
        private set

    fun toggleFav(id: Long) {
        favorites = if (id in favorites) favorites - id else favorites + id
        sp.edit().putStringSet("fav", favorites.map { it.toString() }.toSet()).apply()
    }

    fun toggleHidden(bucketId: Long) {
        hidden = if (bucketId in hidden) hidden - bucketId else hidden + bucketId
        sp.edit().putStringSet("hidden", hidden.map { it.toString() }.toSet()).apply()
    }

    fun addPending(name: String) {
        pending = pending + name
        sp.edit().putStringSet("pending", pending).apply()
    }

    fun removePending(name: String) {
        if (name !in pending) return
        pending = pending - name
        sp.edit().putStringSet("pending", pending).apply()
    }

    fun addTag(ids: Collection<Long>, tag: String) {
        val m = tags.toMutableMap()
        for (id in ids) {
            val cur = m[id] ?: emptyList()
            if (tag !in cur) m[id] = cur + tag
        }
        tags = m
        saveTags()
    }

    fun removeTag(id: Long, tag: String) {
        val m = tags.toMutableMap()
        m[id] = (m[id] ?: emptyList()) - tag
        tags = m
        saveTags()
    }

    fun createStory(title: String): String {
        val id = "u" + System.currentTimeMillis()
        stories = stories + UserStory(id, title, emptyList())
        saveStories()
        return id
    }

    fun addToStory(storyId: String, ids: List<Long>) {
        stories = stories.map { if (it.id == storyId) it.copy(ids = (it.ids + ids).distinct()) else it }
        saveStories()
    }

    fun setSlideshow(sec: Int) {
        slideshowSec = sec
        sp.edit().putInt("slide", sec).apply()
    }

    @JvmName("updateColumns")
    fun setColumns(c: Int) {
        columns = c
        sp.edit().putInt("cols", c).apply()
    }

    var faces by mutableStateOf(readFaces())
        private set

    fun putFaces(m: Map<Long, FaceInfo>) {
        faces = faces + m
        sp.edit().putString(
            "faces",
            faces.entries.joinToString(";") { "${it.key}:${it.value.n}:${it.value.smile}:${it.value.area}" },
        ).apply()
    }

    private fun readFaces(): Map<Long, FaceInfo> {
        val out = HashMap<Long, FaceInfo>()
        try {
            val s = sp.getString("faces", "") ?: ""
            for (e in s.split(";")) {
                val p = e.split(":")
                if (p.size == 4) out[p[0].toLong()] = FaceInfo(p[1].toInt(), p[2].toInt(), p[3].toInt())
            }
        } catch (e: Exception) {
        }
        return out
    }

    @JvmName("updateAlbumSort")
    fun setAlbumSort(s: Int) {
        albumSort = s
        sp.edit().putInt("asort", s).apply()
    }

    private fun readTags(): Map<Long, List<String>> {
        val out = HashMap<Long, List<String>>()
        try {
            val o = JSONObject(sp.getString("tags", "{}") ?: "{}")
            for (k in o.keys()) {
                val a = o.getJSONArray(k)
                out[k.toLong()] = (0 until a.length()).map { a.getString(it) }
            }
        } catch (e: Exception) {
        }
        return out
    }

    private fun saveTags() {
        val o = JSONObject()
        for ((k, v) in tags) if (v.isNotEmpty()) o.put(k.toString(), JSONArray(v))
        sp.edit().putString("tags", o.toString()).apply()
    }

    private fun readStories(): List<UserStory> {
        val out = ArrayList<UserStory>()
        try {
            val a = JSONArray(sp.getString("stories", "[]") ?: "[]")
            for (i in 0 until a.length()) {
                val o = a.getJSONObject(i)
                val ids = o.getJSONArray("ids")
                out.add(
                    UserStory(
                        o.getString("id"), o.getString("title"),
                        (0 until ids.length()).map { ids.getLong(it) },
                    ),
                )
            }
        } catch (e: Exception) {
        }
        return out
    }

    private fun saveStories() {
        val a = JSONArray()
        for (s in stories) {
            a.put(
                JSONObject().put("id", s.id).put("title", s.title).put("ids", JSONArray(s.ids)),
            )
        }
        sp.edit().putString("stories", a.toString()).apply()
    }
}
