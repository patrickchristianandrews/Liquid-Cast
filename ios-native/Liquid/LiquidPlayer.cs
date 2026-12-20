using System.Runtime.InteropServices;
using AVFoundation;
using Foundation;
using UIKit;

namespace AnimaSeek.iOS.Liquid;
internal sealed class LiquidPlayer
{
    internal static readonly LiquidPlayer Shared=new();
    private AVAudioPlayer? player; private int generation; private int analyzing;
    private List<LiquidTrack> queue=[]; private int index=-1;
    private LiquidFrame frame=LiquidFrame.Empty;
    internal event Action? Changed;
    internal LiquidTrack? Current=>index>=0&&index<queue.Count?queue[index]:null;
    internal IReadOnlyList<LiquidTrack> Queue=>queue;
    internal bool Playing=>player?.Playing==true;
    internal double Position=>player?.CurrentTime??0;
    internal double Duration=>player?.Duration??0;
    internal LiquidFrame Frame=>Playing?Volatile.Read(ref frame):LiquidFrame.Empty;
    internal string? Error{get;private set;}
    internal void Play(IReadOnlyList<LiquidTrack> tracks,int at){if(at<0||at>=tracks.Count)return;queue=tracks.ToList();index=at;OpenCurrent();}
    internal void Select(int at){if(at<0||at>=queue.Count)return;index=at;OpenCurrent();}
    internal void Remap(string oldPath,LiquidTrack next){for(int i=0;i<queue.Count;i++)if(queue[i].Path==oldPath)queue[i]=next;Changed?.Invoke();}
    internal void Add(LiquidTrack track){queue.Add(track);Changed?.Invoke();}
    internal void Next()=>Select(index+1);
    internal void Previous(){if(Position>3){Seek(0);return;}Select(index-1);}
    internal void Seek(double position){if(player!=null)player.CurrentTime=Math.Clamp(position,0,Math.Max(0,Duration-.02));Interlocked.Increment(ref generation);Volatile.Write(ref frame,LiquidFrame.Empty);}
    internal void Toggle(){if(player==null){if(index>=0)OpenCurrent();return;}if(player.Playing)player.Pause();else {try{AVAudioSession.SharedInstance().SetActive(true,out _);if(!player.Play())Error="Playback could not resume.";}catch(Exception e){Error=e.Message;}}Changed?.Invoke();}
    internal void Stop(){Interlocked.Increment(ref generation);player?.Stop();player?.Dispose();player=null;Volatile.Write(ref frame,LiquidFrame.Empty);Changed?.Invoke();}
    private void OpenCurrent()
    {
        Stop(); Error=null; var track=Current;if(track==null)return;
        try
        {
            var session=AVAudioSession.SharedInstance();session.SetCategory(AVAudioSessionCategory.Playback);session.SetActive(true,out _);
            using var url=NSUrl.FromFilename(track.Path);player=AVAudioPlayer.FromUrl(url,out var error);
            if(player==null)throw new IOException(error?.LocalizedDescription??"Unsupported or damaged audio file.");
            var active=player;
            player.FinishedPlaying += (_,e)=>UIApplication.SharedApplication.BeginInvokeOnMainThread(()=>{if(!ReferenceEquals(player,active))return;if(e.Status&&index+1<queue.Count)Next();else Changed?.Invoke();});
            player.PrepareToPlay();if(!player.Play())throw new IOException("Audio playback could not start.");
        }
        catch(Exception e){Error=e.Message;player?.Dispose();player=null;}
        Changed?.Invoke();
    }
    // Read the actual decoded PCM corresponding to the audible playback position. Decoder is separate from player.
    // Background sampling coalesces requests (never blocks UIKit or queues unbounded work).
    internal void Sample()
    {
        if(!Playing||Current==null||Interlocked.Exchange(ref analyzing,1)!=0)return;
        var track=Current;double time=Position;int token=Volatile.Read(ref generation);
        _=Task.Run(()=>{try{using var url=NSUrl.FromFilename(track.Path);using var file=new AVAudioFile(url,AVAudioCommonFormat.PCMFloat32,false,out var error);if(error!=null)return;var format=file.ProcessingFormat;double rate=format.SampleRate;file.FramePosition=Math.Clamp((long)(time*rate),0,Math.Max(0,file.Length-1));using var buffer=new AVAudioPcmBuffer(format,(uint)LiquidSpectrum.N);if(!file.ReadIntoBuffer(buffer,(uint)LiquidSpectrum.N,out _)||buffer.FrameLength==0)return;IntPtr channels=buffer.FloatChannelData;if(channels==IntPtr.Zero)return;int n=Math.Min(LiquidSpectrum.N,(int)buffer.FrameLength), num=(int)format.ChannelCount;if(num<1)return;float[] mono=new float[n], samples=new float[n];for(int c=0;c<num;c++){IntPtr p=Marshal.ReadIntPtr(channels,c*IntPtr.Size);if(p==IntPtr.Zero)continue;Marshal.Copy(p,samples,0,n);for(int i=0;i<n;i++)mono[i]+=samples[i]/num;}var result=LiquidSpectrum.Analyze(mono,n,rate);if(token==Volatile.Read(ref generation))Volatile.Write(ref frame,result);}catch{if(token==Volatile.Read(ref generation))Volatile.Write(ref frame,LiquidFrame.Empty);}finally{Interlocked.Exchange(ref analyzing,0);}});
    }
}
