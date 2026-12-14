package nl.vanrooijen.nieuws

import android.text.Html
import android.util.Xml
import org.xmlpull.v1.XmlPullParser
import java.io.IOException
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URL
import java.time.Instant
import java.time.OffsetDateTime
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter

/** Haalt een feed op en leest RSS 2.0 en Atom (VRT gebruikt Atom). */
object FeedParser {

    // Lege namespace = RSS 2.0; de andere is Atom (VRT).
    private val KOP_NAMESPACES = setOf("", "http://www.w3.org/2005/Atom")

    fun haalOp(feed: Feed): List<FeedItem> {
        val verbinding = (URL(feed.url).openConnection() as HttpURLConnection).apply {
            connectTimeout = 15_000
            readTimeout = 15_000
            instanceFollowRedirects = true
            setRequestProperty("User-Agent", "Mozilla/5.0 (Linux; Android) Nieuwsoverzicht/0.1")
            setRequestProperty(
                "Accept",
                "application/rss+xml, application/atom+xml, application/xml, text/xml"
            )
        }
        try {
            val code = verbinding.responseCode
            if (code !in 200..299) throw IOException("HTTP $code")
            return verbinding.inputStream.use { lees(it, feed.bron) }
        } finally {
            verbinding.disconnect()
        }
    }

    fun lees(invoer: InputStream, bron: String): List<FeedItem> {
        val p = Xml.newPullParser()
        p.setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, true)
        p.setInput(invoer, null)   // tekenset uit de XML-kop

        val items = mutableListOf<FeedItem>()
        var inItem = false
        var titel: String? = null
        var link: String? = null
        var label: String? = null
        var datums = mutableListOf<Instant>()

        while (true) {
            val e = p.next()
            if (e == XmlPullParser.END_DOCUMENT) break
            when (e) {
                XmlPullParser.START_TAG -> when (p.name) {
                    "item", "entry" -> {
                        inItem = true
                        titel = null; link = null; label = null
                        datums = mutableListOf()
                    }
                    // Alleen de gewone kop: geen media:title e.d. uit andere namespaces.
                    "title" -> if (inItem && p.namespace in KOP_NAMESPACES) titel = leesTekst(p)
                    "link" -> if (inItem) {
                        val href = p.getAttributeValue(null, "href")
                        if (href != null) {
                            // Atom: neem rel="alternate" (of geen rel); sla "self" en "enclosure" over.
                            val rel = p.getAttributeValue(null, "rel")
                            if (rel == "alternate" || (rel == null && link == null)) link = href
                        } else {
                            val t = leesTekst(p).trim()
                            if (t.isNotEmpty()) link = t
                        }
                    }
                    // RSS: pubDate of dc:date. Atom: published en updated.
                    // Bij Atom nemen we de laatste van de twee, zodat bijgewerkte
                    // liveblogs (oude published, recente updated) niet wegvallen.
                    "pubDate", "date", "published", "updated" ->
                        if (inItem) parseDatum(leesTekst(p))?.let { datums.add(it) }
                    "nstag" -> if (inItem) {
                        val t = leesTekst(p).trim()
                        if (t.isNotEmpty()) label = t
                    }
                }
                XmlPullParser.END_TAG -> if (p.name == "item" || p.name == "entry") {
                    inItem = false
                    val t = titel?.let { schoon(it) }
                    val l = link?.trim()
                    val d = datums.maxOrNull()
                    if (!t.isNullOrBlank() && !l.isNullOrBlank() && d != null) {
                        items.add(FeedItem(t, l, d, label, bron))
                    }
                }
            }
        }
        return items
    }

    /** Leest alle tekst tot de bijbehorende eindtag, ook als er kindelementen in zitten. */
    private fun leesTekst(p: XmlPullParser): String {
        val sb = StringBuilder()
        var diepte = 1
        while (diepte > 0) {
            when (p.next()) {
                XmlPullParser.TEXT -> sb.append(p.text)
                XmlPullParser.START_TAG -> diepte++
                XmlPullParser.END_TAG -> diepte--
                XmlPullParser.END_DOCUMENT -> return sb.toString()
            }
        }
        return sb.toString()
    }

    /** Haalt HTML-codes (zoals &ntilde; bij PBS) en tags uit de kop. */
    private fun schoon(t: String): String =
        Html.fromHtml(t, Html.FROM_HTML_MODE_LEGACY).toString()
            .replace(Regex("\\s+"), " ")
            .trim()

    /** RFC 822 (RSS, ook met dag zonder voorloopnul) en ISO 8601 (Atom). */
    fun parseDatum(tekst: String): Instant? {
        val s = tekst.trim()
        if (s.isEmpty()) return null
        runCatching { return Instant.parse(s) }
        runCatching { return OffsetDateTime.parse(s).toInstant() }
        runCatching { return ZonedDateTime.parse(s, DateTimeFormatter.RFC_1123_DATE_TIME).toInstant() }
        return null
    }
}
