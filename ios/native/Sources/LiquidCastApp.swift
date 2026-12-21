import SwiftUI
import AVKit
import AVFoundation
import UniformTypeIdentifiers

@main struct LiquidCastApp: App {
    var body: some Scene { WindowGroup { ContentView() } }
}

struct AirPlayPicker: UIViewRepresentable {
    func makeUIView(context: Context) -> AVRoutePickerView {
        let picker = AVRoutePickerView()
        picker.prioritizesVideoDevices = true
        picker.activeTintColor = UIColor.systemTeal
        return picker
    }
    func updateUIView(_ uiView: AVRoutePickerView, context: Context) {}
}

struct ContentView: View {
    @State private var url = ""
    @State private var query = ""
    @State private var kind = "filter:videos"
    @State private var xlink = ""
    @State private var selectedTab = 0
    @State private var player = AVPlayer()
    @State private var title = "No media selected"
    @State private var status = "Choose a direct media link or local file."
    @State private var variants: [URL] = []
    @State private var importer = false
    @State private var loading = false
    @State private var tempFile: URL?
    @Environment(\.openURL) var openURL

    var body: some View {
        NavigationStack {
            ScrollView {
                VStack(alignment: .leading, spacing: 16) {
                    HStack {
                        VStack(alignment: .leading) {
                            Text("Liquid Cast").font(.largeTitle.bold())
                            Text("iPhone & iPad • 4.9").foregroundStyle(.secondary)
                        }
                        Spacer()
                        AirPlayPicker().frame(width: 44,height: 44)
                    }
                    Picker("Feature", selection: $selectedTab) {
                        Text("Media").tag(0)
                        Text("X Videos").tag(1)
                        Text("Browse").tag(2)
                    }.pickerStyle(.segmented)
                    if selectedTab == 0 {
                        Text("Direct media URL").font(.headline)
                        TextField("https://…/video.mp4 or .m3u8", text: $url)
                            .textInputAutocapitalization(.never).autocorrectionDisabled().keyboardType(.URL)
                            .textFieldStyle(.roundedBorder)
                        Button("Play / AirPlay") { if let u = safeURL(url) { play(u, title: "Linked media") } else { status = "Enter a valid HTTPS media URL." } }
                            .buttonStyle(.borderedProminent)
                        Button("Choose local video or audio") { importer = true }.buttonStyle(.bordered)
                    } else if selectedTab == 1 {
                        Text("Find X videos").font(.headline)
                        TextField("Keywords or person", text: $query).textFieldStyle(.roundedBorder)
                        Picker("Content", selection: $kind) {
                            Text("All videos").tag("filter:videos")
                            Text("Recorded videos").tag("filter:native_video -filter:periscope")
                            Text("Broadcasts").tag("filter:periscope")
                        }
                        Button("Search X in Safari") {
                            var c = URLComponents(string:"https://x.com/search")!
                            c.queryItems = [.init(name:"q",value:query+" "+kind),.init(name:"f",value:"live")]
                            if let u = c.url { openURL(u) }
                        }.buttonStyle(.borderedProminent)
                        TextField("Paste public X video link",text:$xlink)
                            .textInputAutocapitalization(.never).autocorrectionDisabled().keyboardType(.URL)
                            .textFieldStyle(.roundedBorder)
                        Button(loading ? "Finding video…" : "Resolve public video") {
                            Task { await resolve() }
                        }.buttonStyle(.bordered).disabled(loading)
                        Button("Open post / broadcast in Safari") { if let u = safeURL(xlink) { openURL(u) } }
                        ForEach(variants,id:\.self) { u in
                            Button("Play "+(u.lastPathComponent.isEmpty ? "MP4" : u.lastPathComponent)) {
                                play(u,title:"Public X video")
                            }.lineLimit(1)
                        }
                        Text("Public recorded videos only. For active broadcasts use Safari, or paste a public direct HLS link. X may require sign-in.").font(.footnote).foregroundStyle(.secondary)
                    } else {
                        Text("Streaming catalogs").font(.headline)
                        Link("Find where movies and shows are streaming",destination:URL(string:"https://www.justwatch.com/us")!)
                        Link("X sign in",destination:URL(string:"https://x.com/i/flow/login")!)
                        Link("Live TV directory",destination:URL(string:"https://www.famelack.com/tv/us")!)
                        Link("Open-license media",destination:URL(string:"https://archive.org/")!)
                        Text("This iOS edition uses AirPlay rather than Android Google Cast. Native BitTorrent and VPN controls are not included.").foregroundStyle(.secondary).font(.footnote)
                    }
                    Divider()
                    Text(title).font(.headline)
                    VideoPlayer(player: player).frame(height: 230)
                        .clipShape(RoundedRectangle(cornerRadius: 16))
                    HStack {
                        Button("Play") { player.play() }.buttonStyle(.bordered)
                        Button("Pause") { player.pause() }.buttonStyle(.bordered)
                        Button("Stop") { player.pause();player.replaceCurrentItem(with:nil);title="No media selected" }.buttonStyle(.bordered)
                        Spacer()
                        AirPlayPicker().frame(width:44,height:44)
                    }
                    Text(status).font(.footnote).foregroundStyle(.secondary)
                }.padding(20)
            }.background(Color(red:0.97,green:0.95,blue:0.99))
            .navigationBarHidden(true)
            .fileImporter(isPresented:$importer,allowedContentTypes:[.movie,.audio]) { result in
                do {
                    let source = try result.get()
                    let allowed = source.startAccessingSecurityScopedResource()
                    defer { if allowed { source.stopAccessingSecurityScopedResource() } }
                    let destination = FileManager.default.temporaryDirectory.appendingPathComponent(UUID().uuidString+"-"+source.lastPathComponent)
                    try FileManager.default.copyItem(at:source,to:destination)
                    play(destination,title:source.lastPathComponent)
                    if let old=tempFile { try? FileManager.default.removeItem(at:old) }
                    tempFile=destination
                } catch { status="Could not import file: "+error.localizedDescription }
            }
        }
    }

