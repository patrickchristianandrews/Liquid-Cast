using AnimaSeek.iOS.Liquid;
var silence=LiquidSpectrum.Analyze(new float[LiquidSpectrum.N],LiquidSpectrum.N,48000);
if(silence.Level!=0||silence.Bands.Any(v=>v!=0))throw new Exception("Silence is not silent");
var samples=Enumerable.Range(0,LiquidSpectrum.N).Select(i=>(float)(.8*Math.Sin(2*Math.PI*440*i/48000))).ToArray();
var music=LiquidSpectrum.Analyze(samples,samples.Length,48000);
if(music.Level<.2||music.Bands.Max()<.4||music.Wave.All(v=>v==0))throw new Exception("PCM FFT failed");
int peak=Array.IndexOf(music.Bands,music.Bands.Max());if(peak<9||peak>16)throw new Exception("Incorrect FFT frequency band: "+peak);
var quiet=LiquidSpectrum.Analyze(samples.Select(v=>v*.1f).ToArray(),samples.Length,48000);if(quiet.Level>=music.Level)throw new Exception("Level not audio-responsive");
Console.WriteLine("LM_PASTEL_SPECTRUM_PASS");
