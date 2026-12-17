package com.liquidcast.app;
import org.junit.Test;import static org.junit.Assert.*;
public class XLiveRelayTest {
 @Test public void preservesTimelineAndMapsUris()throws Exception {
  String base="https://video.pscp.tv/hls/live.m3u8";
  XLiveRelay.Session s=new XLiveRelay.Session();
  String key=s.register(base);
  String original="#EXTM3U\n#EXT-X-MEDIA-SEQUENCE:52\n#EXT-X-MAP:URI=\"init.mp4\"\n#EXTINF:4,\n52.m4s?token=a\n#EXT-X-DISCONTINUITY\n#EXTINF:4,\n53.m4s?token=b\n";
  String rewritten=XLiveRelay.rewrite(s,base,original);
  assertTrue(rewritten.contains("#EXT-X-MEDIA-SEQUENCE:52"));
  assertTrue(rewritten.contains("#EXT-X-DISCONTINUITY"));
  assertTrue(rewritten.contains("#EXT-X-MAP:URI=\""+s.register("https://video.pscp.tv/hls/init.mp4")+"\""));
  assertTrue(rewritten.contains(s.register("https://video.pscp.tv/hls/52.m4s?token=a")));
  for(int i=0;i<4200;i++)s.register("https://video.pscp.tv/hls/"+i+".ts");
  assertEquals(base,s.get(key));
 }
 @Test public void routesAlternateRenditions()throws Exception{
  XLiveRelay.Session s=new XLiveRelay.Session();
  String base="https://video.twimg.com/master.m3u8";
  String manifest="#EXTM3U\n#EXT-X-MEDIA:TYPE=AUDIO,GROUP-ID=\"audio\",URI=\"audio.m3u8\"\n#EXT-X-STREAM-INF:BANDWIDTH=1000000,AUDIO=\"audio\"\nvideo.m3u8\n";
  String output=XLiveRelay.rewrite(s,base,manifest);
  assertTrue(output.contains(s.register("https://video.twimg.com/audio.m3u8")));
  assertTrue(output.contains(s.register("https://video.twimg.com/video.m3u8")));
  assertTrue(output.contains("AUDIO=\"audio\""));
 }
 @Test public void ignoresReceiverQueryOnOptions()throws Exception {
  String route=XLiveRelay.register("https://video.pscp.tv/live.m3u8");java.io.ByteArrayOutputStream out=new java.io.ByteArrayOutputStream();assertTrue(XLiveRelay.serve(route+"?CMCD=abc","OPTIONS",null,out));assertTrue(out.toString("US-ASCII").startsWith("HTTP/1.1 204"));assertFalse(XLiveRelay.serve("unknown/key","OPTIONS",null,new java.io.ByteArrayOutputStream()));XLiveRelay.clear();
 }
 @Test(expected=java.io.IOException.class) public void rejectsUntrustedHosts()throws Exception {
  XLiveRelay.rewrite(new XLiveRelay.Session(),"https://video.pscp.tv/live.m3u8","#EXTM3U\n#EXTINF:4,\nhttps://evil.test/1.ts\n");
 }
}
