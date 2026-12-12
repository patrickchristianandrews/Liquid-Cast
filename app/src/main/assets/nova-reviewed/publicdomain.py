"""Independent qBittorrent-format plugin for the Public Domain Torrents catalog."""
from html.parser import HTMLParser
from urllib.parse import urljoin, urlsplit, urlunsplit, parse_qs, unquote_plus
import re, unicodedata
from helpers import retrieve_url
from novaprinter import prettyPrinter
BASE = "https://publicdomaintorrents.info"
HOSTS = {"publicdomaintorrents.info", "www.publicdomaintorrents.info", "publicdomaintorrents.com", "www.publicdomaintorrents.com"}
def safe_link(base, raw):
    url = urljoin(base, raw)
    p = urlsplit(url)
    if p.scheme == "http" and p.hostname in HOSTS and p.port in (None,80) and not p.username and not p.password:
        url = urlunsplit(("https", p.hostname, p.path, p.query, ""))
        p = urlsplit(url)
    if p.scheme != "https" or p.hostname not in HOSTS or p.username or p.password or p.port not in (None,443) or p.fragment:
        return ""
    return url
class Links(HTMLParser):
    def __init__(self):
        super().__init__(convert_charrefs=True)
        self.rows = []
        self.current = None
    def handle_starttag(self, tag, attrs):
        if tag == "a":
            self.current = [dict(attrs).get("href",""), []]
    def handle_data(self, data):
        if self.current:
            self.current[1].append(data)
    def handle_endtag(self, tag):
        if tag == "a" and self.current:
            self.rows.append((self.current[0], " ".join("".join(self.current[1]).split())))
            self.current = None
def parse_links(html):
    p = Links()
    p.feed(html)
    return p.rows
def is_movie(url):
    p = urlsplit(url)
    return p.path == "/nshowmovie.html" and len(parse_qs(p.query).get("movieid",[])) == 1 and parse_qs(p.query)["movieid"][0].isdigit()
def normalize(value):
    return " ".join(re.findall(r"\w+", unicodedata.normalize("NFKC",value).casefold()))
class publicdomain:
    name = "Public Domain Torrents"
    version = "1.1"
    url = BASE
    supported_categories = {"all":"ALL", "movies":"ALL"}
    def search(self, what, cat="all"):
        terms = normalize(unquote_plus(what)).split()
        if not terms:
            return
        seen = set()
        for raw, title in parse_links(retrieve_url(BASE + "/nshowcat.html?category=ALL")):
            link = safe_link(BASE, raw)
            if not link or not is_movie(link) or not title or link in seen:
                continue
            if not all(word in normalize(title) for word in terms):
                continue
            seen.add(link)
            prettyPrinter({"name":title,"link":link,"size":-1,"seeds":-1,"leech":-1,"engine_url":BASE,"desc_link":link,"license":"Catalog claims public domain; verify local rights","mediatype":"movies","resolver":"publicdomain"})
            if len(seen) >= 50:
                break
def resolve_torrent(page):
    page = safe_link(BASE,page)
    if not page or not is_movie(page):
        raise ValueError("Invalid catalog item")
    choices = []
    for raw, label in parse_links(retrieve_url(page)):
        link = safe_link(page,raw)
        if not link:
            continue
        p = urlsplit(link)
        q = parse_qs(p.query)
        file = q.get("file",[""])[0]
        if p.path == "/bt/btdownload.php" and q.get("type") == ["torrent"] and file.lower().endswith(".torrent") and "/" not in file and "\\" not in file:
            choices.append((0 if "mp4" in label.lower() or ".mp4." in file.lower() else 1,link))
        elif p.path.lower().endswith(".torrent") and not p.query:
            choices.append((1,link))
    if not choices:
        raise ValueError("No published HTTPS torrent link")
    return sorted(choices)[0][1]
