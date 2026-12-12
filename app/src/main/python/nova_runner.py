"""Independent implementation of the documented qBittorrent Python plugin contract.
Only reviewed, bundled modules may run; no downloading or executing arbitrary scripts.
"""
import importlib, json, threading
from urllib.parse import quote_plus
import novaprinter
_lock = threading.Lock()
_PLUGINS = {"archive_media": "Internet Archive — open-license media", "publicdomain": "Public Domain Torrents"}
def plugins():
    return json.dumps(_PLUGINS)
def run(plugin, query, category):
    if plugin not in _PLUGINS:
        raise ValueError("Unapproved plugin")
    if not isinstance(query, str) or not 1 <= len(query.strip()) <= 150:
        raise ValueError("Invalid query")
    with _lock:
        module = importlib.import_module("engines." + plugin)
        engine = getattr(module, plugin)()
        if category not in engine.supported_categories:
            return "[]"
        novaprinter.begin()
        try:
            engine.search(quote_plus(query.strip()), category)
            return json.dumps(novaprinter.results(), ensure_ascii=False)
        finally:
            novaprinter.begin()

def resolve(plugin, link):
    if plugin != "publicdomain":
        raise ValueError("Unknown resolver")
    from engines.publicdomain import resolve_torrent
    return resolve_torrent(link)
