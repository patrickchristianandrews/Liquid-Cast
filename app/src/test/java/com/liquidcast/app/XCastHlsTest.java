package com.liquidcast.app;

import org.junit.Test;
import static org.junit.Assert.*;

public class XCastHlsTest {
    static final String BASE="https://video.pscp.tv/hls/master.m3u8?token=original";
    static final String TS="#EXTM3U\n#EXT-X-MEDIA-SEQUENCE:52\n#EXTINF:4,\n52.ts?token=a\n#EXT-X-DISCONTINUITY\n#EXTINF:4,\n53.ts?token=b\n";
    static final String MP4="#EXTM3U\n#EXT-X-MAP:URI=\"init.mp4\"\n#EXTINF:4,\n52.m4s\n";
    static final String A="#EXT-X-STREAM-INF:BANDWIDTH=2000000,RESOLUTION=1280x720,CODECS=\"avc1.64001f,mp4a.40.2\"";
    static final String MASTER="#EXTM3U\n"+A+"\n720/index.m3u8?token=a\n"+
        "#EXT-X-STREAM-INF:BANDWIDTH=600000,RESOLUTION=640x360,CODECS=\"avc1.42e01e,mp4a.40.2\"\n360/index.m3u8\n"+
        "#EXT-X-STREAM-INF:BANDWIDTH=5000000,RESOLUTION=1920x1080,CODECS=\"avc1.640028,mp4a.40.2\"\n1080.m3u8\n";
    @Test public void selectsCompatibleFixedRendition() {
        XCastHls.Selection s=XCastHls.select(BASE,MASTER,true,u->{assertEquals("https://video.pscp.tv/hls/720/index.m3u8?token=a",u);return TS;});
        assertTrue(s.fixed);assertEquals(XCastHls.Format.TS,s.format);assertTrue(s.url.endsWith("token=a"));
    }
    @Test public void automaticRetainsMaster() {
        XCastHls.Selection s=XCastHls.select(BASE,MASTER,false,u->{throw new AssertionError("No child probe");});
        assertEquals(BASE,s.url);assertFalse(s.fixed);assertEquals(XCastHls.Format.UNKNOWN,s.format);
    }
    @Test public void audioGroupsAndNonCdnRemainAdaptive() {
        String m="#EXTM3U\n"+A+",AUDIO=\"alternate\"\n720.m3u8\n"+A+"\nhttps://example.org/720.m3u8\n";
        XCastHls.Selection s=XCastHls.select(BASE,m,true,u->{throw new AssertionError("No child probe");});
        assertEquals(BASE,s.url);assertFalse(s.fixed);
    }
    @Test public void failedOrUnrecognizedChildFallsBack() {
        assertEquals(BASE,XCastHls.select(BASE,MASTER,true,u->{throw new java.io.IOException();}).url);
        assertEquals(BASE,XCastHls.select(BASE,MASTER,true,u->"#EXTM3U\n#EXTINF:4,\n52.unknown\n").url);
        assertEquals(BASE,XCastHls.select(BASE,MASTER,true,u->TS+"#EXT-X-ENDLIST\n").url);
    }
    @Test public void detectsOnlyUnambiguousFormats() {
        assertEquals(XCastHls.Format.TS,XCastHls.format(TS));
        assertEquals(XCastHls.Format.FMP4,XCastHls.format(MP4));
        assertEquals(XCastHls.Format.UNKNOWN,XCastHls.format(TS+"#EXTINF:4,\n54.m4s\n"));
        assertEquals(XCastHls.Format.UNKNOWN,XCastHls.format(MASTER));
        assertEquals(XCastHls.Format.UNKNOWN,XCastHls.format("#EXTM3U\n#EXTINF:4,\nsegment.aac\n"));
        XCastHls.Selection s=XCastHls.select(BASE,MP4,true,u->{throw new AssertionError("No child probe");});
        assertFalse(s.fixed);assertEquals(XCastHls.Format.FMP4,s.format);
    }
}
