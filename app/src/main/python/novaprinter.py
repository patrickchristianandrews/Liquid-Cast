"""Collect qBittorrent-style prettyPrinter dictionaries without parsing stdout."""
import threading
_state = threading.local()
def begin():
    _state.rows = []
def results():
    return list(getattr(_state, "rows", []))
def prettyPrinter(item):
    rows = getattr(_state, "rows", None)
    if rows is None or not isinstance(item, dict) or len(rows) >= 50:
        return
    if not item.get("name") or not item.get("link"):
        return
    keys = ("name", "link", "size", "seeds", "leech", "engine_url", "desc_link",
            "archive_id", "license", "mediatype", "resolver")
    rows.append({k: str(item.get(k, ""))[:16000] for k in keys})
