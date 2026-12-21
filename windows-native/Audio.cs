// <copyright file="Audio.cs" company="LM Pastel">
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

using NAudio.Wave;
using NAudio.Wave.SampleProviders;
using NAudio.Dsp;
namespace LMPastel;
internal sealed class Meter : ISampleProvider
{
 readonly ISampleProvider input;readonly float[] samples=new float[1024];int pos;readonly object guard=new();
 public Meter(ISampleProvider source)=>input=source;
 public WaveFormat WaveFormat=>input.WaveFormat;
 public int Read(float[] buffer,int offset,int count){int n=input.Read(buffer,offset,count);int ch=WaveFormat.Channels;lock(guard)for(int i=0;i+ch<=n;i+=ch){float x=0;for(int k=0;k<ch;k++)x+=buffer[offset+i+k];samples[pos]=x/ch;pos=(pos+1)%samples.Length;}return n;}
 public float[] Bands(){var z=new Complex[1024];lock(guard)for(int i=0;i<1024;i++)z[i].X=samples[(pos+i)%1024]*(float)FastFourierTransform.HannWindow(i,1024);
 FastFourierTransform.FFT(true,10,z);float[] a=new float[48];for(int i=0;i<a.Length;i++){int lo=Math.Max(1,(int)Math.Pow(510,i/48.0)),hi=Math.Max(lo+1,(int)Math.Pow(510,(i+1)/48.0));float v=0;for(int j=lo;j<Math.Min(512,hi);j++)v=Math.Max(v,MathF.Sqrt(z[j].X*z[j].X+z[j].Y*z[j].Y));a[i]=Math.Min(1,MathF.Sqrt(v*10));}return a;}
}
internal sealed class Player:IDisposable
{
 WaveStream? reader;WaveOutEvent? device; Meter? meter; public event Action? Ended; bool stopping;
 public bool Playing=>device?.PlaybackState==PlaybackState.Playing;
 public TimeSpan Length=>reader?.TotalTime??TimeSpan.Zero;
 public TimeSpan Position=>reader?.CurrentTime??TimeSpan.Zero;
 public float Volume{get=>device?.Volume??0.8f;set{if(device!=null)device.Volume=value;}}
 public void Seek(double fraction){if(reader!=null)reader.CurrentTime=TimeSpan.FromTicks((long)(reader.TotalTime.Ticks*Math.Clamp(fraction,0,1)));}
 public void Start(string file){Dispose();stopping=false;
  try{reader=new AudioFileReader(file);}catch{reader=new MediaFoundationReader(file);}
  meter=new Meter(reader.ToSampleProvider());device=new WaveOutEvent{DesiredLatency=120,Volume=0.8f};device.Init(meter.ToWaveProvider());device.PlaybackStopped+=(s,e)=>{if(!stopping)Ended?.Invoke();};device.Play();
 }
 public void Toggle(){if(device==null)return;if(Playing)device.Pause();else device.Play();}
 public float[] Bands()=>Playing?meter?.Bands()??new float[48]:new float[48];
 public void Dispose(){stopping=true;if(device!=null){device.Stop();device.Dispose();device=null;}reader?.Dispose();reader=null;meter=null;}
}

internal static class PlaybackOrder{
 public static int AfterEnd(int mode,int index,int count)=>count<=0||index<0||index>=count?-1:mode==1?index:index+1<count?index+1:mode==2?0:-1;
}
