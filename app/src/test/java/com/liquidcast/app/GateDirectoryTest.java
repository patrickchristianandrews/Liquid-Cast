package com.liquidcast.app;
import org.junit.Test;import static org.junit.Assert.*;import java.nio.charset.StandardCharsets;import java.util.*;
public class GateDirectoryTest {
 static String cfg(String ip){return "client\n dev tun\nproto udp\nremote "+ip+" 1194\ncipher AES-128-CBC\nauth SHA256\n<ca>\n-----BEGIN CERTIFICATE-----\nfixture\n-----END CERTIFICATE-----\n</ca>\n";}
 static String row(String ip,long speed,long ping,String profile){return "fixture,"+ip+",10,"+ping+","+speed+",Test,\"US\","+Base64.getEncoder().encodeToString(profile.getBytes(StandardCharsets.UTF_8))+"\n";}
 @Test public void ranksByAdvertisedSpeedAndLatency()throws Exception{String header="*vpn_servers\n#HostName,IP,Score,Ping,Speed,CountryLong,CountryShort,OpenVPN_ConfigData_Base64\n";List<GateDirectory.Server> r=GateDirectory.parse(header+row("8.8.8.8",20000000,100,cfg("8.8.8.8"))+row("1.1.1.1",100000000,20,cfg("1.1.1.1"))+row("192.168.1.1",999999999,1,cfg("192.168.1.1"))+"*\n");assertEquals(2,r.size());assertEquals("1.1.1.1",r.get(0).host);assertTrue(r.get(0).config.contains("remote-cert-tls server"));}
 @Test public void rejectsUnsafeProfiles()throws Exception{for(String bad:new String[]{cfg("8.8.8.8")+"up /tmp/script\n",cfg("8.8.8.8")+"plugin /tmp/x\n",cfg("127.0.0.1"),cfg("8.8.8.8").replace("<ca>","<evil>")})try{GateDirectory.profile(bad,"8.8.8.8");fail("Unsafe profile accepted");}catch(java.io.IOException expected){}}
 @Test public void canonicalizesDirectoryHostAndRejectsCompression()throws Exception{String raw=cfg("8.8.8.8").replace("8.8.8.8","sample.opengw.net")+"comp-lzo no\nreneg-sec 0\n";assertTrue(GateDirectory.profile(raw,"8.8.8.8","sample.opengw.net").contains("remote 8.8.8.8 1194"));try{GateDirectory.profile(cfg("8.8.8.8")+"comp-lzo yes\n","8.8.8.8");fail();}catch(java.io.IOException expected){}}
 @Test public void handlesQuotedFields(){assertEquals(Arrays.asList("one","two,three","four"),GateDirectory.csv("one,\"two,three\",four"));}
}
