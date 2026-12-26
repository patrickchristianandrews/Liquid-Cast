import AVFoundation
import CryptoKit
import UIKit
import UniformTypeIdentifiers
import WebKit

// Shows the reader, which lives inside the app, and connects it to the iPhone or iPad: files, voice, camera and sharing.

@main final class AppDelegate: UIResponder, UIApplicationDelegate {
    func application(_ a: UIApplication, configurationForConnecting s: UISceneSession, options: UIScene.ConnectionOptions) -> UISceneConfiguration {
        let c = UISceneConfiguration(name: nil, sessionRole: s.role)
        c.delegateClass = SceneDelegate.self
        return c
    }
}

final class SceneDelegate: UIResponder, UIWindowSceneDelegate {
    var window: UIWindow?
    private let page = Reader()
    func scene(_ scene: UIScene, willConnectTo session: UISceneSession, options o: UIScene.ConnectionOptions) {
        guard let s = scene as? UIWindowScene else { return }
        let w = UIWindow(windowScene: s)
        w.rootViewController = page
        w.makeKeyAndVisible()
        window = w
        page.receive(o.urlContexts.map { $0.url })
    }
    func scene(_ scene: UIScene, openURLContexts c: Set<UIOpenURLContext>) { page.receive(c.map { $0.url }) }
}

let teal = UIColor(red: 12 / 255, green: 70 / 255, blue: 80 / 255, alpha: 1)

/// New versions of the reader's pages, kept beside the ones that came with the app and used the next time it opens.
/// Only packs signed with the owner's private key are accepted. If one ever fails to start, the app goes back to its own pages.
final class Pack {
    static let shell = 2, key = "MFkwEwYHKoZIzj0CAQYIKoZIzj0DAQcDQgAEGvRa1C818PmBccqzwi7XkLCKBxNrUeCx6rroFx9eOHYCVG6pA4aTCi0pZTx07kY68kaAPMEcyIYGh8x8+PaEDw==", list = URL(string: "https://lucidfluid.com/updates.json")!, from = "https://lucidfluid.com/"
    private let root = FileManager.default.urls(for: .applicationSupportDirectory, in: .userDomainMask)[0].appendingPathComponent("pages", isDirectory: true)
    private let d = UserDefaults.standard, fm = FileManager.default
    private let built: Int
    private(set) var live: URL?
    private var last = Date.distantPast
    var version: Int { live.flatMap { Int($0.lastPathComponent) } ?? built }

    init() {
        built = Bundle.main.url(forResource: "version", withExtension: "txt", subdirectory: "www").flatMap { try? String(contentsOf: $0, encoding: .utf8) }.flatMap { Int($0.trimmingCharacters(in: .whitespacesAndNewlines)) } ?? 0
        let v = d.integer(forKey: "pages.v"), tries = d.integer(forKey: "pages.tries")
        guard v > 0 else { return }
        if v <= built || d.integer(forKey: "pages.shell") > Pack.shell || tries > 3 {
            if tries > 3 { d.set(v, forKey: "pages.bad") }
            d.set(0, forKey: "pages.v"); d.set(0, forKey: "pages.tries"); try? fm.removeItem(at: root)
        } else { let u = root.appendingPathComponent(String(v), isDirectory: true); if fm.fileExists(atPath: u.path) { live = u } }
    }
    func trying() { if live != nil { d.set(d.integer(forKey: "pages.tries") + 1, forKey: "pages.tries") } }
    /// The page never came up: back to the app's own pages now. False when it is already using them.
    func fail() -> Bool {
        guard let u = live else { return false }
        let v = Int(u.lastPathComponent) ?? 0
        live = nil; d.set(v, forKey: "pages.bad"); d.set(0, forKey: "pages.tries"); if d.integer(forKey: "pages.v") == v { d.set(0, forKey: "pages.v") }
        try? fm.removeItem(at: u)
        return true
    }
    func good() { if live != nil { d.set(0, forKey: "pages.tries") } }
    func file(_ p: String) -> URL? { guard let u = live?.appendingPathComponent(p), fm.fileExists(atPath: u.path) else { return nil }; return u }
    private func wants(_ v: Int, _ shell: Int) -> Bool { shell <= Pack.shell && v > version && v > d.integer(forKey: "pages.v") && v != d.integer(forKey: "pages.bad") }

