"""Collect qBittorrent-style prettyPrinter dictionaries without parsing stdout."""
_rows = []
def begin():
    _rows.clear()
def results():
    return list(_rows)
def prettyPrinter(item):
    if not isinstance(item, dict) or len(_rows) >= 50:
        return
    if not item.get("name") or not item.get("link"):
        return
    keys = ("name", "link", "size", "seeds", "leech", "engine_url", "desc_link",
            "archive_id", "license", "mediatype", "resolver")
    _rows.append({k: str(item.get(k, ""))[:16000] for k in keys})
