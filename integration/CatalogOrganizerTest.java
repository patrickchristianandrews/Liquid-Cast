package com.liquidmusic.player;
import java.io.File;
import java.util.Arrays;
public final class CatalogOrganizerTest {
 public static void main(String[] args)throws Exception{
  if(!CatalogOrganizer.uniform("old.MP3"," A/B: song? ",2,7).equals("02-07 A B song.mp3"))throw new AssertionError("uniform name");
  if(!CatalogOrganizer.hidden(".LM-Pastel-backup-1-a.mp3")||CatalogOrganizer.hidden("a.mp3"))throw new AssertionError("backup exclusion");
  if(CatalogOrganizer.writableFormat("audio.opus"))throw new AssertionError("unsupported format should not be edited");
  for(String name:args){File f=new File(name);String[] before=CatalogOrganizer.read(f),values=before.clone();boolean[] selected=new boolean[8];values[0]="Liquid test title";values[6]="7";selected[0]=selected[6]=true;CatalogOrganizer.write(f,values,selected);String[] after=CatalogOrganizer.read(f);if(!"Liquid test title".equals(after[0])||!"7".equals(after[6])||!before[1].equals(after[1])||!before[2].equals(after[2]))throw new AssertionError("Selective write failed: "+name);System.out.println("Verified embedded metadata: "+f.getName());}
  System.out.println("CATALOG_ORGANIZER_PASS");
 }
}
