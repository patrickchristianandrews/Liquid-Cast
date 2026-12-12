"""Bounded HTTPS helper for Nova3 plugins. This is not a Python sandbox."""
import urllib.request, urllib.parse, threading, html, tempfile, os
_tls=threading.local()
def set_host(host):
    _tls.host=host
def _allowed(url):
    u=urllib.parse.urlsplit(url)
    h=getattr(_tls,"host",None)
    if not h:
        return False
    base=h[4:] if h.startswith("www.") else h
    return u.scheme=="https" and u.hostname in (base,"www."+base) and not u.username and not u.password and u.port in (None,443)
class _NoRedirect(urllib.request.HTTPRedirectHandler):
    def redirect_request(self,req,fp,code,msg,headers,newurl):
        if not _allowed(newurl):
            raise ValueError("Unexpected redirect")
        return super().redirect_request(req,fp,code,msg,headers,newurl)
def retrieve_url(url,custom_headers=None,request_data=None,ssl_context=None,unescape_html_entities=True):
    if not _allowed(url):
        raise ValueError("Unapproved source")
    headers={"User-Agent":"LiquidCast/4.6 (Nova3 search)"}
    headers.update(custom_headers or {})
    opener=urllib.request.build_opener(_NoRedirect())
    with opener.open(urllib.request.Request(url,data=request_data,headers=headers),timeout=15) as response:
        charset=response.headers.get_content_charset() or "utf-8"
        body=response.read(3000001)
    if len(body)>3000000:
        raise ValueError("Response too large")
    text=body.decode(charset,errors="replace")
    return html.unescape(text) if unescape_html_entities else text
htmlentitydecode=html.unescape
def download_file(url,referer=None,ssl_context=None):
    if not _allowed(url):
        raise ValueError("Unapproved source")
    headers={"User-Agent":"LiquidCast/4.6"}
    if referer:
        headers["Referer"]=referer
    with urllib.request.build_opener(_NoRedirect()).open(urllib.request.Request(url,headers=headers),timeout=15) as response:
        data=response.read(5000001)
    if len(data)>5000000 or not data.startswith(b"d") or not data.endswith(b"e"):
        raise ValueError("Invalid torrent metadata")
    fd,path=tempfile.mkstemp(suffix=".torrent")
    with os.fdopen(fd,"wb") as f:
        f.write(data)
    return path+" "+url
def enable_socks_proxy(enable):
    return None
