package com.liquidcast.app;
import org.junit.Test;import static org.junit.Assert.*;import java.util.*;import java.nio.charset.StandardCharsets;import org.json.JSONObject;
public class IntegrationFixturesTest {
 static final String HASH="0123456789abcdef0123456789abcdef01234567", ID="1234567890123456789";
 @Test public void nativeFeedAcceptsTorrentOnlyAndMagnet()throws Exception{
 String xml="<rss xmlns:torznab='http://torznab.com/schemas/2015/feed'><channel><item><title>Authorized film</title><enclosure url='https://example.org/download/42' type='application/x-bittorrent'/><torznab:attr name='seeders' value='7'/></item><item><title>Authorized episode</title><link>magnet:?xt=urn:btih:"+HASH+"</link><torznab:attr name='peers' value='3'/></item><item><title>No media</title><link>https://example.org/info</link></item></channel></rss>";
 List<TorrentFeed.Entry> entries=TorrentFeed.parse(xml.getBytes(StandardCharsets.UTF_8));assertEquals(2,entries.size());assertEquals("https://example.org/download/42",entries.get(0).file);assertEquals(7,entries.get(0).seeds);assertEquals(HASH,entries.get(1).hash);assertEquals(3,entries.get(1).peers);
 }
 @Test public void rejectsEntityAndNonMagnet()throws Exception{assertFalse(TorrentFeed.magnet("magnet:?other=xt=urn:btih:"+HASH));try{TorrentFeed.parse("<!DOCTYPE rss [<!ENTITY x SYSTEM 'file:///etc/passwd'>]><rss>&x;</rss>".getBytes(StandardCharsets.UTF_8));fail("unsafe XML");}catch(java.io.IOException expected){}}
 @Test public void publicIndexedLinksAreRestricted(){String html="<a href='https://x.com/news/status/"+ID+"'>video</a><a href='https://evil.example/status/"+ID+"'>bad</a><a href='https://twitter.com/news/status/"+ID+"'>duplicate</a>";assertEquals(Collections.singletonList(ID),XIndexedSearch.links(html,"https://html.duckduckgo.com/html/"));}
 @Test public void publicVideoResolverAcceptsOnlyAllowedMp4()throws Exception{JSONObject j=new JSONObject("{\"tweet\":{\"text\":\"Public video\",\"media\":{\"videos\":[{\"duration\":65,\"url\":\"https://video.twimg.com/ext_tw_video/123/720x720/clip.mp4\",\"variants\":[{\"url\":\"https://bad.example/video.mp4\"}]}]}}}");XPublicVideo.Video v=XPublicVideo.parse(ID,j);assertNotNull(v);assertEquals(65000,v.duration);assertEquals(1,v.variants.size());assertNull(XPublicVideo.parse(ID,new JSONObject("{\"tweet\":{\"media\":{\"videos\":[{\"url\":\"https://bad.example/a.mp4\"}]}}}")));}

 @Test public void broadcastLinksAreSeparateFromPosts()throws Exception{
 String id="1OyKAVQrgzwGb";assertEquals(id,XBroadcast.id("https://x.com/i/broadcasts/"+id+"?s=20"));assertNull(XBroadcast.id("https://x.com/news/status/1234567890123456789"));assertNull(XBroadcast.id("https://x.com.evil.example/i/broadcasts/"+id));assertNull(XBroadcast.id("https://x.com/i/broadcasts/"+id+"/other"));assertNull(XPublicVideo.id("https://x.com/i/broadcasts/"+id));
 JSONObject root=new JSONObject().put("data",new JSONObject().put("broadcast",new JSONObject().put("broadcast_id",id).put("state","RUNNING").put("media_key","13_123456").put("status","Public live broadcast")));XBroadcast.Broadcast b=XBroadcast.parse(id,root);assertTrue(b.live);assertEquals("13_123456",b.mediaKey);
 String url="https://prod-fastly-us-west-2.video.pscp.tv/Transcoding/v1/hls/test/master.m3u8?type=live";assertEquals(url,XBroadcast.stream(new JSONObject().put("source",new JSONObject().put("location",url))));assertFalse(XBroadcast.playlist("https://video.pscp.tv.evil.example/master.m3u8"));assertFalse(XBroadcast.playlist("https://x.com/i/live_video_stream/geoblocked/1"));
 }

 @Test public void downloadJournalRetainsSourceSelectionAndPause()throws Exception{
 DownloadJournal.Job j=new DownloadJournal.Job();j.id="12345678-1234-1234-1234-123456789abc";j.link="magnet:?xt=urn:btih:"+HASH;j.selected=2;j.paused=true;j.name="Example.mp4";j.destination="12345678-Example.mp4";DownloadJournal.Job restored=DownloadJournal.Job.from(j.json());assertEquals(j.id,restored.id);assertEquals(j.link,restored.link);assertEquals(2,restored.selected);assertTrue(restored.paused);assertEquals(j.destination,restored.destination);
 }

 @Test public void localRelaySupportsSeekingAndRejectsInvalidRanges(){
 MediaRange full=MediaRange.parse(null,100);assertEquals(0,full.start);assertEquals(99,full.end);assertFalse(full.partial);
 MediaRange part=MediaRange.parse("bytes=10-19",100);assertEquals(10,part.start);assertEquals(19,part.end);assertTrue(part.partial);
 assertEquals(90,MediaRange.parse("bytes=-10",100).start);assertEquals(99,MediaRange.parse("bytes=90-",100).end);
 assertEquals(99,MediaRange.parse("bytes=0-999",100).end);
 for(String bad:new String[]{"bytes=100-","bytes=8-2","bytes=-0","bytes=0-1,3-4","bytes=9999999999999999999999-"})try{MediaRange.parse(bad,100);fail("Expected 416 for "+bad);}catch(IllegalArgumentException expected){}
 }
 @Test public void recoveredCompletionRequiresExactSize()throws Exception{
 DownloadJournal.Job j=new DownloadJournal.Job();j.id="12345678-1234-1234-1234-123456789abc";j.expectedBytes=12;DownloadJournal.Job restored=DownloadJournal.Job.from(j.json());assertEquals(12,restored.expectedBytes);java.io.File f=java.io.File.createTempFile("liquid-completed",".mp4");try{try(java.io.RandomAccessFile out=new java.io.RandomAccessFile(f,"rw")){out.setLength(8);assertFalse(DownloadJournal.validCompleted(f,restored));out.setLength(12);assertTrue(DownloadJournal.validCompleted(f,restored));}}finally{f.delete();}
 }
}