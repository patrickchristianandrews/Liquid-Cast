package com.liquidcast.app
import com.prajwalch.torrentsearch.domain.model.*
import com.prajwalch.torrentsearch.provider.*
import com.prajwalch.torrentsearch.providers.*
import com.prajwalch.torrentsearch.network.NetworkClient
import java.net.URLEncoder
import java.util.Locale
import kotlinx.coroutines.runBlocking
import org.json.JSONArray
import org.json.JSONObject
/** Adapter from pinned upstream TorrentSearch providers to Liquid Cast's downloader. */
internal object NativeTorrentSearch {
    private val categories = listOf(Category.All,Category.Movies,Category.Music,Category.Series,Category.Anime,Category.Books,Category.Games,Category.Other,Category.Apps)
    private fun providers(fixture: ((String,String?) -> String)? = null): List<SearchProvider> = listOf(
        Knaben(NetworkClient(setOf("api.knaben.org"),fixture)),
        TorrentsCSV(NetworkClient(setOf("torrents-csv.com","www.torrents-csv.com"),fixture)),
        LinuxTracker(NetworkClient(setOf("linuxtracker.org","www.linuxtracker.org"),fixture)),
        BitSearch(NetworkClient(setOf("bitsearch.to","www.bitsearch.to"),fixture)),
        BTDigg(NetworkClient(setOf("btdig.com","www.btdig.com"),fixture))
    )
    @JvmStatic fun catalog(): JSONArray = JSONArray().apply {
        for(p in providers()) {
            val supported = JSONArray()
            categories.forEachIndexed { i,c ->
                if(c == Category.All || c in p.supportedCategories) supported.put(LiquidTorrentSearch.CATEGORIES[i])
            }
            put(JSONObject().put("id","native_"+p.id).put("name",p.name).put("url",p.url)
                .put("categories",supported).put("installed",true).put("reviewed",true).put("native",true))
        }
    }
    @JvmStatic fun search(id: String, query: String, category: Int): ArrayList<LiquidTorrentSearch.Hit> = searchWith(id,query,category,null)
    internal fun searchWith(id: String, query: String, category: Int, fixture: ((String,String?) -> String)?): ArrayList<LiquidTorrentSearch.Hit> = runBlocking {
        val p = providers(fixture).first { "native_"+it.id == id }
        val cat = categories[category]
        if(cat != Category.All && cat !in p.supportedCategories) return@runBlocking arrayListOf()
        val q = if(p is Knaben) query else URLEncoder.encode(query,"UTF-8")
        val out = arrayListOf<LiquidTorrentSearch.Hit>()
        for(t in p.search(q,cat).take(300)) {
            if(t.isNSFW || t.name.isBlank()) continue
            val h = LiquidTorrentSearch.Hit()
            h.title = t.name.take(300)
            h.source = p.name
            h.license = "Confirm you have permission to download and share"
            h.page = t.detailsPageUrl?.takeIf { TorrentFeed.https(it) }.orEmpty()
            h.seeds = t.seeders?.toLong()?.coerceAtMost(Int.MAX_VALUE.toLong())?.toInt() ?: -1
            h.peers = t.peers?.toLong()?.coerceAtMost(Int.MAX_VALUE.toLong())?.toInt() ?: -1
            h.size = bytes(t.size)
            when(val m = t.magnetUri) {
                is MagnetUri.Available -> if(TorrentFeed.magnet(m.value)) h.url=m.value
                is MagnetUri.RequiresFetch -> if(p is MagnetUriProvider && TorrentFeed.https(m.url)) {
                    h.resolver=id
                    h.page=m.url
                }
            }
            if(h.url.isEmpty() && TorrentFeed.file(t.fileDownloadLink ?: "")) h.url=t.fileDownloadLink!!
            h.hash=TorrentFeed.hash(h.url)
            h.verifiedTorrent=h.url.isNotEmpty()
            if(h.verifiedTorrent || h.resolver.isNotEmpty()) out.add(h)
        }
        out
    }
    @JvmStatic fun resolve(id: String, url: String): String = resolveWith(id,url,null)
    internal fun resolveWith(id: String,url: String,fixture: ((String,String?) -> String)?): String = runBlocking {
        val p=providers(fixture).first { "native_"+it.id == id } as MagnetUriProvider
        p.getMagnetUri(url).also { require(TorrentFeed.magnet(it)) { "No valid magnet returned" } }
    }
    private fun bytes(size: String?): Long {
        val m=Regex("""^\s*(\d+(?:[.,]\d+)?)\s*([KMGTPE]?I?B)\s*$""",RegexOption.IGNORE_CASE).matchEntire(size ?: "") ?: return -1
        val n=m.groupValues[1].replace(',','.').toDoubleOrNull() ?: return -1
        val unit=m.groupValues[2].uppercase(Locale.ROOT).replace("I","")
        val exp=listOf("B","KB","MB","GB","TB","PB","EB").indexOf(unit)
        if(exp<0) return -1
        return (n*Math.pow(1024.0,exp.toDouble())).toLong()
    }
}
