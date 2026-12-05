package com.antenna.radar.data

import com.antenna.radar.model.AntennaPaper
import com.antenna.radar.model.YearlyCount
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import org.xmlpull.v1.XmlPullParser
import org.xmlpull.v1.XmlPullParserFactory
import java.io.StringReader
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

class ScientificApiClient {

    private val client = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(25, TimeUnit.SECONDS)
        .build()

    suspend fun searchOpenAlex(
        query: String,
        yearFrom: Int,
        yearTo: Int,
        perPage: Int = 25
    ): Pair<List<AntennaPaper>, List<YearlyCount>> = withContext(Dispatchers.IO) {
        val encoded = URLEncoder.encode(query, "UTF-8")
        val worksUrl = "https://api.openalex.org/works?search=$encoded" +
            "&filter=publication_year:$yearFrom-$yearTo" +
            "&sort=publication_year:desc,cited_by_count:desc&per-page=$perPage"

        val papers = mutableListOf<AntennaPaper>()
        val req = Request.Builder()
            .url(worksUrl)
            .header("User-Agent", "MicrowaveAntennaRadar/1.0")
            .build()

        client.newCall(req).execute().use { resp ->
            val body = resp.body?.string().orEmpty()
            if (resp.isSuccessful && body.isNotBlank()) {
                val root = JSONObject(body)
                val results = root.optJSONArray("results")
                if (results != null) {
                    for (i in 0 until results.length()) {
                        val item = results.getJSONObject(i)
                        val id = item.optString("id", "oa_$i")
                        val title = item.optString("title", "Без названия")
                        val year = item.optInt("publication_year", 2026)
                        val citedBy = item.optInt("cited_by_count", 0)
                        val doi = item.optString("doi", "").ifBlank { id }
                        val venue = item.optJSONObject("primary_location")
                            ?.optJSONObject("source")
                            ?.optString("display_name", "OpenAlex")
                            ?: "OpenAlex"

                        val authorsArr = item.optJSONArray("authorships")
                        val authors = buildString {
                            if (authorsArr != null) {
                                val maxA = minOf(3, authorsArr.length())
                                for (a in 0 until maxA) {
                                    val name = authorsArr.getJSONObject(a)
                                        .optJSONObject("author")
                                        ?.optString("display_name", "")
                                    if (!name.isNullOrBlank()) {
                                        if (isNotEmpty()) append(", ")
                                        append(name)
                                    }
                                }
                                if (authorsArr.length() > 3) append(" et al.")
                            }
                        }.ifBlank { "Авторы не указаны" }

                        val abstractText = reconstructAbstract(item.optJSONObject("abstract_inverted_index"))
                        val raw = AntennaPaper(
                            id = id,
                            title = title,
                            authors = authors,
                            year = year,
                            source = "OpenAlex",
                            venue = venue,
                            doiUrl = doi,
                            abstractText = abstractText,
                            citedByCount = citedBy
                        )
                        papers.add(RegexParameterExtractor.enrich(raw))
                    }
                }
            }
        }

        val trendUrl = "https://api.openalex.org/works?search=$encoded" +
            "&filter=publication_year:$yearFrom-$yearTo&group_by=publication_year"
        val trends = mutableListOf<YearlyCount>()
        val trendReq = Request.Builder()
            .url(trendUrl)
            .header("User-Agent", "MicrowaveAntennaRadar/1.0")
            .build()

        client.newCall(trendReq).execute().use { resp ->
            val body = resp.body?.string().orEmpty()
            if (resp.isSuccessful && body.isNotBlank()) {
                val root = JSONObject(body)
                val groups = root.optJSONArray("group_by")
                if (groups != null) {
                    for (i in 0 until groups.length()) {
                        val g = groups.getJSONObject(i)
                        val y = g.optString("key", "").toIntOrNull()
                        val c = g.optInt("count", 0)
                        if (y != null && y in yearFrom..yearTo) {
                            trends.add(YearlyCount(y, c))
                        }
                    }
                }
            }
        }

        papers to trends.sortedBy { it.year }
    }

