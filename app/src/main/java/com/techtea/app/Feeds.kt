package com.techtea.app

import android.text.Html
import android.util.Xml
import kotlinx.coroutines.*
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import org.xmlpull.v1.XmlPullParser
import java.io.File
import java.io.InputStream
import java.time.OffsetDateTime
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.concurrent.TimeUnit

data class Source(val name: String, val url: String, val ai: Boolean)
data class Item(val title: String, val link: String, val snippet: String, val source: String, val ai: Boolean, val time: Long)

// Edit this list to add or remove feeds. A feed that fails to load is skipped.
val SOURCES = listOf(
    Source("OpenAI", "https://openai.com/news/rss.xml", true),
    Source("DeepMind", "https://deepmind.google/blog/rss.xml", true),
    Source("Hugging Face", "https://huggingface.co/blog/feed.xml", true),
    Source("MIT Tech Review", "https://www.technologyreview.com/topic/artificial-intelligence/feed", true),
    Source("The Verge AI", "https://www.theverge.com/rss/ai-artificial-intelligence/index.xml", true),
    Source("The Verge", "https://www.theverge.com/rss/index.xml", false),
    Source("Ars Technica", "https://feeds.arstechnica.com/arstechnica/index", false),
    Source("TechCrunch", "https://techcrunch.com/feed/", false),
    Source("Wired", "https://www.wired.com/feed/rss", false),
)

object Repo {
    private val client = OkHttpClient.Builder().callTimeout(15, TimeUnit.SECONDS).build()

    suspend fun fetchAll(): List<Item> = coroutineScope {
        SOURCES.map { s -> async(Dispatchers.IO) { runCatching { fetch(s) }.getOrDefault(emptyList()) } }
            .awaitAll().flatten().sortedByDescending { it.time }
    }

    private fun fetch(s: Source): List<Item> {
        val req = Request.Builder().url(s.url).header("User-Agent", "TechTea/1.0").build()
        client.newCall(req).execute().use { r ->
            if (!r.isSuccessful) return emptyList()
            return parse(s, r.body!!.byteStream())
        }
    }

    private fun parse(s: Source, input: InputStream): List<Item> {
        val p = Xml.newPullParser(); p.setInput(input, null)
        val out = mutableListOf<Item>()
        var inItem = false; var t = ""; var l = ""; var d = ""; var dt = ""
        var e = p.eventType
        while (e != XmlPullParser.END_DOCUMENT) {
            if (e == XmlPullParser.START_TAG) when (p.name) {
                "item", "entry" -> { inItem = true; t = ""; l = ""; d = ""; dt = "" }
                "title" -> if (inItem) t = p.nextText()
                "link" -> if (inItem) {
                    val h = p.getAttributeValue(null, "href"); val x = p.nextText().trim()
                    if (h != null) { if (l.isEmpty()) l = h } else l = x
                }
                "description", "summary" -> if (inItem) d = p.nextText()
                "pubDate", "published", "updated" -> if (inItem && dt.isEmpty()) dt = p.nextText()
            } else if (e == XmlPullParser.END_TAG && (p.name == "item" || p.name == "entry")) {
                inItem = false
                if (t.isNotBlank() && l.startsWith("https://"))
                    out += Item(plain(t), l, plain(d).take(200), s.name, s.ai, time(dt))
            }
            e = p.next()
        }
        return out.take(30)
    }

    private fun plain(s: String) = Html.fromHtml(s, Html.FROM_HTML_MODE_COMPACT).toString().trim()

    private fun time(s: String): Long = runCatching {
        ZonedDateTime.parse(s.trim(), DateTimeFormatter.RFC_1123_DATE_TIME).toInstant().toEpochMilli()
    }.recoverCatching { OffsetDateTime.parse(s.trim()).toInstant().toEpochMilli() }.getOrDefault(0L)

    fun save(f: File, items: List<Item>) {
        val a = JSONArray()
        items.forEach { a.put(JSONObject().put("t", it.title).put("l", it.link).put("s", it.snippet)
            .put("n", it.source).put("a", it.ai).put("d", it.time)) }
        f.writeText(a.toString())
    }

    fun load(f: File): List<Item> = runCatching {
        val a = JSONArray(f.readText())
        (0 until a.length()).map { a.getJSONObject(it).let { o ->
            Item(o.getString("t"), o.getString("l"), o.getString("s"), o.getString("n"), o.getBoolean("a"), o.getLong("d")) } }
    }.getOrDefault(emptyList())
}
