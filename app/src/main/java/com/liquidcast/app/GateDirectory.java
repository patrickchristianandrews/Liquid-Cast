package com.liquidcast.app;

import java.io.*;import java.nio.charset.StandardCharsets;import java.util.*;
/** HTTPS VPN Gate directory; accepts only bounded, self-contained client profiles. */
final class GateDirectory {
 static final String URL="https://www.vpngate.net/api/iphone/";
 static final class Server {final String host,country,config;final long speed,ping,score;Server(String h,String c,String p,long s,long l,long k){host=h;country=c;config=p;speed=s;ping=l;score=k;}}
 static long number(String s){try{return Long.parseLong(s.trim());}catch(Exception e){return -1;}}
 static boolean publicV4(String s){String[] a=s.split("\\.",-1);if(a.length!=4)return false;int[] n=new int[4];for(int i=0;i<4;i++){if(!a[i].matches("0|[1-9][0-9]{0,2}"))return false;n[i]=Integer.parseInt(a[i]);if(n[i]>255)return false;}return n[0]>0&&n[0]<224&&n[0]!=10&&n[0]!=127&&!(n[0]==169&&n[1]==254)&&!(n[0]==172&&n[1]>=16&&n[1]<=31)&&!(n[0]==192&&n[1]==168)&&!(n[0]==100&&n[1]>=64&&n[1]<=127)&&!(n[0]==198&&(n[1]==18||n[1]==19))&&!(n[0]==192&&n[1]==0)&&!(n[0]==198&&n[1]==51&&n[2]==100)&&!(n[0]==203&&n[1]==0&&n[2]==113);}
 static List<String> csv(String line){List<String> out=new ArrayList<>();StringBuilder b=new StringBuilder();boolean quoted=false;for(int i=0;i<line.length();i++){char ch=line.charAt(i);if(ch=='"'){if(quoted&&i+1<line.length()&&line.charAt(i+1)=='"'){b.append('"');i++;}else quoted=!quoted;}else if(ch==','&&!quoted){out.add(b.toString());b.setLength(0);}else b.append(ch);}if(quoted)return Collections.emptyList();out.add(b.toString());return out;}
 static String profile(String raw,String ip)throws IOException{return profile(raw,ip,"");}
 static String profile(String raw,String ip,String host)throws IOException{
 if(!publicV4(ip)||raw.length()>100000||raw.indexOf('\0')>=0)throw new IOException("Invalid profile");
 StringBuilder b=new StringBuilder("client\ndev tun\nnobind\npersist-key\npersist-tun\nverb 3\nremote-cert-tls server\ntls-version-min 1.2\nconnect-retry-max 1\nconnect-timeout 12\nresolv-retry 0\nauth-nocache\n");
 String block="";boolean ca=false,remote=false,proto=false;Set<String> tags=new HashSet<>();String transport="udp";StringBuilder remotes=new StringBuilder();
 for(String input:raw.split("\\r?\\n")){String line=input.trim();if(!block.isEmpty()){if(line.equals("</"+block+">")){b.append(line).append('\n');block="";}else{if(line.contains("<")||line.contains(">")||line.length()>4096)throw new IOException("Invalid inline credentials");b.append(line).append('\n');}continue;}
 if(line.isEmpty()||line.startsWith("#")||line.startsWith(";"))continue;
 if(line.matches("<(?:ca|cert|key|tls-auth|tls-crypt)>")){block=line.substring(1,line.length()-1);if(!tags.add(block))throw new IOException("Duplicate block");if(block.equals("ca"))ca=true;b.append(line).append('\n');continue;}
 String[] p=line.split("\\s+");String opt=p[0].toLowerCase(Locale.ROOT);
 switch(opt){
 case "client":case "tls-client":case "nobind":case "persist-key":case "persist-tun":case "verb":case "mute":case "resolv-retry":case "connect-retry":case "connect-retry-max":case "connect-timeout":case "auth-nocache":case "pull":case "remote-cert-tls":case "tls-version-min":case "auth-user-pass":case "auth-retry":case "redirect-gateway":case "explicit-exit-notify":case "keepalive":case "ping":case "ping-restart":case "ping-timer-rem":break;
 case "dev":if(p.length!=2||!p[1].equals("tun"))throw new IOException("Unsupported device");break;
 case "proto":if(p.length!=2||!p[1].matches("udp|udp4|tcp|tcp-client|tcp4-client"))throw new IOException("Unsupported protocol");transport=p[1];proto=true;break;
 case "remote":if(p.length<3||p.length>4||!(p[1].equals(ip)||(host.matches("[A-Za-z0-9.-]{1,253}\\.opengw\\.net")&&host.equalsIgnoreCase(p[1])))||number(p[2])<1||number(p[2])>65535||(p.length==4&&!p[3].matches("udp|udp4|tcp|tcp-client|tcp4-client")))throw new IOException("Unexpected remote");remotes.append("remote ").append(ip).append(' ').append(p[2]);if(p.length==4)remotes.append(' ').append(p[3]);remotes.append('\n');remote=true;break;
 case "cipher":case "data-ciphers-fallback":if(p.length!=2||!p[1].matches("AES-(128|192|256)-(CBC|GCM)|CHACHA20-POLY1305"))throw new IOException("Unsupported cipher");b.append(line).append('\n');break;
 case "data-ciphers":if(p.length!=2||!p[1].matches("(AES-(128|192|256)-(CBC|GCM)|CHACHA20-POLY1305)(:(AES-(128|192|256)-(CBC|GCM)|CHACHA20-POLY1305))*"))throw new IOException("Unsupported ciphers");b.append(line).append('\n');break;
 case "auth":if(p.length!=2||!p[1].matches("SHA1|SHA256|SHA384|SHA512"))throw new IOException("Unsupported auth");b.append(line).append('\n');break;
 case "reneg-sec":if(p.length!=2||number(p[1])<0)throw new IOException("Invalid rekey interval");break;
 case "comp-lzo":if(p.length!=2||!p[1].equals("no"))throw new IOException("Compression disabled");break;
 case "key-direction":if(p.length!=2||!p[1].matches("[01]"))throw new IOException("Invalid key direction");b.append(line).append('\n');break;
 case "tun-mtu":case "mssfix":case "sndbuf":case "rcvbuf":if(p.length!=2||number(p[1])<0||number(p[1])>1048576)throw new IOException("Invalid numeric option");b.append(line).append('\n');break;
 default:throw new IOException("Unsupported profile directive");
 }}
 if(!block.isEmpty()||!ca||!remote||!proto)throw new IOException("Missing VPN certificate or endpoint");
 b.append("proto ").append(transport).append('\n').append(remotes).append("redirect-gateway def1\n<auth-user-pass>\nvpn\nvpn\n</auth-user-pass>\n");return b.toString();
 }
 static List<Server> parse(String data)throws IOException{if(data.length()>24000000)throw new IOException("Directory too large");List<Server> result=new ArrayList<>();Map<String,Integer> ix=null;Set<String> seen=new HashSet<>();
 for(String line:data.split("\\r?\\n")){if(line.startsWith("#HostName,")){ix=new HashMap<>();List<String> keys=csv(line.substring(1));for(int i=0;i<keys.size();i++)ix.put(keys.get(i),i);for(String k:new String[]{"IP","Ping","Speed","Score","CountryLong","OpenVPN_ConfigData_Base64"})if(!ix.containsKey(k))throw new IOException("Directory format changed");continue;}if(ix==null||line.startsWith("*")||line.startsWith("#")||line.isEmpty())continue;List<String> fields=csv(line);try{String ip=fields.get(ix.get("IP"));if(!publicV4(ip)||seen.contains(ip))continue;long speed=number(fields.get(ix.get("Speed"))),ping=number(fields.get(ix.get("Ping"))),score=number(fields.get(ix.get("Score")));if(speed<=0||ping<0||ping>5000)continue;String encoded=fields.get(ix.get("OpenVPN_ConfigData_Base64"));if(encoded.length()>140000)continue;String raw=new String(java.util.Base64.getDecoder().decode(encoded),StandardCharsets.UTF_8);String cfg=profile(raw,ip,fields.get(0));String country=fields.get(ix.get("CountryLong")).replaceAll("[\\p{Cntrl}]","").trim();if(country.length()>60)country=country.substring(0,60);result.add(new Server(ip,country,cfg,speed,ping,score));seen.add(ip);}catch(Exception ignored){}}
 if(result.isEmpty())throw new IOException("No compatible VPN Gate profiles available");result.sort(Comparator.comparingDouble((Server s)->Math.log1p(s.speed/1000000.0)/(1+s.ping/100.0)).reversed().thenComparing(Comparator.comparingLong((Server s)->s.score).reversed()));return result;}
 static List<Server> fetch()throws Exception{return parse(new String(CinemaSources.get(URL,24000000),StandardCharsets.UTF_8));}
}