    func take(_ data: Data, _ sig: String) throws -> Bool {
        guard let k = Data(base64Encoded: Pack.key), let s = Data(base64Encoded: sig), try P256.Signing.PublicKey(derRepresentation: k).isValidSignature(P256.Signing.ECDSASignature(derRepresentation: s), for: data),
              let o = try JSONSerialization.jsonObject(with: data) as? [String: Any], let v = o["v"] as? Int, let shell = o["shell"] as? Int, let files = o["files"] as? [String: String], wants(v, shell), files["index.html"] != nil else { return false }
        let t = root.appendingPathComponent("new", isDirectory: true), to = root.appendingPathComponent(String(v), isDirectory: true)
        try? fm.removeItem(at: t); try? fm.removeItem(at: to)
        for (n, b) in files {
            guard n.range(of: "^[A-Za-z0-9._-]+(/[A-Za-z0-9._-]+)*$", options: .regularExpression) != nil, !n.contains(".."), let x = Data(base64Encoded: b) else { return false }
            let u = t.appendingPathComponent(n)
            try fm.createDirectory(at: u.deletingLastPathComponent(), withIntermediateDirectories: true); try x.write(to: u, options: .atomic)
        }
        try fm.moveItem(at: t, to: to)
        d.set(shell, forKey: "pages.shell"); d.set(0, forKey: "pages.tries"); d.set(v, forKey: "pages.v")
        for u in (try? fm.contentsOfDirectory(at: root, includingPropertiesForKeys: nil)) ?? [] where u.lastPathComponent != String(v) && u.lastPathComponent != live?.lastPathComponent { try? fm.removeItem(at: u) }
        return true
    }

    /// Asked when the app opens and when it comes back after an hour. Nothing about the reader or the books is sent.
    func check(_ done: @escaping () -> Void) {
        guard Date().timeIntervalSince(last) > 3600 else { return }
        last = Date()
        func get(_ u: URL, _ then: @escaping (Data) -> Void) {
            var r = URLRequest(url: u, cachePolicy: .reloadIgnoringLocalCacheData, timeoutInterval: 30); r.httpShouldHandleCookies = false
            URLSession.shared.dataTask(with: r) { b, a, _ in DispatchQueue.main.async { if let b = b, (a as? HTTPURLResponse)?.statusCode == 200, b.count < 24 << 20 { then(b) } else { self.last = .distantPast } } }.resume()
        }
        get(Pack.list) { b in
            guard let o = (try? JSONSerialization.jsonObject(with: b)) as? [String: Any], let l = (o["apps"] as? [String: Any])?["liquidreader"] as? [String: Any], let p = l["pages"] as? [String: Any],
                  let v = p["v"] as? Int, let s = p["shell"] as? Int, let a = p["url"] as? String, let sig = p["sig"] as? String, a.hasPrefix(Pack.from), let u = URL(string: a), self.wants(v, s) else { return }
            get(u) { if (try? self.take($0, sig)) == true { done() } }
        }
    }
}

/// Serves the reader's own files, and books handed over by other apps, without any website.
final class Files: NSObject, WKURLSchemeHandler {
    static let scheme = "liquidreader"
    private let types = ["html": "text/html", "js": "text/javascript", "json": "application/json", "woff2": "font/woff2", "png": "image/png"]
    private var live = Set<ObjectIdentifier>()
    var inbox: [String: URL] = [:]
    var pack = Pack()

    func webView(_ v: WKWebView, start t: WKURLSchemeTask) {
        guard let u = t.request.url else { return }
        if u.path.hasPrefix("/_net") { return net.start(t) }
        let id = ObjectIdentifier(t as AnyObject)
        live.insert(id)
        var file: URL?
        var once = false
        if u.path.hasPrefix("/_in/") { file = inbox.removeValue(forKey: String(u.path.dropFirst(5))); once = true }
        else if !u.path.contains("..") { let p = u.path == "/" || u.path.isEmpty ? "/index.html" : u.path; file = pack.file(String(p.dropFirst())) ?? Bundle.main.resourceURL?.appendingPathComponent("www" + p) }
        DispatchQueue.global(qos: .userInitiated).async {
            let d = file.flatMap { try? Data(contentsOf: $0, options: .mappedIfSafe) }
            DispatchQueue.main.async {
                // the page may have moved on; answering a cancelled request would crash the app
                guard self.live.remove(id) != nil else { return }
                let type = self.types[u.pathExtension.lowercased()] ?? (u.path == "/" ? "text/html" : "application/octet-stream")
                let head = ["Content-Type": type, "Content-Length": String(d?.count ?? 0), "Cache-Control": "no-store", "Access-Control-Allow-Origin": "*"]
                t.didReceive(HTTPURLResponse(url: u, statusCode: d == nil ? 404 : 200, httpVersion: "HTTP/1.1", headerFields: head)!)
                t.didReceive(d ?? Data())
                t.didFinish()
                if once, let f = file { try? FileManager.default.removeItem(at: f) }
            }
        }
    }
    private let net = Net()
    func webView(_ v: WKWebView, stop t: WKURLSchemeTask) { live.remove(ObjectIdentifier(t as AnyObject)); net.stop(t) }
}

