// LM Pastel audio signal analysis. Pure managed FFT; no synthetic motion during silence.
namespace AnimaSeek.iOS.Liquid;
internal sealed record LiquidFrame(float[] Bands,float[] Wave,float Level) { internal static readonly LiquidFrame Empty=new(new float[32],new float[128],0); }
internal static class LiquidSpectrum
{
    internal const int N=2048;
    internal static LiquidFrame Analyze(float[] input,int count,double rate)
    {
        if (count<=0 || rate<=0) return LiquidFrame.Empty;
        count=Math.Min(Math.Min(count,input.Length),N); double[] re=new double[N], im=new double[N]; double energy=0;
        for(int k=0;k<count;k++){double v=float.IsFinite(input[k])?input[k]:0;energy+=v*v;re[k]=v*(.5-.5*Math.Cos(2*Math.PI*k/(N-1)));}
        for(int i=1,j=0;i<N;i++){int bit=N>>1;while((j&bit)!=0){j^=bit;bit>>=1;}j^=bit;if(i<j)(re[i],re[j])=(re[j],re[i]);}
        for(int len=2;len<=N;len<<=1){int half=len/2;for(int start=0;start<N;start+=len)for(int k=0;k<half;k++){double angle=-2*Math.PI*k/len,c=Math.Cos(angle),s=Math.Sin(angle);int a=start+k,b=a+half;double x=re[b]*c-im[b]*s,y=re[b]*s+im[b]*c;re[b]=re[a]-x;im[b]=im[a]-y;re[a]+=x;im[a]+=y;}}
        static float Compress(double value)=>(float)Math.Clamp(Math.Log(1+8*Math.Max(0,value-.001))/Math.Log(9),0,1);
        float[] bands=new float[32],wave=new float[128];double max=Math.Min(12000,rate*.45), min=40;
        for(int i=0;i<bands.Length;i++){int lo=Math.Clamp((int)(min*Math.Pow(max/min,i/(double)bands.Length)*N/rate),1,N/2-1),hi=Math.Clamp((int)Math.Ceiling(min*Math.Pow(max/min,(i+1d)/bands.Length)*N/rate),lo,N/2-1);double peak=0;for(int k=lo;k<=hi;k++)peak=Math.Max(peak,Math.Sqrt(re[k]*re[k]+im[k]*im[k])*4/N);bands[i]=Compress(peak);}
        for(int i=0;i<wave.Length;i++)wave[i]=Math.Clamp(input[Math.Min(count-1,(int)(count*i/(double)wave.Length))],-1,1);
        return new(bands,wave,Compress(Math.Sqrt(energy/count)));
    }
}
