package com.liquidcast.app;

import java.net.URI;
import java.util.*;
import java.util.regex.*;
import java.io.IOException;

/** Conservative HLS selection for Cast. Never changes segment timestamps or strips audio tracks. */
final class XCastHls {
    enum Format { UNKNOWN, TS, FMP4 }
    interface Fetch { String get(String url) throws IOException; }
    static final class Selection {
        final String url; final Format format; final boolean fixed;
        Selection(String u, Format f, boolean fixed) { url=u; format=f; this.fixed=fixed; }
    }
    static final Pattern ATTR=Pattern.compile("(?:^|,)([A-Z0-9-]+)=(\"[^\"]*\"|[^,]*)");
    static Map<String,String> attrs(String s) {
        Map<String,String> a=new HashMap<>();
        Matcher m=ATTR.matcher(s);
        while(m.find()) { String v=m.group(2); a.put(m.group(1),v.startsWith("\"")?v.substring(1,v.length()-1):v); }
        return a;
    }
    static String[] lines(String s) { return s.split("\\r?\\n"); }
    static long number(String s) { try { return Long.parseLong(s); } catch(Exception e) { return 0; } }
    static final class Variant {
        final String url; final long bandwidth; final int shortSide;
        Variant(String u,long b,int s){url=u;bandwidth=b;shortSide=s;}
    }
    static List<Variant> variants(String base,String manifest) {
        List<Variant> result=new ArrayList<>();
        String[] rows=lines(manifest);
        for(int i=0;i<rows.length;i++) {
            String line=rows[i].trim();
            if(!line.startsWith("#EXT-X-STREAM-INF:"))continue;
            Map<String,String> a=attrs(line.substring("#EXT-X-STREAM-INF:".length()));
            // A single child playlist must contain both audio and video. Preserve the master
            // for separate rendition groups, unknown codecs or non-AVC variants.
            String codecs=a.getOrDefault("CODECS","").toLowerCase(Locale.ROOT);
            if(a.containsKey("AUDIO")||a.containsKey("VIDEO")||a.containsKey("SUBTITLES")||
               a.containsKey("CLOSED-CAPTIONS")&&!"NONE".equals(a.get("CLOSED-CAPTIONS"))||
               !(codecs.contains("avc1.")||codecs.contains("avc3."))||!codecs.contains("mp4a."))continue;
            String[] dim=a.getOrDefault("RESOLUTION","").split("x");
            long bw=number(a.get("BANDWIDTH"));
            if(dim.length!=2||bw<=0||bw>3500000)continue;
            long w=number(dim[0]),h=number(dim[1]);
            if(w<=0||h<=0||Math.min(w,h)>720||Math.max(w,h)>1280)continue;
            if(i+1>=rows.length)continue;
            String ref=rows[i+1].trim();
            if(ref.isEmpty()||ref.startsWith("#"))continue;
            try {
                String url=URI.create(base).resolve(ref).toString();
                if(XBroadcast.playlist(url))result.add(new Variant(url,bw,(int)Math.min(w,h)));
            }catch(IllegalArgumentException ignored){}
        }
        result.sort((a,b)->{int r=Integer.compare(b.shortSide,a.shortSide);return r!=0?r:Long.compare(b.bandwidth,a.bandwidth);});
        return result;
    }
    static Format format(String manifest) {
        // Infer container only from an actual media playlist, not the master URL.
        boolean ts=false,mp4=false,map=false,unknown=false,segment=false,expect=false;
        for(String raw:lines(manifest)) {
            String line=raw.trim();
            if(line.startsWith("#EXT-X-STREAM-INF:"))return Format.UNKNOWN;
            if(line.startsWith("#EXT-X-MAP:"))map=true;
            if(line.startsWith("#EXTINF:")){expect=true;continue;}
            if(!expect||line.isEmpty()||line.startsWith("#"))continue;
            expect=false;segment=true;
            try {
                String path=URI.create(line).getPath();
                if(path==null){unknown=true;continue;}
                path=path.toLowerCase(Locale.ROOT);
                if(path.endsWith(".ts"))ts=true;
                else if(path.endsWith(".m4s")||path.endsWith(".mp4")||path.endsWith(".cmfv"))mp4=true;
                else unknown=true;
            }catch(Exception e){unknown=true;}
        }
        if(!segment||unknown||ts&&mp4)return Format.UNKNOWN;
        if(ts&&!map)return Format.TS;
        if(mp4&&map)return Format.FMP4;
        return Format.UNKNOWN;
    }
    static Selection select(String original,String master,boolean stable,Fetch fetch) {
        if(stable) {
            // Only probe one compatible candidate; failure leaves the original adaptive stream intact.
            List<Variant> candidates=variants(original,master);
            if(!candidates.isEmpty())try {
                Variant v=candidates.get(0);String child=fetch.get(v.url);
                Format f=format(child);
                if(f!=Format.UNKNOWN&&!child.contains("#EXT-X-ENDLIST"))
                    return new Selection(v.url,f,true);
            }catch(IOException ignored){}
        }
        return new Selection(original,format(master),false);
    }
}
