package com.liquidcast.app;
/** Single HTTP byte range; shared by relay response handling and tests. */
final class MediaRange {
 final long start,end;final boolean partial;
 MediaRange(long s,long e,boolean p){start=s;end=e;partial=p;}
 static MediaRange parse(String header,long size){if(size<0)throw new IllegalArgumentException("Invalid size");if(header==null)return new MediaRange(0,size-1,false);try{if(size==0||!header.matches("bytes=(?:\\d+-\\d*|-\\d+)"))throw new IllegalArgumentException();String[] a=header.substring(6).split("-",-1);long s,e=size-1;if(a[0].isEmpty()){long suffix=Long.parseLong(a[1]);if(suffix<=0)throw new IllegalArgumentException();s=Math.max(0,size-suffix);}else{s=Long.parseLong(a[0]);if(!a[1].isEmpty())e=Math.min(e,Long.parseLong(a[1]));}if(s<0||s>e||s>=size)throw new IllegalArgumentException();return new MediaRange(s,e,true);}catch(RuntimeException ex){throw new IllegalArgumentException("Unsatisfiable byte range",ex);}}
}