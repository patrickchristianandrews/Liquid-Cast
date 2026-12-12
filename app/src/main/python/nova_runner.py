"""Android bridge to actual qBittorrent Nova3 dispatcher (nova2.py).
The upstream engine import, category and run_search functions execute bundled reviewed plugins.
Android manages parallel jobs, and novaprinter collects structured JSON per thread.
"""
import json
from urllib.parse import quote
import novaprinter
import nova2
_PLUGINS = {"archive_media": "Internet Archive — open-license media", "publicdomain": "Public Domain Torrents"}
def plugins():
    return json.dumps(_PLUGINS)
def capabilities():
    return nova2.get_capabilities(_PLUGINS)
def run(plugin, query, category):
    if plugin not in _PLUGINS:
        raise ValueError("Unapproved plugin")
    if not isinstance(query, str) or not 1 <= len(query.strip()) <= 150:
        raise ValueError("Invalid query")
    engine = nova2.import_engine(plugin)
    if engine is None:
        raise RuntimeError("Nova3 could not import plugin")
    cat = nova2.Category[category]
    novaprinter.begin()
    try:
        if not nova2.run_search((engine, quote(query.strip()), cat)):
            raise RuntimeError("Nova3 plugin search failed")
        return json.dumps(novaprinter.results(), ensure_ascii=False)
    finally:
        novaprinter.begin()
def resolve(plugin, link):
    if plugin != "publicdomain":
        raise ValueError("Unknown resolver")
    from engines.publicdomain import resolve_torrent
    return resolve_torrent(link)
