"""Bounded HTTPS retrieval for the bundled catalog plugin."""
import urllib.request, urllib.parse
def _allowed(url):
    u = urllib.parse.urlsplit(url)
    return u.scheme == "https" and u.hostname in ("archive.org", "publicdomaintorrents.info", "www.publicdomaintorrents.info", "publicdomaintorrents.com", "www.publicdomaintorrents.com") and not u.username and not u.password and u.port in (None, 443)
class _NoRedirect(urllib.request.HTTPRedirectHandler):
    def redirect_request(self, req, fp, code, msg, headers, newurl):
        if not _allowed(newurl):
            raise ValueError("Unexpected redirect")
        return super().redirect_request(req, fp, code, msg, headers, newurl)
def retrieve_url(url):
    if not _allowed(url):
        raise ValueError("Unapproved source")
    opener = urllib.request.build_opener(_NoRedirect())
    with opener.open(urllib.request.Request(url, headers={"User-Agent": "LiquidCast/4.1 (open media search)"}), timeout=15) as response:
        charset = response.headers.get_content_charset() or "utf-8"
        body = response.read(3000001)
    if len(body) > 3000000:
        raise ValueError("Response too large")
    return body.decode(charset, errors="replace")

# Nova3 calls this at import. Android networking uses the bounded HTTPS helper;
# a desktop SOCKS environment is not supported and must never alter sockets here.
def enable_socks_proxy(enable):
    return None