    suspend fun searchArxiv(query: String, maxResults: Int = 15): List<AntennaPaper> = withContext(Dispatchers.IO) {
        val encoded = URLEncoder.encode("all:$query", "UTF-8")
        val url = "https://export.arxiv.org/api/query?search_query=$encoded&start=0&max_results=$maxResults&sortBy=submittedDate&sortOrder=descending"
        val req = Request.Builder().url(url).build()
        val list = mutableListOf<AntennaPaper>()

        client.newCall(req).execute().use { resp ->
            val xml = resp.body?.string().orEmpty()
            if (!resp.isSuccessful || xml.isBlank()) return@withContext emptyList()

            val factory = XmlPullParserFactory.newInstance()
            val parser = factory.newPullParser()
            parser.setInput(StringReader(xml))

            var eventType = parser.eventType
            var inEntry = false
            var tag = ""
            var id = ""
            var title = ""
            var summary = ""
            var published = ""
            val authors = mutableListOf<String>()

            while (eventType != XmlPullParser.END_DOCUMENT) {
                when (eventType) {
                    XmlPullParser.START_TAG -> {
                        tag = parser.name
                        if (tag == "entry") {
                            inEntry = true
                            id = ""; title = ""; summary = ""; published = ""; authors.clear()
                        }
                    }
                    XmlPullParser.TEXT -> {
                        if (inEntry) {
                            val text = parser.text.trim()
                            when (tag) {
                                "id" -> if (id.isEmpty()) id = text
                                "title" -> title += " " + text
                                "summary" -> summary += " " + text
                                "published" -> if (published.isEmpty()) published = text
                                "name" -> authors.add(text)
                            }
                        }
                    }
                    XmlPullParser.END_TAG -> {
                        if (parser.name == "entry" && inEntry) {
                            inEntry = false
                            val year = published.take(4).toIntOrNull() ?: 2026
                            val paper = AntennaPaper(
                                id = id.ifBlank { "arxiv_${list.size}" },
                                title = title.replace(Regex("\\s+"), " ").trim(),
                                authors = authors.take(3).joinToString(", ").ifBlank { "arXiv" },
                                year = year,
                                source = "arXiv",
                                venue = "arXiv Preprint",
                                doiUrl = id,
                                abstractText = summary.replace(Regex("\\s+"), " ").trim(),
                                citedByCount = 0
                            )
                            list.add(RegexParameterExtractor.enrich(paper))
                        }
                        tag = ""
                    }
                }
                eventType = parser.next()
            }
        }
        list
    }

    suspend fun searchCrossref(query: String, yearFrom: Int, yearTo: Int, rows: Int = 15): List<AntennaPaper> = withContext(Dispatchers.IO) {
        val encoded = URLEncoder.encode(query, "UTF-8")
        val url = "https://api.crossref.org/works?query=$encoded&filter=from-pub-date:$yearFrom-01-01,until-pub-date:$yearTo-12-31&rows=$rows&sort=published&order=desc"
        val req = Request.Builder().url(url).build()
        val list = mutableListOf<AntennaPaper>()

        client.newCall(req).execute().use { resp ->
            val body = resp.body?.string().orEmpty()
            if (!resp.isSuccessful || body.isBlank()) return@withContext emptyList()
            val items = JSONObject(body).optJSONObject("message")?.optJSONArray("items") ?: return@withContext emptyList()
            for (i in 0 until items.length()) {
                val item = items.getJSONObject(i)
                val doi = item.optString("DOI", "")
                val title = item.optJSONArray("title")?.optString(0, "Без названия") ?: "Без названия"
                val venue = item.optJSONArray("container-title")?.optString(0, "Crossref") ?: "Crossref"
                val year = item.optJSONObject("published")?.optJSONArray("date-parts")?.optJSONArray(0)?.optInt(0, 2026) ?: 2026
                val cited = item.optInt("is-referenced-by-count", 0)
                val abstractRaw = item.optString("abstract", "").replace(Regex("<[^>]+>"), " ").trim()
                val raw = AntennaPaper(
                    id = "cr_$doi",
                    title = title,
                    authors = "Crossref Metadata",
                    year = year,
                    source = "Crossref",
                    venue = venue,
                    doiUrl = if (doi.isNotBlank()) "https://doi.org/$doi" else "",
                    abstractText = abstractRaw,
                    citedByCount = cited
                )
                list.add(RegexParameterExtractor.enrich(raw))
            }
        }
        list
    }

    private fun reconstructAbstract(inverted: JSONObject?): String {
        if (inverted == null) return ""
        val map = sortedMapOf<Int, String>()
        val keys = inverted.keys()
        while (keys.hasNext()) {
            val word = keys.next()
            val positions = inverted.optJSONArray(word) ?: continue
            for (i in 0 until positions.length()) {
                map[positions.getInt(i)] = word
            }
        }
        return map.values.joinToString(" ")
    }
}
