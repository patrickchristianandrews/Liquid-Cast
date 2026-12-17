package com.liquidcast.app;
public class XSearchRouteTest {
 public static void main(String[] args) {
  eq("1234567890123456789",XSearchRoute.id("https://x.com/news/status/1234567890123456789"));
  eq("1234567890123456789",XSearchRoute.id("https://www.google.com/url?q=https%3A%2F%2Fx.com%2Fnews%2Fstatus%2F1234567890123456789"));
  eq("1234567890123456789",XSearchRoute.id("https://duckduckgo.com/l/?uddg=https%3A%2F%2Ftwitter.com%2Fnews%2Fstatus%2F1234567890123456789"));
  eq(null,XSearchRoute.id("intent://x.com/news/status/1234567890123456789#Intent;scheme=https;end"));
  eq(null,XSearchRoute.id("https://evil.example/x.com/news/status/1234567890123456789"));
  eq(null,XSearchRoute.id("https://x.com.evil.example/news/status/1234567890123456789"));
  eq(null,XSearchRoute.id("https://x.com@evil.example/news/status/1234567890123456789"));
  if(!XSearchRoute.isSearch(XSearchRoute.search("news",false,1))||!XSearchRoute.isSearch(XSearchRoute.search("news",true,1)))throw new AssertionError("Search host");
  eq("Abcd1234",XSearchRoute.broadcastId("https://x.com/i/broadcasts/Abcd1234"));eq("Abcd1234",XSearchRoute.broadcastId("https://www.google.com/url?q=https%3A%2F%2Fx.com%2Fi%2Fbroadcasts%2FAbcd1234"));eq(null,XSearchRoute.broadcastId("https://x.com.evil.test/i/broadcasts/Abcd1234"));eq(null,XSearchRoute.id("https://x.com/i/broadcasts/Abcd1234"));if(!XSearchRoute.query("news",2).contains("inurl:broadcasts"))throw new AssertionError("Broadcast search");System.out.println("X route tests passed");
 }
 static void eq(String wanted,String got){if(!java.util.Objects.equals(wanted,got))throw new AssertionError("Expected "+wanted+" got "+got);}
}