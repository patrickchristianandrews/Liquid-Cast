using AnimaSeek.iOS.Liquid;
var silence=LiquidSpectrum.Analyze(new float[LiquidSpectrum.N],LiquidSpectrum.N,48000);
if(silence.Level!=0||silence.Bands.Any(v=>v!=0))throw new Exception("Silence is not silent");
var samples=Enumerable.Range(0,LiquidSpectrum.N).Select(i=>(float)(.8*Math.Sin(2*Math.PI*440*i/48000))).ToArray();
var music=LiquidSpectrum.Analyze(samples,samples.Length,48000);
if(music.Level<.2||music.Bands.Max()<.4||music.Wave.All(v=>v==0))throw new Exception("PCM FFT failed");
int peak=Array.IndexOf(music.Bands,music.Bands.Max());if(peak<9||peak>16)throw new Exception("Incorrect FFT frequency band: "+peak);
var quiet=LiquidSpectrum.Analyze(samples.Select(v=>v*.1f).ToArray(),samples.Length,48000);if(quiet.Level>=music.Level)throw new Exception("Level not audio-responsive");
Console.WriteLine("LM_PASTEL_SPECTRUM_PASS");

var root=Path.Combine(Path.GetTempPath(),"lm-catalog-"+Guid.NewGuid().ToString("N"));
try{
 string docs=Path.Combine(root,"documents"),support=Path.Combine(root,"support"),album=Path.Combine(docs,"selected"),other=Path.Combine(docs,"not-selected");
 Directory.CreateDirectory(album);Directory.CreateDirectory(other);Directory.CreateDirectory(support);
 string first=Path.Combine(album,"Artist - Track.wav"),second=Path.Combine(album,"another.wav"),outside=Path.Combine(other,"other.wav");
 File.WriteAllText(first,"first");File.WriteAllText(second,"second");File.WriteAllText(outside,"outside");
 var registry=new LiquidSources(docs,support);
 if(LiquidOrganization.Enumerate(registry.Selected,p=>p.EndsWith(".wav")).Any())throw new Exception("Implicit folder scan");
 registry.Add(album);var saved=new LiquidSources(docs,support);
 var indexed=LiquidOrganization.Enumerate(saved.Selected,p=>p.EndsWith(".wav")).ToArray();
 if(indexed.Length!=2||indexed.Contains(outside))throw new Exception("Selected-folder scope");
 var a=new LiquidTrack(first,"Track","Artist","Album","",0,7,"",1,"Artist",1);var b=new LiquidTrack(second,"Track2","ARTIST","album","",0,0,"",1," artist ",2);
 if(LiquidOrganization.AlbumKey(a)!=LiquidOrganization.AlbumKey(b))throw new Exception("Album normalization");
 var plans=LiquidOrganization.Order(new[]{a,b},true);if(plans.Count!=2||plans.Any(p=>p.Number!=1))throw new Exception("Disc numbering");
 File.WriteAllText(Path.ChangeExtension(first,".lrc"),"lyrics");
 string target=LiquidOrganization.UniformName(a,7,"A/B");if(target!="01-07 A B.wav")throw new Exception("Uniform filename");
 string moved=LiquidOrganization.Rename(a,target);if(!File.Exists(moved)||!File.Exists(Path.ChangeExtension(moved,".lrc"))||File.Exists(first))throw new Exception("Rename and sidecar");
 bool refused=false;try{LiquidOrganization.Rename(b,target);}catch(IOException){refused=true;}if(!refused||!File.Exists(second))throw new Exception("Collision must not overwrite");
 saved.Remove(album);if(saved.Selected.Length!=0||!File.Exists(moved))throw new Exception("Folder removal must not delete files");
 Console.WriteLine("LM_PASTEL_CATALOG_PASS");
}finally{Directory.Delete(root,true);}
