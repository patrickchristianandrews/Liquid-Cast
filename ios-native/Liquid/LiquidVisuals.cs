using CoreGraphics;
using Foundation;
using UIKit;
using System.Net;
using System.Net.Sockets;
using System.Text;
using System.Text.RegularExpressions;

namespace AnimaSeek.iOS.Liquid;
internal static class LiquidTheme
{
    internal static UIColor Lavender=>UIColor.FromRGB(217,200,250);
    internal static UIColor Mint=>UIColor.FromRGB(189,235,224);
    internal static UIColor Rose=>UIColor.FromRGB(255,213,202);
    internal static UIColor Blue=>UIColor.FromRGB(205,229,255);
    internal static UIColor Ink=>UIColor.FromRGB(52,48,75);
    internal static UIColor Paper=>UIColor.FromRGB(249,245,255);
    internal static UIColor Accent=>UIColor.FromRGB(109,90,157);
    internal static UIColor[] Colors=>[Lavender,Mint,Rose,Blue];
    internal static UILabel Label(string text,float size=16,bool bold=false)=>new(){Text=text,TextColor=Ink,Font=bold?UIFont.BoldSystemFontOfSize(size):UIFont.SystemFontOfSize(size),Lines=0};
    internal static UIButton Button(string title,Action action){var b=UIButton.FromType(UIButtonType.System);b.SetTitle(title,UIControlState.Normal);b.SetTitleColor(Ink,UIControlState.Normal);b.BackgroundColor=Lavender;b.Layer.CornerRadius=14;b.TitleLabel!.Font=UIFont.BoldSystemFontOfSize(14);b.TitleLabel.AdjustsFontSizeToFitWidth=true;b.HeightAnchor.ConstraintGreaterThanOrEqualTo(44).Active=true;b.TouchUpInside+=(_,_)=>action();return b;}
}
internal sealed class LiquidVisualizer: UIView
{
    internal static readonly string[] Modes=["Liquid Flow","Spectrum","Orbit","Waveform"];
    private LiquidFrame frame=LiquidFrame.Empty; private float[] smooth=new float[32];
    private readonly UILabel lyric=new(){TextColor=UIColor.White,BackgroundColor=UIColor.FromRGBA(26,22,43,185),Font=UIFont.BoldSystemFontOfSize(17),Lines=3,TextAlignment=UITextAlignment.Center,Hidden=true};
    internal int Mode{get;set;}
    internal LiquidVisualizer(){BackgroundColor=UIColor.FromRGB(24,21,42);Layer.CornerRadius=22;ClipsToBounds=true;ContentMode=UIViewContentMode.Redraw;AddSubview(lyric);lyric.TranslatesAutoresizingMaskIntoConstraints=false;NSLayoutConstraint.ActivateConstraints([lyric.LeadingAnchor.ConstraintEqualTo(LeadingAnchor,12),lyric.TrailingAnchor.ConstraintEqualTo(TrailingAnchor,-12),lyric.BottomAnchor.ConstraintEqualTo(BottomAnchor,-14)]);}
    internal void Update(LiquidFrame next,string line){frame=next;for(int i=0;i<smooth.Length;i++)smooth[i]+=(next.Bands[i]-smooth[i])*.34f;lyric.Text=line;lyric.Hidden=string.IsNullOrWhiteSpace(line);SetNeedsDisplay();}
    public override void Draw(CGRect rect)
    {
        var ctx=UIGraphics.GetCurrentContext();if(ctx==null)return;Paint(ctx,rect);
    }
    private void Paint(CGContext ctx,CGRect rect)
    {
        double w=rect.Width,h=rect.Height,cx=w/2,cy=h/2,r=Math.Min(w,h)*.24;ctx.SetFillColor(UIColor.FromRGB(24,21,42).CGColor);ctx.FillRect(rect);var colors=LiquidTheme.Colors;
        if(Mode==1){double bw=w/(smooth.Length+2);for(int i=0;i<smooth.Length;i++){double bar=Math.Max(2,smooth[i]*(h*.77));ctx.SetFillColor(colors[i%4].CGColor);ctx.FillRect(new CGRect((i+1)*bw,h*.9-bar,bw*.7,bar));}return;}
        if(Mode==3){for(int k=0;k<3;k++){ctx.SetStrokeColor(colors[k].CGColor);ctx.SetLineWidth(2+k);ctx.BeginPath();for(int i=0;i<frame.Wave.Length;i++){double x=(i/(double)(frame.Wave.Length-1))*w,y=cy+frame.Wave[i]*h*(.31-.06*k)+6*k-6;if(i==0)ctx.MoveTo((nfloat)x,(nfloat)y);else ctx.AddLineToPoint((nfloat)x,(nfloat)y);}ctx.StrokePath();}return;}
        for(int layer=0;layer<4;layer++)
        {
            double extra=Mode==2?layer*9:layer*10+frame.Level*18;ctx.SetStrokeColor(colors[layer].ColorWithAlpha(.8f).CGColor);ctx.SetLineWidth(2+layer*.4f);ctx.BeginPath();
            for(int i=0;i<=96;i++){double angle=i*Math.PI*2/96;int b=(i*32/96+layer*3)%32;double radial=r+extra+smooth[b]*r*(Mode==2?.65:1.15);if(Mode==0)radial+=frame.Level*r*.22*Math.Sin(angle*5+layer);double x=cx+Math.Cos(angle)*radial,y=cy+Math.Sin(angle)*radial;if(i==0)ctx.MoveTo((nfloat)x,(nfloat)y);else ctx.AddLineToPoint((nfloat)x,(nfloat)y);}ctx.ClosePath();ctx.StrokePath();
        }
        ctx.SetFillColor(colors[1].ColorWithAlpha(.2f).CGColor);double d=r*(.6+frame.Level*.85);ctx.FillEllipseInRect(new CGRect(cx-d/2,cy-d/2,d,d));
    }
    internal byte[]? Snapshot()
    {
        if(Bounds.Width<1||Bounds.Height<1)return null;
        using var format=new UIGraphicsImageRendererFormat{Opaque=true,Scale=1};using var renderer=new UIGraphicsImageRenderer(Bounds.Size,format);using var image=renderer.CreateImage(c=>{Paint(c.CGContext,Bounds);if(!lyric.Hidden){c.CGContext.SaveState();c.CGContext.TranslateCTM(lyric.Frame.X,lyric.Frame.Y);lyric.Layer.RenderInContext(c.CGContext);c.CGContext.RestoreState();}});using var data=image.AsJPEG(.82f);return data?.ToArray();
    }
}
internal static class LiquidLyrics
{
    private static readonly Regex Time=new(@"\[(\d{1,3}):(\d{2})(?:[.:](\d{1,3}))?\]");
    internal static string Line(string lyrics,double seconds){if(string.IsNullOrWhiteSpace(lyrics))return "";string current="";double best=-1;bool timed=false;foreach(var line in lyrics.Split('\n')){var m=Time.Match(line);if(!m.Success)continue;timed=true;double t=int.Parse(m.Groups[1].Value)*60+int.Parse(m.Groups[2].Value);if(m.Groups[3].Success)t+=int.Parse(m.Groups[3].Value)/Math.Pow(10,m.Groups[3].Length);if(t<=seconds&&t>=best){best=t;current=Time.Replace(line,"").Trim();}}return timed?current:string.Join("\n",lyrics.Split('\n').Where(x=>!string.IsNullOrWhiteSpace(x)).Take(3));}
}
// Token-scoped LAN-only frame server. The existing TV edition understands /<token>/frame.jpg.
internal sealed class LiquidFrameServer:IDisposable
{
    private TcpListener? listener;private CancellationTokenSource? cancel;private byte[]? frame;private string token="";private int active;
    internal bool Running=>listener!=null;
    internal string Start()
    {
        Dispose();var address=Dns.GetHostAddresses(Dns.GetHostName()).FirstOrDefault(IsPrivate)??System.Net.NetworkInformation.NetworkInterface.GetAllNetworkInterfaces().SelectMany(x=>x.GetIPProperties().UnicastAddresses).Select(x=>x.Address).FirstOrDefault(IsPrivate)??throw new IOException("Connect to the same Wi-Fi network as your television.");
        token=Guid.NewGuid().ToString("N");listener=new TcpListener(address,0);listener.Start(8);cancel=new();var local=listener;var ct=cancel.Token;var secret=token;_ =Task.Run(()=>Accept(local,secret,ct));return $"http://{address}:{((IPEndPoint)local.LocalEndpoint).Port}/{token}/";
    }
    private static bool IsPrivate(IPAddress x){if(x.AddressFamily!=AddressFamily.InterNetwork)return false;byte[] a=x.GetAddressBytes();return a[0]==10||a[0]==192&&a[1]==168||a[0]==172&&a[1]>=16&&a[1]<=31;}
    internal void Publish(byte[]? jpg){if(jpg is {Length:>0 and <8_000_000})Volatile.Write(ref frame,jpg);}
    private async Task Accept(TcpListener server,string secret,CancellationToken ct){while(!ct.IsCancellationRequested){try{var client=await server.AcceptTcpClientAsync(ct);if(Interlocked.Increment(ref active)>4){Interlocked.Decrement(ref active);client.Dispose();continue;}_=Handle(client,secret,ct);}catch{break;}}}
    private async Task Handle(TcpClient client,string secret,CancellationToken ct)
    {
        try{using(client){using var timeout=CancellationTokenSource.CreateLinkedTokenSource(ct);timeout.CancelAfter(TimeSpan.FromSeconds(3));using var stream=client.GetStream();byte[] request=new byte[2048];int size=0;while(size<request.Length){int n=await stream.ReadAsync(request.AsMemory(size,request.Length-size),timeout.Token);if(n==0)return;size+=n;if(Encoding.ASCII.GetString(request,0,size).Contains("\r\n"))break;}string line=Encoding.ASCII.GetString(request,0,size).Split("\r\n")[0];string path="/"+secret+"/";byte[] payload;string type,status="200 OK";
        if(line.StartsWith("GET "+path+"frame.jpg HTTP/",StringComparison.Ordinal)){payload=Volatile.Read(ref frame)??[];type="image/jpeg";if(payload.Length==0)status="503 Service Unavailable";}
        else if(line.StartsWith("GET "+path+" HTTP/",StringComparison.Ordinal)){type="text/html; charset=utf-8";payload=Encoding.UTF8.GetBytes("<!doctype html><meta name=viewport content='width=device-width,initial-scale=1'><style>body{margin:0;background:#18152a;display:grid;place-items:center;height:100vh}img{width:100%;height:100%;object-fit:contain}</style><img id=v><script>const v=document.querySelector('#v');function next(){v.src='frame.jpg?t='+Date.now()}v.onload=()=>setTimeout(next,45);v.onerror=()=>setTimeout(next,400);next()</script>");}
        else{payload=[];type="text/plain";status="404 Not Found";}var head=Encoding.ASCII.GetBytes($"HTTP/1.1 {status}\r\nContent-Type: {type}\r\nContent-Length: {payload.Length}\r\nCache-Control: no-store\r\nConnection: close\r\n\r\n");await stream.WriteAsync(head,timeout.Token);await stream.WriteAsync(payload,timeout.Token);}}
        catch{}finally{Interlocked.Decrement(ref active);}
    }
    public void Dispose(){cancel?.Cancel();listener?.Stop();cancel?.Dispose();listener=null;cancel=null;Volatile.Write(ref frame,null);}
}
