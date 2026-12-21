// <copyright file="Catalog.cs" company="LM Pastel">
//     Copyright (c) 2026 LM Pastel.
//
//     This program is free software: you can redistribute it and/or modify
//     it under the terms of the GNU General Public License as published by
//     the Free Software Foundation, version 3.
//
//     This program is distributed in the hope that it will be useful,
//     but WITHOUT ANY WARRANTY; without even the implied warranty of
//     MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the
//     GNU General Public License for more details.
//
//     You should have received a copy of the GNU General Public License
//     along with this program. If not, see https://www.gnu.org/licenses/.
//
//     This program is distributed with Additional Terms pursuant to Section 7
//     of the GPLv3. See the LICENSE file in the root directory of this
//     project for the complete terms and conditions.
//
//     SPDX-FileCopyrightText: 2026 LM Pastel
//     SPDX-License-Identifier: GPL-3.0-only
// </copyright>

using System.IO;
using System.Text;
using System.Text.Json;
using System.Text.RegularExpressions;
using System.Globalization;

namespace LMPastel;
internal record Song(string Path,string Title,string Artist,string Album,string AlbumArtist,string Genre,uint Disc,uint Track,uint Year,double Seconds,string Lyrics)
{
 public string AlbumKey => Catalog.Key(Album)+"\u001f"+Catalog.Key(string.IsNullOrWhiteSpace(AlbumArtist)?Artist:AlbumArtist)+(string.IsNullOrWhiteSpace(Album)?"\u001f"+Catalog.Key(System.IO.Path.GetDirectoryName(Path)??""):"");
 public string Display => $"{Title} — {Artist}";
 public string GroupArtist => string.IsNullOrWhiteSpace(AlbumArtist)?(string.IsNullOrWhiteSpace(Artist)?"Unknown artist":Artist):AlbumArtist;
 public string GroupAlbum => string.IsNullOrWhiteSpace(Album)?"Unknown album":Album;
}
internal sealed class Settings
{
 public List<string> Folders{get;set;}=[];
 public Dictionary<string,List<string>> Playlists{get;set;}=new(StringComparer.OrdinalIgnoreCase){{"Hearted 💜",[]}};
 public string? DownloadFolder{get;set;}
 public int RepeatMode{get;set;}
}
internal static class Catalog
{
 static readonly HashSet<string> Ext=new(StringComparer.OrdinalIgnoreCase){".mp3",".flac",".m4a",".aac",".wav",".wma",".aif",".aiff",".ogg",".opus",".alac"};
 public static readonly string Support=Path.Combine(Environment.GetFolderPath(Environment.SpecialFolder.LocalApplicationData),"LM Pastel");
 public static bool IsAudio(string path)=>Ext.Contains(Path.GetExtension(path))&&!Path.GetFileName(path).StartsWith(".LM-Pastel-",StringComparison.OrdinalIgnoreCase);
 public static string Key(string? text)=>Regex.Replace((text??"").Normalize(NormalizationForm.FormKC).Trim(),@"\s+"," ").ToUpperInvariant();
 public static Settings Load(){try{return JsonSerializer.Deserialize<Settings>(File.ReadAllText(Path.Combine(Support,"catalog.json")))??new();}catch{return new();}}
 public static void Save(Settings s){Directory.CreateDirectory(Support);var p=Path.Combine(Support,"catalog.json");File.WriteAllText(p+".tmp",JsonSerializer.Serialize(s));File.Move(p+".tmp",p,true);}
 public static Song Read(string path){
  try{using var f=TagLib.File.Create(path); var t=f.Tag;
   return new(path,string.IsNullOrWhiteSpace(t.Title)?Path.GetFileNameWithoutExtension(path):t.Title,t.FirstPerformer??"",t.Album??"",t.FirstAlbumArtist??"",t.FirstGenre??"",Math.Max(1,t.Disc),t.Track,t.Year,f.Properties.Duration.TotalSeconds,t.Lyrics??"");
  }catch{return new(path,Path.GetFileNameWithoutExtension(path),"","","","",1,0,0,0,"");}
 }
 public static List<Song> Scan(IEnumerable<string> roots){
   var found=new HashSet<string>(StringComparer.OrdinalIgnoreCase);
   var opts=new EnumerationOptions{RecurseSubdirectories=true,IgnoreInaccessible=true,AttributesToSkip=FileAttributes.ReparsePoint|FileAttributes.System};
   foreach(var root in roots.Distinct(StringComparer.OrdinalIgnoreCase))try{if(Directory.Exists(root)){foreach(var p in Directory.EnumerateFiles(root,"*",opts))if(IsAudio(p))found.Add(Path.GetFullPath(p));}}catch(IOException){}catch(UnauthorizedAccessException){}
   return found.Select(Read).OrderBy(s=>s.GroupArtist,StringComparer.CurrentCultureIgnoreCase).ThenBy(s=>s.GroupAlbum,StringComparer.CurrentCultureIgnoreCase).ThenBy(s=>s.Disc).ThenBy(s=>s.Track==0?uint.MaxValue:s.Track).ThenBy(s=>s.Title,StringComparer.CurrentCultureIgnoreCase).ToList();
 }
 public static (string Title,string Artist) Suggest(Song s){
   string t=Regex.Replace(Path.GetFileNameWithoutExtension(s.Path),@"^\s*(?:\d{1,3}-)?\d{1,3}\s*[-._) ]\s*","").Replace('_',' ').Trim();
   var parts=t.Split(" - ",2,StringSplitOptions.TrimEntries);
   return (parts.Length==2?parts[1]:t,parts.Length==2?parts[0]:"");
 }
 public static string SafeTitle(string text){string r=string.Concat(text.Select(c=>Path.GetInvalidFileNameChars().Contains(c)||char.IsControl(c)?' ':c)).Trim().TrimEnd('.');return string.IsNullOrWhiteSpace(r)?"Untitled":r.Length>140?r[..140].TrimEnd('.',' '):r;}
 public static string Uniform(Song song,uint disc,uint track,string title)=>$"{Math.Max(1,disc):00}-{Math.Max(1,track):00} {SafeTitle(title)}{Path.GetExtension(song.Path).ToLowerInvariant()}";
 public static string Apply(Song original,Dictionary<string,string> fields,bool rename){
   string path=original.Path; if(!File.Exists(path))throw new FileNotFoundException("Original file no longer exists.");
   string Value(string name,string fallback)=>fields.TryGetValue(name,out var v)?v:fallback;
   uint Number(string name,uint fallback)=>fields.TryGetValue(name,out var v)?uint.Parse(v,CultureInfo.InvariantCulture):fallback;
   string target=rename?Path.Combine(Path.GetDirectoryName(path)!,Uniform(original,Number("Disc",original.Disc),Number("Track",original.Track),Value("Title",original.Title))):path;
   bool moving=!StringComparer.OrdinalIgnoreCase.Equals(path,target);
   var lyric=Path.ChangeExtension(path,".lrc");var newLyric=Path.ChangeExtension(target,".lrc");
   if(moving&&(File.Exists(target)||(File.Exists(lyric)&&File.Exists(newLyric))))throw new IOException("Destination already exists; no changes made.");
   string? backup=null;
   try{
    if(fields.Count>0){
      Directory.CreateDirectory(Path.Combine(Support,"Backups"));backup=Path.Combine(Support,"Backups",Guid.NewGuid().ToString("N")+"-"+Path.GetFileName(path));File.Copy(path,backup,false);
      using(var f=TagLib.File.Create(path)){var t=f.Tag;
       foreach(var (k,v) in fields)switch(k){case "Title":t.Title=v;break;case "Artist":t.Performers=string.IsNullOrEmpty(v)?[]:[v];break;case "Album":t.Album=v;break;case "Album artist":t.AlbumArtists=string.IsNullOrEmpty(v)?[]:[v];break;case "Genre":t.Genres=string.IsNullOrEmpty(v)?[]:[v];break;case "Disc":t.Disc=uint.Parse(v);break;case "Track":t.Track=uint.Parse(v);break;case "Year":t.Year=uint.Parse(v);break;}
       f.Save();}
      var reread=Read(path);foreach(var (k,v) in fields){string got=k switch{"Title"=>reread.Title,"Artist"=>reread.Artist,"Album"=>reread.Album,"Album artist"=>reread.AlbumArtist,"Genre"=>reread.Genre,"Disc"=>reread.Disc.ToString(),"Track"=>reread.Track.ToString(),"Year"=>reread.Year.ToString(),_=>""};if(got!=v)throw new IOException("Tag verification failed for "+k);}
    }
    if(moving){File.Move(path,target,false);try{if(File.Exists(lyric))File.Move(lyric,newLyric,false);}catch{File.Move(target,path,false);throw;}}
    return target;
   }catch{if(backup!=null&&File.Exists(backup))File.Copy(backup,path,true);throw;}
 }
}
