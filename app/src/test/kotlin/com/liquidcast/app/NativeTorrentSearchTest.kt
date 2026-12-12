package com.liquidcast.app
import org.junit.Test
import org.junit.Assert.*
import org.junit.Assume.assumeTrue
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
class NativeTorrentSearchTest {
    private val hash="a".repeat(40)
    @Test fun upstreamJsonAndHandoff() {
        val csv=NativeTorrentSearch.searchWith("native_torrentscsv","Sintel",0) { url,_ ->
            assertTrue(url.contains("q=Sintel"))
            """{"torrents":[{"id":1,"name":"Sintel","infohash":"$hash","size_bytes":1048576,"seeders":4,"leechers":2,"created_unix":1600000000}]}"""
        }
        assertEquals(1,csv.size); assertEquals(hash,csv[0].hash); assertEquals(4,csv[0].seeds)
        assertEquals(1048576L,csv[0].size); assertTrue(TorrentFeed.magnet(csv[0].url))
        val knaben=NativeTorrentSearch.searchWith("native_knaben","Big Buck Bunny",1) { _,payload ->
            assertTrue(payload!!.contains("Big Buck Bunny"))
            """{"hits":[{"id":"1","title":"Big Buck Bunny","magnetUrl":"magnet:?xt=urn:btih:$hash","bytes":1048576,"seeders":8,"peers":1,"categoryId":[3000000]}]}"""
        }
        assertEquals(1,knaben.size); assertEquals(hash,knaben[0].hash)
        assertEquals(1,LiquidTorrentSearch.dedup(csv+knaben).size)
    }
    @Test fun upstreamHtmlAndLazyMagnet() {
        val page="https://linuxtracker.org/torrents/$hash/"
        val results=NativeTorrentSearch.searchWith("native_linuxtracker","Ubuntu",8) { _,_ ->
            """<table class="torrent-table"><tbody><tr><td class="torrent-name-cell"><a class="torrent-name" href="$page">Ubuntu</a></td><td></td><td>Jun 1, 2026</td><td>1 GB</td><td class="seeds"><strong>5</strong></td><td class="leeches"><strong>1</strong></td></tr></tbody></table>"""
        }
        assertEquals(1,results.size); assertEquals("native_linuxtracker",results[0].resolver)
        assertFalse(results[0].verifiedTorrent)
        val link=NativeTorrentSearch.resolveWith(results[0].resolver,results[0].page) { _,_ -> """<a href="magnet:?xt=urn:btih:$hash">Magnet</a>""" }
        assertEquals(hash,TorrentFeed.hash(link))
    }
    @Test fun liveAuthorizedSearchCoverage() {
        assumeTrue(System.getenv("LIQUID_LIVE_SEARCH")=="1")
        val ids=listOf("native_knaben","native_torrentscsv","native_linuxtracker","native_bitsearch","native_btdigg")
        val queries=listOf("Sintel","Big Buck Bunny","Ubuntu 24.04")
        val pool=Executors.newFixedThreadPool(8)
        try {
            val jobs=ids.flatMap { id -> queries.map { q -> Triple(id,q,pool.submit<List<LiquidTorrentSearch.Hit>> { NativeTorrentSearch.search(id,q,0) }) } }
            val hashes=mutableSetOf<String>(); val responsive=mutableSetOf<String>()
            for((id,q,f) in jobs) {
                try {
                    val rows=f.get(65,TimeUnit.SECONDS).filter { h -> q.split(" ").all { h.title.contains(it,ignoreCase=true) } }
                    println("LIVE_SEARCH $id | $q | relevant="+rows.size)
                    if(rows.isNotEmpty()) responsive.add(id)
                    for(h in rows) hashes.add(h.key())
                } catch(e:Exception) { println("LIVE_SEARCH $id | $q | unavailable: "+e.javaClass.simpleName); f.cancel(true) }
            }
            println("LIVE_SEARCH total unique="+hashes.size+" providers="+responsive.size)
            assertTrue("Need at least 10 relevant results from at least 2 providers",hashes.size>=10 && responsive.size>=2)
        } finally { pool.shutdownNow() }
    }
}
