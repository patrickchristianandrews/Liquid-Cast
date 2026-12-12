package com.liquidcast.app;
import org.junit.Test;import static org.junit.Assert.*;import java.util.*;
public class LiquidTorrentSearchTest {
 static LiquidTorrentSearch.Hit hit(String name,String hash,int seeds,long bytes){LiquidTorrentSearch.Hit h=new LiquidTorrentSearch.Hit();h.title=name;h.hash=hash;h.seeds=seeds;h.size=bytes;return h;}
 @Test public void dedupAndSort(){LiquidTorrentSearch.Hit a=hit("Z","abcd",2,100),b=hit("A","ABCD",7,100),c=hit("B","efgh",-1,-1);List<LiquidTorrentSearch.Hit> unique=LiquidTorrentSearch.dedup(Arrays.asList(a,b,c));assertEquals(2,unique.size());assertEquals(b,LiquidTorrentSearch.sorted(unique,LiquidTorrentSearch.SEEDS).get(0));assertEquals(b,LiquidTorrentSearch.sorted(unique,LiquidTorrentSearch.SIZE).get(0));assertEquals(b,LiquidTorrentSearch.sorted(unique,LiquidTorrentSearch.TITLE).get(0));}
 @Test public void archiveRedirectPolicy(){assertTrue(TorrentCatalog.archiveTorrent("https://archive.org/download/sintel/sintel_archive.torrent"));assertFalse(TorrentCatalog.archiveTorrent("https://archive.org.evil.example/download/x/x.torrent"));assertFalse(TorrentCatalog.archiveTorrent("http://archive.org/download/x/x.torrent"));assertFalse(TorrentCatalog.archiveTorrent("https://archive.org/download/x/x.torrent?redirect=evil"));}
}