    func safeURL(_ s:String)->URL? {
        guard let u=URL(string:s.trimmingCharacters(in:.whitespacesAndNewlines)),
              u.scheme=="https",u.host != nil,u.user==nil,u.password==nil,
              u.port==nil || u.port==443 else {return nil}
        return u
    }
    func cdn(_ s:String)->URL? {
        guard let u=safeURL(s),u.host=="video.twimg.com",u.path.lowercased().hasSuffix(".mp4") else{return nil}
        return u
    }
    func play(_ u:URL,title:String) {
        do { try AVAudioSession.sharedInstance().setCategory(.playback);try AVAudioSession.sharedInstance().setActive(true) } catch {}
        player.allowsExternalPlayback=true
        player.replaceCurrentItem(with:AVPlayerItem(url:u));player.play()
        self.title=title;status="Media loaded. Select AirPlay to play on a compatible TV. Source and TV format support vary."
    }
    @MainActor func resolve() async {
        variants=[];loading=true;defer{loading=false}
        guard let u=safeURL(xlink),let host=u.host,
              ["x.com","twitter.com","www.x.com","www.twitter.com","mobile.x.com","mobile.twitter.com"].contains(host) else {
            status="Paste a public X status URL.";return
        }
        let p=u.pathComponents
        guard let i=p.firstIndex(of:"status"),i+1<p.count else {status="Public broadcast links should be opened in Safari. Direct HLS media links can be played from Media.";return}
        let id=p[i+1]
        guard id.range(of:"^[0-9]{8,25}$",options:.regularExpression) != nil else {status="Invalid X post ID.";return}
        for base in ["https://api.fxtwitter.com/status/","https://api.vxtwitter.com/i/status/"] {
            do {
                var req=URLRequest(url:URL(string:base+id)!);req.timeoutInterval=18
                let (data,res)=try await URLSession.shared.data(for:req)
                guard let response=res as? HTTPURLResponse,response.statusCode==200,data.count<=2_000_000,
                      let root=try JSONSerialization.jsonObject(with:data) as? [String:Any] else {continue}
                let t=root["tweet"] as? [String:Any] ?? root
                let media=t["media"] as? [String:Any] ?? [:]
                var links:[String]=[]
                if let v=(media["videos"] as? [[String:Any]])?.first {
                    if let s=v["url"] as? String { links.append(s) }
                    for key in ["variants","formats"] {links += (v[key] as? [[String:Any]] ?? []).compactMap{$0["url"] as? String}}
                }
                links += (t["media_extended"] as? [[String:Any]] ?? []).filter{$0["type"] as? String=="video"}.compactMap{$0["url"] as? String}
                var seen=Set<URL>();variants=links.compactMap{cdn($0)}.filter{seen.insert($0).inserted}
                if !variants.isEmpty {status="Choose a public video quality.";return}
            } catch {}
        }
        status="Public MP4 unavailable. Open the original post in Safari."
    }
}
