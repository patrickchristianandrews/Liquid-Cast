package com.liquidmusic.player;

import android.content.*;
import android.database.Cursor;
import android.net.Uri;
import android.provider.DocumentsContract;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.*;
import org.jaudiotagger.audio.AudioFile;
import org.jaudiotagger.audio.AudioFileIO;
import org.jaudiotagger.tag.FieldKey;
import org.jaudiotagger.tag.Tag;

/** Previewed metadata changes are written to a local copy and verified before a provider swap.
 * The original audio is retained as a hidden sibling backup, never overwritten in place.
 */
final class CatalogOrganizer {
 static final FieldKey[] FIELDS={FieldKey.TITLE,FieldKey.ARTIST,FieldKey.ALBUM,FieldKey.ALBUM_ARTIST,FieldKey.GENRE,FieldKey.YEAR,FieldKey.TRACK,FieldKey.DISC_NO};
 static final String PREFIX=".LM-Pastel-backup-",STAGE=".LM-Pastel-stage-";
 static boolean hidden(String name){String n=name.toLowerCase(Locale.ROOT);return n.startsWith(PREFIX.toLowerCase(Locale.ROOT))||n.startsWith(STAGE.toLowerCase(Locale.ROOT));}
 static String clean(String value){String t=value.replaceAll("[<>:\"/\\\\|?*\\x00-\\x1f]"," ").replaceAll("\\s+"," ").trim().replaceAll("\\.+$","");if(t.length()>100)t=t.substring(0,100).trim();return t.isEmpty()?"Untitled":t;}
 static String extension(String name)throws IOException{int dot=name.lastIndexOf('.');if(dot<0||dot==name.length()-1)throw new IOException("Filename has no recognized extension");return name.substring(dot).toLowerCase(Locale.ROOT);}
 static String uniform(String source,String title,int disc,int track)throws IOException{return String.format(Locale.ROOT,"%02d-%02d %s%s",Math.max(1,disc),Math.max(1,track),clean(title),extension(source));}
 static boolean writableFormat(String name){return name.toLowerCase(Locale.ROOT).matches(".*\\.(mp3|flac|m4a|ogg|aiff|aif|wma)$");}
 static String[] read(File f)throws Exception{Tag t=AudioFileIO.read(f).getTag();String[] out=new String[FIELDS.length];for(int i=0;i<out.length;i++)try{out[i]=t==null?"":t.getFirst(FIELDS[i]);}catch(UnsupportedOperationException unsupported){out[i]="";}return out;}
 static void write(File file,String[] values,boolean[] selected)throws Exception{AudioFile f=AudioFileIO.read(file);Tag tag=f.getTagOrCreateAndSetDefault();for(int i=0;i<FIELDS.length;i++)if(selected[i]){String v=values[i]==null?"":values[i];if(v.isEmpty())tag.deleteField(FIELDS[i]);else tag.setField(FIELDS[i],v);}f.commit();String[] after=read(file);for(int i=0;i<FIELDS.length;i++)if(selected[i]&&!Objects.equals(values[i]==null?"":values[i],after[i]))throw new IOException("File tag verification failed: "+FIELDS[i]);}
 static String name(ContentResolver r,Uri uri)throws IOException{try(Cursor c=r.query(uri,new String[]{DocumentsContract.Document.COLUMN_DISPLAY_NAME},null,null,null)){if(c!=null&&c.moveToFirst())return c.getString(0);}throw new IOException("File cannot be opened");}
 static long stamp(ContentResolver r,Uri uri)throws IOException{try(Cursor c=r.query(uri,new String[]{DocumentsContract.Document.COLUMN_LAST_MODIFIED},null,null,null)){if(c!=null&&c.moveToFirst())return c.isNull(0)?0:c.getLong(0);}throw new IOException("File cannot be opened");}
 static boolean canRename(ContentResolver r,Uri uri){try(Cursor c=r.query(uri,new String[]{DocumentsContract.Document.COLUMN_FLAGS},null,null,null)){return c!=null&&c.moveToFirst()&&(c.getInt(0)&DocumentsContract.Document.FLAG_SUPPORTS_RENAME)!=0;}catch(Exception e){return false;}}
 static String parentId(MusicCatalog.Track t)throws IOException{int i=t.folder.indexOf(':');if(i<0)throw new IOException("Folder identity unavailable");return t.folder.substring(i+1);}
 static ArrayList<String> siblingNames(ContentResolver r,MusicCatalog.Track t)throws IOException{Uri children=DocumentsContract.buildChildDocumentsUriUsingTree(t.uri,parentId(t));ArrayList<String> names=new ArrayList<>();try(Cursor c=r.query(children,new String[]{DocumentsContract.Document.COLUMN_DISPLAY_NAME},null,null,null)){if(c==null)throw new IOException("Cannot inspect destination folder");while(c.moveToNext())names.add(c.getString(0));}return names;}
 static void collision(ContentResolver r,MusicCatalog.Track t,String current,String candidate)throws IOException{if(candidate.equals(current))return;if(candidate.equalsIgnoreCase(current))throw new IOException("Case-only rename is not supported; choose a distinct name");for(String n:siblingNames(r,t))if(n.equalsIgnoreCase(candidate))throw new IOException("Filename already exists: "+candidate);}
 static void copy(InputStream in,OutputStream out)throws IOException{if(in==null||out==null)throw new IOException("File provider did not open a stream");byte[] buf=new byte[65536];int n;long size=0;while((n=in.read(buf))!=-1){size+=n;if(size>512L*1024*1024)throw new IOException("File exceeds 512 MB safe edit limit");out.write(buf,0,n);}out.flush();}
 static byte[] digest(InputStream in)throws Exception{if(in==null)throw new IOException("Unable to verify file");try(InputStream content=in){MessageDigest md=MessageDigest.getInstance("SHA-256");byte[] b=new byte[65536];int n;while((n=content.read(b))!=-1)md.update(b,0,n);return md.digest();}}
 static Uri apply(Context context,MusicCatalog.Track track,String[] values,boolean[] selected,boolean rename,String previewName,long expectedStamp)throws Exception {
  ContentResolver r=context.getContentResolver();Uri original=track.uri;
  if(stamp(r,original)!=expectedStamp)throw new IOException("File changed after preview. Refresh before editing.");
  String old=name(r,original),desired=rename?previewName:old;if(desired==null||desired.isEmpty()||desired.contains("/")||desired.contains("\\"))throw new IOException("Unsafe filename");
  collision(r,track,old,desired);boolean tags=false;for(boolean b:selected)tags|=b;
  if(!tags&&!rename)return original;if(!canRename(r,original))throw new IOException("Folder is read-only or provider does not support safe rename.");
  if(!tags){if(old.equals(desired))return original;Uri changed=DocumentsContract.renameDocument(r,original,desired);if(changed==null)throw new IOException("Rename rejected");if(!name(r,changed).equals(desired)){DocumentsContract.renameDocument(r,changed,old);throw new IOException("Provider changed the requested name");}return changed;}
  if(!writableFormat(old))throw new IOException("Embedded tag writing is not supported for this format.");
  String ext=extension(old);File local=File.createTempFile("lm-tag-edit-",ext,context.getCacheDir());Uri staged=null,backup=null,result=null;
  try{
   try(InputStream in=r.openInputStream(original);OutputStream out=new FileOutputStream(local)){copy(in,out);}
   byte[] originalHash=digest(new FileInputStream(local));
   write(local,values,selected);
   Uri parent=DocumentsContract.buildDocumentUriUsingTree(original,parentId(track));String mime=r.getType(original);if(mime==null)mime="application/octet-stream";
   staged=DocumentsContract.createDocument(r,parent,mime,STAGE+UUID.randomUUID()+ext);if(staged==null)throw new IOException("Cannot create a safe staged copy");
   try(InputStream in=new FileInputStream(local);OutputStream out=r.openOutputStream(staged,"wt")){copy(in,out);}
   if(!Arrays.equals(digest(new FileInputStream(local)),digest(r.openInputStream(staged))))throw new IOException("Staged audio failed verification");
   if(stamp(r,original)!=expectedStamp||!Arrays.equals(originalHash,digest(r.openInputStream(original))))throw new IOException("File changed during preview; no original replaced");
   // The original remains available under a recoverable sibling backup. No delete operation touches it.
   String backupName=PREFIX+UUID.randomUUID()+"-"+old;backup=DocumentsContract.renameDocument(r,original,backupName);if(backup==null)throw new IOException("Cannot retain original backup");
   result=DocumentsContract.renameDocument(r,staged,desired);if(result==null)throw new IOException("Cannot install verified copy");
   if(!desired.equals(name(r,result)))throw new IOException("Provider did not preserve the selected filename");
   if(!Arrays.equals(digest(new FileInputStream(local)),digest(r.openInputStream(result))))throw new IOException("Installed copy failed verification");
   return result;
  }catch(Exception e){if(result!=null){try{DocumentsContract.deleteDocument(r,result);}catch(Exception ignored){}}else if(staged!=null){try{DocumentsContract.deleteDocument(r,staged);}catch(Exception ignored){}}
   if(backup!=null){try{Uri restored=DocumentsContract.renameDocument(r,backup,old);if(restored==null)throw new IOException("Restore rejected");}catch(Exception restore){throw new IOException("Original retained under "+PREFIX+" backup in the same folder; use Files to restore its name.",e);}}throw e;
  }finally{local.delete();}
 }
}
