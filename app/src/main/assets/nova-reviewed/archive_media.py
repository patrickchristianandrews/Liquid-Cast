"""qBittorrent-format search plugin for Archive's open-license media metadata."""
import json, re
from urllib.parse import unquote_plus, urlencode, urlsplit
from helpers import retrieve_url
from novaprinter import prettyPrinter
def license_value(doc):
    values = doc.get("licenseurl", [])
    if isinstance(values, str):
        values = [values]
    for v in values:
        if not isinstance(v, str):
            continue
        p = urlsplit(v)
        if p.scheme in ("http", "https") and p.hostname == "creativecommons.org" and p.path.startswith(("/licenses/", "/publicdomain/")):
            return v
    if str(doc.get("rights", "")).strip().lower() == "public domain":
        return "Public domain (uploader metadata)"
    return ""
class archive_media:
    name = "Internet Archive — openly licensed media"
    version = "1.1"
    url = "https://archive.org"
    supported_categories = {"all": "(mediatype:movies OR mediatype:audio)", "movies": "mediatype:movies", "music": "mediatype:audio"}
    def search(self, what, cat="all"):
        q = unquote_plus(what).replace("\\", " ").replace('"', " ")
        term = self.supported_categories[cat] + ' AND (licenseurl:*creativecommons.org* OR rights:"public domain") AND (title:"'+q+'" OR subject:"'+q+'")'
        fields = [("q", term)] + [("fl[]", k) for k in ("identifier","title","mediatype","licenseurl","rights")] + [("rows", 50), ("output", "json")]
        data = json.loads(retrieve_url(self.url + "/advancedsearch.php?" + urlencode(fields)))
        for item in data["response"]["docs"]:
            ident = item.get("identifier","")
            lic = license_value(item)
            if not isinstance(ident,str) or not re.fullmatch(r"[A-Za-z0-9_.-]{1,180}",ident) or not lic:
                continue
            # This is a catalog link; Java validates license and finds the actual .torrent before download.
            page = self.url + "/details/" + ident
            prettyPrinter({"name": item.get("title",ident),"link":page,"size":-1,"seeds":-1,"leech":-1,"engine_url":self.url,"desc_link":page,"archive_id":ident,"license":lic,"mediatype":item.get("mediatype","")})
