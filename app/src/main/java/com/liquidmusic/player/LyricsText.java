package com.liquidmusic.player;
import java.util.*;
import java.util.regex.*;
/** Turns the words of a song into lines, with times when the text has them. No Android dependencies. */
final class LyricsText {
 static final class Line{final int ms;final String text;Line(int m,String t){ms=m;text=t;}}
 final ArrayList<Line> lines=new ArrayList<>();boolean timed;
 private static final Pattern TIME=Pattern.compile("\\[(\\d{1,3}):(\\d{1,2})(?:[.:](\\d{1,3}))?\\]"),META=Pattern.compile("^\\[(ar|ti|al|by|re|ve|au|la|length|offset)\\s*:(.*)\\]$",Pattern.CASE_INSENSITIVE),WORD=Pattern.compile("<\\d{1,3}:\\d{1,2}(?:[.:]\\d{1,3})?>");
 static LyricsText parse(String raw){LyricsText out=new LyricsText();if(raw==null)return out;int offset=0;ArrayList<Line> plain=new ArrayList<>();
  for(String row:raw.replace("\uFEFF","").replace("\r\n","\n").replace('\r','\n').split("\n",-1)){String s=row.trim();Matcher meta=META.matcher(s);if(meta.matches()){if(meta.group(1).equalsIgnoreCase("offset"))try{offset=Integer.parseInt(meta.group(2).trim().replace("+",""));}catch(NumberFormatException ignored){}continue;}
   Matcher m=TIME.matcher(s);ArrayList<Integer> at=new ArrayList<>();int end=0;while(m.find()&&s.substring(end,m.start()).trim().isEmpty()){String f=m.group(3);int part=f==null?0:Integer.parseInt((f+"00").substring(0,3));at.add(Integer.parseInt(m.group(1))*60000+Integer.parseInt(m.group(2))*1000+part);end=m.end();}
   String text=WORD.matcher(s.substring(end)).replaceAll("").replaceAll("\\s+"," ").trim();if(at.isEmpty())plain.add(new Line(-1,text));else for(int t:at)out.lines.add(new Line(t,text));}
  out.timed=!out.lines.isEmpty();if(out.timed){final int shift=offset;for(int i=0;i<out.lines.size();i++){Line l=out.lines.get(i);out.lines.set(i,new Line(Math.max(0,l.ms-shift),l.text));}out.lines.sort(Comparator.comparingInt(l->l.ms));}
  else{while(!plain.isEmpty()&&plain.get(0).text.isEmpty())plain.remove(0);while(!plain.isEmpty()&&plain.get(plain.size()-1).text.isEmpty())plain.remove(plain.size()-1);out.lines.addAll(plain);}
  return out;}
 boolean empty(){for(Line l:lines)if(!l.text.isEmpty())return false;return true;}
 /** the line being sung, or -1 */
 int at(int ms){if(!timed)return -1;int lo=0,hi=lines.size()-1,best=-1;while(lo<=hi){int mid=(lo+hi)>>>1;if(lines.get(mid).ms<=ms){best=mid;lo=mid+1;}else hi=mid-1;}return best;}
}