/// Fetches public web addresses for the free library. Nothing about the reader is sent. Addresses inside the home are refused.
final class Net: NSObject, URLSessionDataDelegate {
    private var jobs: [Int: WKURLSchemeTask] = [:], tasks: [ObjectIdentifier: URLSessionDataTask] = [:]
    private lazy var session: URLSession = {
        let c = URLSessionConfiguration.ephemeral
        c.httpShouldSetCookies = false; c.httpCookieAcceptPolicy = .never; c.urlCache = nil; c.timeoutIntervalForRequest = 45; c.timeoutIntervalForResource = 6 * 3600
        c.httpAdditionalHeaders = ["User-Agent": "LiquidReader/\(Bundle.main.infoDictionary?["CFBundleShortVersionString"] as? String ?? "1") (+https://lucidfluid.com)", "Accept": "*/*"]
        return URLSession(configuration: c, delegate: self, delegateQueue: .main)
    }()
    private func safe(_ u: URL?) -> URL? {
        guard let u = u, var c = URLComponents(url: u, resolvingAgainstBaseURL: true) else { return nil }
        if c.scheme == "http" { c.scheme = "https"; if c.port == 80 { c.port = nil } }
        let h = (c.host ?? "").lowercased()
        guard c.scheme == "https", h.contains("."), !h.contains(":"), ![".local", ".localhost", ".lan", ".home", ".box", ".internal", ".home.arpa"].contains(where: { h.hasSuffix($0) }), h.range(of: "^[0-9.]+$", options: .regularExpression) == nil else { return nil }
        return c.url
    }
    private func end(_ t: WKURLSchemeTask, _ status: Int) { t.didReceive(HTTPURLResponse(url: t.request.url!, statusCode: status, httpVersion: "HTTP/1.1", headerFields: ["Content-Length": "0"])!); t.didFinish() }
    func start(_ t: WKURLSchemeTask) {
        let s = t.request.url.flatMap { URLComponents(url: $0, resolvingAgainstBaseURL: false) }?.queryItems?.first { $0.name == "u" }?.value
        guard let u = safe(s.flatMap { URL(string: $0) ?? $0.addingPercentEncoding(withAllowedCharacters: .urlFragmentAllowed).flatMap { URL(string: $0) } }) else { return end(t, 403) }
        let d = session.dataTask(with: u)
        jobs[d.taskIdentifier] = t; tasks[ObjectIdentifier(t as AnyObject)] = d
        d.resume()
    }
    // the page changed its mind; answering after this would crash the app
    func stop(_ t: WKURLSchemeTask) { if let d = tasks.removeValue(forKey: ObjectIdentifier(t as AnyObject)) { jobs[d.taskIdentifier] = nil; d.cancel() } }
    func urlSession(_ s: URLSession, task: URLSessionTask, willPerformHTTPRedirection r: HTTPURLResponse, newRequest n: URLRequest, completionHandler done: @escaping (URLRequest?) -> Void) { done(safe(n.url).map { URLRequest(url: $0) }) }
    func urlSession(_ s: URLSession, dataTask d: URLSessionDataTask, didReceive a: URLResponse, completionHandler done: @escaping (URLSession.ResponseDisposition) -> Void) {
        guard let t = jobs[d.taskIdentifier], let r = a as? HTTPURLResponse, r.mimeType?.lowercased() != "multipart/x-mixed-replace" else { return done(.cancel) }
        var h = ["Content-Type": r.value(forHTTPHeaderField: "Content-Type") ?? "application/octet-stream", "Cache-Control": "no-store", "X-Content-Type-Options": "nosniff", "Content-Security-Policy": "sandbox; default-src 'none'", "X-From": (r.url ?? t.request.url!).absoluteString]
        if r.value(forHTTPHeaderField: "Content-Encoding") == nil, r.expectedContentLength > 0 { h["X-Length"] = String(r.expectedContentLength) }
        if let c = r.value(forHTTPHeaderField: "Content-Disposition") { h["Content-Disposition"] = c }
        let status = (300..<400).contains(r.statusCode) ? 403 : r.statusCode
        t.didReceive(HTTPURLResponse(url: t.request.url!, statusCode: status, httpVersion: "HTTP/1.1", headerFields: h)!)
        done(.allow)
    }
    func urlSession(_ s: URLSession, dataTask d: URLSessionDataTask, didReceive b: Data) { jobs[d.taskIdentifier]?.didReceive(b) }
    func urlSession(_ s: URLSession, task d: URLSessionTask, didCompleteWithError e: Error?) {
        guard let t = jobs.removeValue(forKey: d.taskIdentifier) else { return }
        tasks[ObjectIdentifier(t as AnyObject)] = nil
        if let e = e { t.didFailWithError(e) } else { t.didFinish() }
    }
}

/// Stops the page from keeping the whole window alive.
final class Relay: NSObject, WKScriptMessageHandlerWithReply {
    weak var to: Reader?
    init(_ r: Reader) { to = r }
    func userContentController(_ c: WKUserContentController, didReceive m: WKScriptMessage, replyHandler reply: @escaping (Any?, String?) -> Void) {
        guard let r = to, m.frameInfo.isMainFrame, m.frameInfo.securityOrigin.protocol == Files.scheme, let a = m.body as? [Any], let n = a.first as? String else { return reply(nil, "no") }
        r.phone(n, Array(a.dropFirst()), reply)
    }
}

final class Reader: UIViewController, WKNavigationDelegate, WKUIDelegate, AVSpeechSynthesizerDelegate {
    private let home = URL(string: Files.scheme + "://app/index.html")!
    private var web: WKWebView!
    private let files = Files()
    private var ready = false, light = false
    private var waiting: [(url: URL, name: String, type: String)] = []
    private var out: (url: URL, handle: FileHandle)?
    private let voice = AVSpeechSynthesizer()
    private var speaking = 0, playing = false
    private var lines: [ObjectIdentifier: Int] = [:]

