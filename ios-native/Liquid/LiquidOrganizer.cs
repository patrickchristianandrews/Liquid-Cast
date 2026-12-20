// LM Pastel selected-source registry and deterministic organization planning.
using System.Globalization;
using System.Text;
using System.Text.RegularExpressions;
namespace AnimaSeek.iOS.Liquid;
internal sealed record LiquidTrack(string Path, string Title, string Artist, string Album, string Genre, uint Year, uint Number, string Lyrics, double Seconds, string AlbumArtist="", uint Disc=1)
{
    public string Display => string.IsNullOrWhiteSpace(Artist) ? Title : $"{Title} — {Artist}";
}

internal sealed class LiquidSources
{
    private readonly string root,file;
    private readonly HashSet<string> paths=new(StringComparer.Ordinal);
    internal LiquidSources(string documents,string support){root=Path.GetFullPath(documents);file=Path.Combine(support,"liquid-catalog-sources.txt");try{foreach(var line in File.ReadLines(file)){string p=Encoding.UTF8.GetString(Convert.FromBase64String(line));if(Valid(p))paths.Add(p);}}catch{}}
    private bool Valid(string p){string full=Path.GetFullPath(Path.Combine(root,p));return full==root||full.StartsWith(root+Path.DirectorySeparatorChar,StringComparison.Ordinal);}
    internal string[] Selected=>paths.Select(p=>Path.GetFullPath(Path.Combine(root,p))).Order(StringComparer.Ordinal).ToArray();
    internal bool Inside(string path){string full=Path.GetFullPath(path);return full==root||full.StartsWith(root+Path.DirectorySeparatorChar,StringComparison.Ordinal);}
    internal void Add(string path){if(!Inside(path)||!Directory.Exists(path))throw new IOException("Select a folder in the app's music storage.");paths.Add(Path.GetRelativePath(root,path));Save();}
    internal void Remove(string path){paths.Remove(Path.GetRelativePath(root,path));Save();}
    private void Save(){Directory.CreateDirectory(Path.GetDirectoryName(file)!);string tmp=file+".tmp";File.WriteAllLines(tmp,paths.Select(p=>Convert.ToBase64String(Encoding.UTF8.GetBytes(p))));File.Move(tmp,file,true);}
}
internal static class LiquidOrganization
{
    internal static (string Title, string Artist) SuggestFromName(string path)
    {
        string stem = System.IO.Path.GetFileNameWithoutExtension(path);
        stem = Regex.Replace(stem, @"^\s*(?:\d{1,3}-)?\d{1,3}\s*[-._) ]\s*", "").Replace('_',' ').Trim();
        string[] split = stem.Split(" - ", 2, StringSplitOptions.TrimEntries);
        return split.Length == 2 ? (split[1],split[0]) : (stem, "");
    }
    internal static IEnumerable<string> Enumerate(IEnumerable<string> roots,Func<string,bool> isAudio)=>roots.Where(Directory.Exists).SelectMany(root=>Directory.EnumerateFiles(root,"*",new EnumerationOptions { RecurseSubdirectories=true,IgnoreInaccessible=true,AttributesToSkip=FileAttributes.ReparsePoint })).Where(p=>isAudio(p)&&!Path.GetFileName(p).StartsWith(".lm-",StringComparison.Ordinal)).Distinct(StringComparer.Ordinal);
    internal static string Key(string value)=>Regex.Replace((value??"").Normalize(NormalizationForm.FormKC).Trim(),@"\s+"," ").ToUpperInvariant();
    internal static string AlbumKey(LiquidTrack t)=>Key(t.Album)+"\u001f"+Key(string.IsNullOrWhiteSpace(t.AlbumArtist)?t.Artist:t.AlbumArtist)+(string.IsNullOrWhiteSpace(t.Album)?"\u001f"+Path.GetDirectoryName(t.Path):"");
    internal static string SafeStem(string text){string result=Regex.Replace(text,@"[<>:""/\\|?*\x00-\x1f]"," ").Trim().TrimEnd('.');result=Regex.Replace(result,@"\s+"," ");if(result.Length>100)result=result[..100].TrimEnd();return result.Length==0?"Untitled":result;}
    internal static string UniformName(LiquidTrack t,uint number,string title)=>$"{Math.Max(1,t.Disc):00}-{number:00} {SafeStem(title)}{Path.GetExtension(t.Path).ToLowerInvariant()}";
    internal static Dictionary<string,string> Detect(LiquidTrack t,uint number,bool renumber){
        var d=new Dictionary<string,string>();var n=SuggestFromName(t.Path);
        string stem=Path.GetFileNameWithoutExtension(t.Path);if(string.IsNullOrWhiteSpace(t.Title)||Key(t.Title)==Key(stem)){if(n.Title.Length>0&&n.Title!=t.Title)d["Title"]=n.Title;}
        if(string.IsNullOrWhiteSpace(t.Artist)&&n.Artist.Length>0)d["Artist"]=n.Artist;
        if(string.IsNullOrWhiteSpace(t.AlbumArtist)&&t.Artist.Length>0)d["Album artist"]=t.Artist;
        if(renumber||t.Number==0){if(number>0&&number!=t.Number)d["Track"]=number.ToString(CultureInfo.InvariantCulture);}
        return d;
    }
    internal static List<(LiquidTrack Track,uint Number)> Order(IEnumerable<LiquidTrack> tracks,bool renumber){
        var result=new List<(LiquidTrack,uint)>();foreach(var album in tracks.GroupBy(AlbumKey).OrderBy(g=>g.Key,StringComparer.Ordinal)){foreach(var disc in album.GroupBy(t=>Math.Max(1,t.Disc)).OrderBy(g=>g.Key)){uint next=1;var used=disc.Where(t=>t.Number>0).Select(t=>t.Number).ToHashSet();foreach(var t in disc.OrderBy(t=>t.Number==0?uint.MaxValue:t.Number).ThenBy(t=>Path.GetFileName(t.Path),StringComparer.OrdinalIgnoreCase)){uint number;if(renumber)number=next++;else if(t.Number>0)number=t.Number;else{while(used.Contains(next))next++;number=next++;used.Add(number);}result.Add((t,number));}}}return result;
    }
    internal static string Rename(LiquidTrack track,string filename){string dir=Path.GetDirectoryName(track.Path)!;if(filename!=Path.GetFileName(filename)||filename.Length==0)throw new IOException("Invalid filename.");string target=Path.Combine(dir,filename);if(string.Equals(target,track.Path,StringComparison.Ordinal))return target;if(File.Exists(target)||Directory.Exists(target))throw new IOException("Filename already exists; no overwrite.");string sidecar=Path.ChangeExtension(track.Path,".lrc"),newSidecar=Path.ChangeExtension(target,".lrc");bool moveLyrics=File.Exists(sidecar);if(moveLyrics&&File.Exists(newSidecar))throw new IOException("Matching lyric filename already exists.");File.Move(track.Path,target,false);try{if(moveLyrics)File.Move(sidecar,newSidecar,false);}catch{File.Move(target,track.Path,false);throw;}return target;}
}
