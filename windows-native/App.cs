// <copyright file="App.cs" company="LM Pastel">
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

using System.Windows;
using System.IO;
namespace LMPastel;
internal static class App
{
 [STAThread] public static void Main(string[] args){
  if(args.Contains("--self-test")){
   var marker=args.SkipWhile(x=>x!="--self-test").Skip(1).First();try{SelfTest();File.WriteAllText(marker,"LM_PASTEL_WINDOWS_PASS");}catch(Exception e){File.WriteAllText(marker,e.ToString());Environment.ExitCode=1;}return;
  }
  var app=new Application();var window=new MainWindow();if(args.Contains("--ui-smoke")){var path=args.SkipWhile(x=>x!="--ui-smoke").Skip(1).First();window.Loaded+=(s,e)=>{var timer=new System.Windows.Threading.DispatcherTimer{Interval=TimeSpan.FromSeconds(3)};timer.Tick+=(a,b)=>{timer.Stop();File.WriteAllText(path,"LM_PASTEL_WINDOWS_UI_PASS");window.Close();};timer.Start();};}app.Run(window);
 }
 static void SelfTest(){
  if(PlaybackOrder.AfterEnd(0,2,3)!=-1||PlaybackOrder.AfterEnd(1,1,3)!=1||PlaybackOrder.AfterEnd(2,2,3)!=0||PlaybackOrder.AfterEnd(0,0,3)!=1)throw new Exception("Repeat cycle failure");
  string root=Path.Combine(Path.GetTempPath(),"lm-test-"+Guid.NewGuid().ToString("N"));Directory.CreateDirectory(root);
  try{string a=Path.Combine(root,"selected");string b=Path.Combine(root,"excluded");Directory.CreateDirectory(a);Directory.CreateDirectory(b);
   using(var w=new NAudio.Wave.WaveFileWriter(Path.Combine(a,"01 test.wav"),new NAudio.Wave.WaveFormat(44100,16,1))){var data=new byte[44100*2];w.Write(data,0,data.Length);}
   File.Copy(Path.Combine(a,"01 test.wav"),Path.Combine(b,"excluded.wav"));var songs=Catalog.Scan([a,a]);if(songs.Count!=1||!songs[0].Path.StartsWith(a))throw new Exception("Selected source failure");
   if(Catalog.Uniform(songs[0],1,3,"Song")!="01-03 Song.wav")throw new Exception("Uniform filename failure");
   var newPath=Catalog.Apply(songs[0],new(),true);if(!File.Exists(newPath))throw new Exception("Rename failure");
   using var r=new NAudio.Wave.AudioFileReader(newPath);var meter=new Meter(r);var buffer=new float[2048];if(meter.Read(buffer,0,buffer.Length)<=0||meter.Bands().Length!=48)throw new Exception("PCM failure");
  }finally{Directory.Delete(root,true);}
 }
}