    override var preferredStatusBarStyle: UIStatusBarStyle { light ? .darkContent : .lightContent }
    // the page has its own left and right swipes, so the system's edge gestures wait for a second swipe
    override var preferredScreenEdgesDeferringSystemGestures: UIRectEdge { .bottom }

    override func viewDidLoad() {
        super.viewDidLoad()
        view.backgroundColor = teal
        voice.delegate = self
        let c = WKWebViewConfiguration()
        c.setURLSchemeHandler(files, forURLScheme: Files.scheme)
        c.allowsInlineMediaPlayback = true
        c.mediaTypesRequiringUserActionForPlayback = []
        c.suppressesIncrementalRendering = true
        c.userContentController.addScriptMessageHandler(Relay(self), contentWorld: .page, name: "phone")
        if let u = Bundle.main.url(forResource: "shim", withExtension: "js"), let s = try? String(contentsOf: u, encoding: .utf8) {
            let v = Bundle.main.infoDictionary?["CFBundleShortVersionString"] as? String ?? "1.0"
            c.userContentController.addUserScript(WKUserScript(source: s.replacingOccurrences(of: "__VERSION__", with: v), injectionTime: .atDocumentStart, forMainFrameOnly: true))
        }
        web = WKWebView(frame: view.bounds, configuration: c)
        web.autoresizingMask = [.flexibleWidth, .flexibleHeight]
        web.isOpaque = false
        web.backgroundColor = teal
        web.scrollView.backgroundColor = teal
        web.scrollView.contentInsetAdjustmentBehavior = .never
        web.scrollView.bounces = false
        web.scrollView.isScrollEnabled = false
        web.scrollView.pinchGestureRecognizer?.isEnabled = false
        web.allowsLinkPreview = false
        web.allowsBackForwardNavigationGestures = false
        web.navigationDelegate = self
        web.uiDelegate = self
        view.addSubview(web)
        NotificationCenter.default.addObserver(self, selector: #selector(interrupted(_:)), name: AVAudioSession.interruptionNotification, object: nil)
        NotificationCenter.default.addObserver(self, selector: #selector(look), name: UIApplication.didBecomeActiveNotification, object: nil)
        NotificationCenter.default.addObserver(self, selector: #selector(rerouted(_:)), name: AVAudioSession.routeChangeNotification, object: nil)
        let tmp = FileManager.default.temporaryDirectory
        for n in (try? FileManager.default.contentsOfDirectory(atPath: tmp.path)) ?? [] where n == "out" || UUID(uuidString: n) != nil { try? FileManager.default.removeItem(at: tmp.appendingPathComponent(n)) }
        begin()
        #if TRIAL
        trial()
        #endif
    }

    #if TRIAL
    // Only in the build that is checked on the simulator, never in the app people install.
    private func trial() {
        func run(_ n: String, _ s: String) async { do { let v = try await web.callAsyncJavaScript(s, contentWorld: .page); NSLog("TRIAL %@ = %@", n, String(describing: v ?? "nil")) } catch { NSLog("TRIAL %@ FAILED %@", n, String(describing: error)) } }
        func rest(_ t: Double) async { try? await Task.sleep(nanoseconds: UInt64(t * 1e9)) }
        Task { @MainActor in
            for _ in 0..<130 where !ready { await rest(0.5) }
            NSLog("TRIAL ready = %d", ready ? 1 : 0)
            await run("start", "window.E=[];addEventListener('error',e=>E.push(e.message));addEventListener('unhandledrejection',e=>E.push(String(e.reason)));localStorage.setItem('lr.hint','1');return JSON.stringify(['pages',LR.v,reader.books.length,reader.books.map(b=>b.kind+':'+(b.src||0)),!!document.createElement('canvas').getContext('webgl'),getComputedStyle(document.documentElement).getPropertyValue('--st')||'',innerWidth,innerHeight])")
            if ProcessInfo.processInfo.arguments.contains("again") || ProcessInfo.processInfo.arguments.contains("rescue") {
                await run("reopen", "const b=reader.books.find(b=>b.kind==='epub');if(!b)return 'BOOK GONE';await reader.open(b);await new Promise(r=>setTimeout(r,2500));return JSON.stringify([document.querySelector('#ttl').textContent,reader.s.view,reader.s.N,E])")
                if ProcessInfo.processInfo.arguments.contains("again"), let u = Bundle.main.url(forResource: "trial2", withExtension: "pack"), let b = try? Data(contentsOf: u), let s = try? String(contentsOf: u.appendingPathExtension("sig"), encoding: .utf8) { NSLog("TRIAL broken update taken = %@", String(describing: try? files.pack.take(b, s))) }
                NSLog("TRIAL SHOT again"); await rest(4); NSLog("TRIAL END"); return
            }
            if let u = Bundle.main.url(forResource: "trial", withExtension: "pack"), let b = try? Data(contentsOf: u), let s = try? String(contentsOf: u.appendingPathExtension("sig"), encoding: .utf8) {
                var bad = b; bad[bad.count / 2] ^= 1
                NSLog("TRIAL pack changed by someone = %@, real pack = %@", String(describing: try? files.pack.take(bad, s)), String(describing: try? files.pack.take(b, s)))
            }
            NSLog("TRIAL SHOT shelf"); await rest(4)
            for n in ["pdf", "epub"] {
                let to = FileManager.default.temporaryDirectory.appendingPathComponent("trial." + n)
                try? FileManager.default.removeItem(at: to)
                if let u = Bundle.main.url(forResource: "trial", withExtension: n) { try? FileManager.default.copyItem(at: u, to: to) }
                receive([to])
                await run(n + " wait", "for(let k=0;k<160;k++){if(document.querySelector('#busy').hidden&&(document.querySelector('#dlg').open||reader.s.cur))break;await new Promise(r=>setTimeout(r,250))}return 1"); await rest(1)
                await run(n + " in", "const d=document.querySelector('#dlg');const w=d.open?d.innerText.slice(0,60):'';if(d.open)d.close();for(let k=0;k<80&&!(reader.s.cur&&reader.s.N>1&&reader.s.L);k++)await new Promise(r=>setTimeout(r,250));await new Promise(r=>setTimeout(r,1200));return JSON.stringify([document.querySelector('#ttl').textContent,reader.s.N,document.querySelector('#toast').textContent,w,E])")
                await run(n + " turn", "reader.go(1);await new Promise(r=>setTimeout(r,1500));reader.go(1);await new Promise(r=>setTimeout(r,1500));return JSON.stringify([reader.s.view,E])")
                NSLog("TRIAL SHOT %@", n); await rest(4)
                await run(n + " curl", "reader.peek(.45,.3,1);return 1"); NSLog("TRIAL SHOT %@-curl", n); await rest(4); await run(n + " uncurl", "reader.unpeek();return 1")
            }
            await run("listen", "document.querySelector('#read').classList.remove('off');const v0=reader.s.view;document.querySelector('#bTts').click();const w0=Date.now();while(reader.s.view===v0&&Date.now()-w0<75000)await new Promise(r=>setTimeout(r,500));const t=document.querySelector('#bTts').innerText;reader.quiet();return JSON.stringify([t,v0,reader.s.view,document.querySelector('#toast').textContent,E])")
            await run("look", "document.querySelector('#read').classList.remove('off');document.querySelector('#bLook').click();await new Promise(r=>setTimeout(r,600));document.querySelector('.rooms button:nth-child(2)').click();return 1"); NSLog("TRIAL SHOT look"); await rest(4)
            await run("back to shelf", "reader.shut();await new Promise(r=>setTimeout(r,800));return JSON.stringify([reader.books.map(b=>b.title+' '+b.kind),E])")
            await run("link", "const till=async(f,ms=60000)=>{const t=Date.now();while(Date.now()-t<ms){if(f())return true;await new Promise(r=>setTimeout(r,200))}return false};const $=i=>document.getElementById(i);Find.show();Find.fromLink('https://github.com/patrickchristianandrews/liquid-cast/raw/liquid-reader-iphone/android-check/River%20Link.epub');await till(()=>reader.s.cur&&reader.s.N>1);const r=[$('ttl').textContent,$('toast').textContent,$('dlg').innerText.slice(0,60)];reader.s.cur&&reader.shut();return JSON.stringify(r)")
            await run("audiobook", "const till=async(f,ms=60000)=>{const t=Date.now();while(Date.now()-t<ms){if(f())return true;await new Promise(r=>setTimeout(r,200))}return false};const $=i=>document.getElementById(i);Find.hide();await Ear.open(await Ear.fromWeb({title:'Test Listen',author:'A Reader',key:'t',tracks:[1,2,3].map(k=>({t:'Part '+k,n:'p'+k,u:'https://github.com/patrickchristianandrews/liquid-cast/raw/liquid-reader-iphone/android-check/part'+k+'.mp3',d:0,z:0}))}));await till(()=>Ear.au.currentTime>1);await till(()=>Ear.b.tracks.every(t=>t.s));return JSON.stringify([Ear.on,Ear.au.currentTime,Ear.b.tracks.map(t=>[t.s,Math.round(t.d)]),$('earN').textContent,$('toast').textContent])")
            NSLog("TRIAL SHOT player"); await rest(4)
            await run("saved part plays", "const till=async(f,ms=60000)=>{const t=Date.now();while(Date.now()-t<ms){if(f())return true;await new Promise(r=>setTimeout(r,200))}return false};const $=i=>document.getElementById(i);Ear.key('next');await new Promise(r=>setTimeout(r,500));const ok=await till(()=>Ear.b.src===1&&Ear.au.currentTime>1,20000);return JSON.stringify([ok,Ear.au.src.slice(0,5),Ear.au.currentTime,Ear.au.error&&Ear.au.error.message,E])")
            UIApplication.shared.perform(NSSelectorFromString("suspend")); await rest(25)
            await run("put away for 25 seconds", "return JSON.stringify([document.hidden,Ear.on,Ear.b.src,Ear.au.currentTime])")
            await run("own recording", "const till=async(f,ms=60000)=>{const t=Date.now();while(Date.now()-t<ms){if(f())return true;await new Promise(r=>setTimeout(r,200))}return false};const $=i=>document.getElementById(i);Ear.pause();const f=await(await fetch('/_net/?u='+encodeURIComponent('https://github.com/patrickchristianandrews/liquid-cast/raw/liquid-reader-iphone/android-check/My%20Recording.mp3'))).blob();Shelf.addFiles([new File([f],'My Recording.mp3',{type:'audio/mpeg'})]);const ok=await till(()=>Ear.b.title!=='Test Listen'&&Ear.au.currentTime>0,20000);const r=[ok,Ear.b.title,Ear.b.tracks[0].d];Ear.pause();Ear.hide();return JSON.stringify(r)")
            await run("not allowed inside", "const s=[];for(const u of ['https://192.168.1.1/','https://localhost/','file:///etc/hosts','https://10.0.0.1:8080/x'])s.push((await fetch('/_net/?u='+encodeURIComponent(u))).status);return s.join()")
            await run("move", "document.querySelector('#move').click();return 1"); NSLog("TRIAL SHOT move"); await rest(4)
            await run("save", "document.querySelector('#dlg').close();document.querySelector('#move').click();await new Promise(r=>setTimeout(r,300));[...document.querySelectorAll('#dlg button')].find(b=>b.textContent==='Save a file').click();await new Promise(r=>setTimeout(r,3000));const m=document.querySelector('#dlg').innerText;[...document.querySelectorAll('#dlg button')].find(b=>b.textContent==='Send').click();await new Promise(r=>setTimeout(r,8000));return JSON.stringify([m,E])")
            NSLog("TRIAL sheet = %@", String(describing: presentedViewController.map { type(of: $0) }))
            NSLog("TRIAL SHOT share"); await rest(4)
            NSLog("TRIAL END")
        }
    }
    #endif

    @objc private func look() { files.pack.check { [weak self] in guard let self = self, self.ready else { return }; self.js("LR.fresh&&LR.fresh()") } }
    // if new pages do not come up while the app is on screen, the app's own are used
    private func begin() {
        ready = false; files.pack.trying(); web.load(URLRequest(url: home)); starts += 1; watch(starts)
    }
    private var starts = 0
    private func watch(_ n: Int) {
        DispatchQueue.main.asyncAfter(deadline: .now() + 20) { [weak self] in
            guard let self = self, self.starts == n, !self.ready else { return }
            if UIApplication.shared.applicationState != .active { return self.watch(n) }
            if self.files.pack.fail() { self.begin() }
        }
    }
    @objc private func rerouted(_ n: Notification) {
        guard let v = n.userInfo?[AVAudioSessionRouteChangeReasonKey] as? UInt, v == AVAudioSession.RouteChangeReason.oldDeviceUnavailable.rawValue else { return }
        DispatchQueue.main.async { if self.speaking != 0 { self.js("window.reader&&reader.quiet()") } }
    }
    private func js(_ s: String) { web.evaluateJavaScript(s, completionHandler: nil) }
    private func quote(_ s: String) -> String { let d = (try? JSONSerialization.data(withJSONObject: [s])) ?? Data("[\"\"]".utf8); return String(String(decoding: d, as: UTF8.self).dropFirst().dropLast()) }

    // MARK: books from other apps

    func receive(_ urls: [URL]) {
        for u in urls where u.isFileURL {
            let open = u.startAccessingSecurityScopedResource()
            defer { if open { u.stopAccessingSecurityScopedResource() } }
            // copied at once, because permission to read the original can end
            let to = FileManager.default.temporaryDirectory.appendingPathComponent(UUID().uuidString)
            do {
                try FileManager.default.copyItem(at: u, to: to)
                if u.path.contains("/Documents/Inbox/") { try? FileManager.default.removeItem(at: u) }
                waiting.append((to, u.lastPathComponent, UTType(filenameExtension: u.pathExtension)?.preferredMIMEType ?? ""))
            } catch { continue }
        }
        deliver()
    }

    private func deliver() {
        guard ready, !waiting.isEmpty else { return }
        var l: [[String: String]] = []
        for w in waiting { let id = UUID().uuidString; files.inbox[id] = w.url; l.append(["url": "/_in/" + id, "name": w.name, "type": w.type]) }
        waiting = []
        if let d = try? JSONSerialization.data(withJSONObject: l) { js("LR.incoming(\(String(decoding: d, as: UTF8.self)))") }
    }

    // MARK: what the page may ask for

    func phone(_ name: String, _ a: [Any], _ reply: @escaping (Any?, String?) -> Void) {
        switch name {
        case "ready": ready = true; files.pack.good(); deliver(); look(); reply(true, nil)
        case "awake": UIApplication.shared.isIdleTimerDisabled = a.first as? Bool ?? false; reply(true, nil)
        case "bars": light = a.count > 2 && a[2] as? Bool ?? false; setNeedsStatusBarAppearanceUpdate(); reply(true, nil)
        case "speak":
            guard a.count > 1, let id = (a[0] as? NSNumber)?.intValue, let s = a[1] as? String, let l = (try? JSONSerialization.jsonObject(with: Data(s.utf8))) as? [String] else { return reply(false, nil) }
            speak(id, l); reply(true, nil)
        case "restart": hush(); files.pack = Pack(); begin(); reply(true, nil)
        case "hush": hush(); reply(true, nil)
        // an audiobook goes on with the screen off, and through the silent switch
        case "media":
            let on = (a.first as? String ?? "").contains("\"on\":true")
            if on != playing { playing = on; if on { try? AVAudioSession.sharedInstance().setCategory(.playback, mode: .spokenAudio); try? AVAudioSession.sharedInstance().setActive(true) } }
            holdOn(on)
            reply(true, nil)
        case "fileStart":
            let n = String((a.first as? String ?? "Shelf.zip").filter { $0.isLetter || $0.isNumber || " ._-".contains($0) })
            try? out?.handle.close()
            let dir = FileManager.default.temporaryDirectory.appendingPathComponent("out", isDirectory: true)
            try? FileManager.default.removeItem(at: dir)
            try? FileManager.default.createDirectory(at: dir, withIntermediateDirectories: true)
            let u = dir.appendingPathComponent(n)
            guard FileManager.default.createFile(atPath: u.path, contents: nil), let h = try? FileHandle(forWritingTo: u) else { out = nil; return reply(false, nil) }
            out = (u, h); reply(true, nil)
        case "filePart":
            guard let o = out, let s = a.first as? String, let d = Data(base64Encoded: s) else { return reply(false, nil) }
            do { try o.handle.write(contentsOf: d); reply(true, nil) } catch { try? o.handle.close(); out = nil; reply(false, nil) }
        case "fileEnd":
            guard let o = out else { return reply(false, nil) }
            try? o.handle.close(); out = nil; reply(true, nil)
            hand(o.url, send: a.first as? Bool ?? false)
        case "scan": scan(reply)
        default: reply(nil, "unknown")
        }
    }

    // between two chapters nothing sounds for a moment, so the app asks not to be put to sleep just then
    private var held = UIBackgroundTaskIdentifier.invalid
    private func holdOn(_ on: Bool) {
        let old = held
        held = .invalid
        if on { held = UIApplication.shared.beginBackgroundTask { [weak self] in self?.holdOn(false) } }
        if old != .invalid { UIApplication.shared.endBackgroundTask(old) }
    }

    private func hand(_ u: URL, send: Bool) {
        if send {
            let s = UIActivityViewController(activityItems: [u], applicationActivities: nil)
            s.popoverPresentationController?.sourceView = view
            s.popoverPresentationController?.sourceRect = CGRect(x: view.bounds.midX, y: view.bounds.midY, width: 1, height: 1)
            s.popoverPresentationController?.permittedArrowDirections = []
            present(s, animated: true)
        } else { present(UIDocumentPickerViewController(forExporting: [u], asCopy: true), animated: true) }
    }

    // MARK: reading aloud

    private func speak(_ id: Int, _ l: [String]) {
        speaking = 0; lines = [:]
        voice.stopSpeaking(at: .immediate)
        try? AVAudioSession.sharedInstance().setCategory(.playback, mode: .spokenAudio)
        try? AVAudioSession.sharedInstance().setActive(true)
        speaking = id
        for t in l { let u = AVSpeechUtterance(string: t); lines[ObjectIdentifier(u)] = id; voice.speak(u) }
    }
    private func hush() {
        let was = speaking != 0
        speaking = 0; lines = [:]
        voice.stopSpeaking(at: .immediate)
        guard was, !playing else { return }
        try? AVAudioSession.sharedInstance().setActive(false, options: .notifyOthersOnDeactivation)
    }
    func speechSynthesizer(_ s: AVSpeechSynthesizer, didFinish u: AVSpeechUtterance) {
        let k = ObjectIdentifier(u)
        DispatchQueue.main.async { if let id = self.lines.removeValue(forKey: k), id == self.speaking { self.js("LR.spoke(\(id),true)") } }
    }
    @objc private func interrupted(_ n: Notification) {
        guard let v = n.userInfo?[AVAudioSessionInterruptionTypeKey] as? UInt, v == AVAudioSession.InterruptionType.began.rawValue else { return }
        DispatchQueue.main.async { if self.speaking != 0 { self.js("window.reader&&reader.quiet()") } }
    }

    // MARK: scanning a square

    private func scan(_ reply: @escaping (Any?, String?) -> Void) {
        AVCaptureDevice.requestAccess(for: .video) { ok in
            DispatchQueue.main.async {
                guard ok else { return reply("denied", nil) }
                let s = Scanner { reply($0 ?? "", nil) }
                s.modalPresentationStyle = .fullScreen
                self.present(s, animated: true)
            }
        }
    }

    // MARK: page

    func webView(_ v: WKWebView, decidePolicyFor n: WKNavigationAction, decisionHandler d: @escaping (WKNavigationActionPolicy) -> Void) {
        guard let u = n.request.url else { return d(.cancel) }
        if u.scheme == Files.scheme { return d(u.path == "/index.html" ? .allow : .cancel) }
        if u.scheme == "about" || u.scheme == "blob" { return d(n.targetFrame?.isMainFrame == true ? .cancel : .allow) }
        if ["https", "http", "mailto"].contains(u.scheme ?? "") { UIApplication.shared.open(u) }
        d(.cancel)
    }
    func webView(_ v: WKWebView, createWebViewWith c: WKWebViewConfiguration, for n: WKNavigationAction, windowFeatures w: WKWindowFeatures) -> WKWebView? {
        if let u = n.request.url, ["https", "http", "mailto"].contains(u.scheme ?? "") { UIApplication.shared.open(u) }
        return nil
    }
    // if the page runs out of memory it starts again; every place is already saved
    func webViewWebContentProcessDidTerminate(_ v: WKWebView) { hush(); files.pack = Pack(); begin() }
}

/// The camera, looking only for squares made by Liquid Reader.
final class Scanner: UIViewController, AVCaptureMetadataOutputObjectsDelegate {
    private let camera = AVCaptureSession(), line = DispatchQueue(label: "camera")
    private var picture: AVCaptureVideoPreviewLayer?
    private var done: ((String?) -> Void)?
    private let words = UILabel()
    init(_ d: @escaping (String?) -> Void) { done = d; super.init(nibName: nil, bundle: nil) }
    required init?(coder: NSCoder) { nil }
    override var preferredStatusBarStyle: UIStatusBarStyle { .lightContent }

    override func viewDidLoad() {
        super.viewDidLoad()
        view.backgroundColor = teal
        let p = AVCaptureVideoPreviewLayer(session: camera)
        p.videoGravity = .resizeAspectFill
        view.layer.addSublayer(p); picture = p
        words.text = "Hold the square inside the picture"
        words.font = .preferredFont(forTextStyle: .headline); words.textColor = .white; words.textAlignment = .center; words.numberOfLines = 0
        var c = UIButton.Configuration.filled()
        c.title = "Cancel"; c.cornerStyle = .capsule; c.baseBackgroundColor = UIColor(red: 1, green: 111 / 255, blue: 97 / 255, alpha: 1); c.baseForegroundColor = UIColor(red: 43 / 255, green: 7 / 255, blue: 3 / 255, alpha: 1)
        c.contentInsets = NSDirectionalEdgeInsets(top: 14, leading: 32, bottom: 14, trailing: 32)
        let b = UIButton(configuration: c, primaryAction: UIAction { [weak self] _ in self?.end(nil) })
        for v in [words, b] as [UIView] { v.translatesAutoresizingMaskIntoConstraints = false; view.addSubview(v) }
        let g = view.safeAreaLayoutGuide
        NSLayoutConstraint.activate([words.topAnchor.constraint(equalTo: g.topAnchor, constant: 24), words.leadingAnchor.constraint(equalTo: g.leadingAnchor, constant: 24), words.trailingAnchor.constraint(equalTo: g.trailingAnchor, constant: -24), b.bottomAnchor.constraint(equalTo: g.bottomAnchor, constant: -24), b.centerXAnchor.constraint(equalTo: g.centerXAnchor)])
        guard let d = AVCaptureDevice.default(for: .video), let i = try? AVCaptureDeviceInput(device: d), camera.canAddInput(i) else { words.text = "The camera couldn’t start on this device."; return }
        camera.addInput(i)
        let o = AVCaptureMetadataOutput()
        guard camera.canAddOutput(o) else { return }
        camera.addOutput(o)
        o.setMetadataObjectsDelegate(self, queue: .main)
        if o.availableMetadataObjectTypes.contains(.qr) { o.metadataObjectTypes = [.qr] }
        if #available(iOS 16.0, *), camera.isMultitaskingCameraAccessSupported { camera.isMultitaskingCameraAccessEnabled = true }
        let s = camera
        line.async { s.startRunning() }
    }
    override func viewDidLayoutSubviews() {
        super.viewDidLayoutSubviews()
        picture?.frame = view.bounds
        guard let c = picture?.connection, c.isVideoOrientationSupported, let o = view.window?.windowScene?.interfaceOrientation else { return }
        switch o { case .landscapeLeft: c.videoOrientation = .landscapeLeft; case .landscapeRight: c.videoOrientation = .landscapeRight; case .portraitUpsideDown: c.videoOrientation = .portraitUpsideDown; default: c.videoOrientation = .portrait }
    }
    func metadataOutput(_ o: AVCaptureMetadataOutput, didOutput m: [AVMetadataObject], from c: AVCaptureConnection) {
        guard let s = (m.first as? AVMetadataMachineReadableCodeObject)?.stringValue else { return }
        if s.contains("#at=") { end(s) } else { words.text = "That isn’t a Liquid Reader square" }
    }
    private func end(_ s: String?) {
        guard let d = done else { return }
        done = nil
        let c = camera
        line.async { c.stopRunning() }
        dismiss(animated: true) { d(s) }
    }
}
