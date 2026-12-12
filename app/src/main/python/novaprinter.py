"""Collect qBittorrent-style prettyPrinter dictionaries without parsing stdout."""
import threading, re
_state = threading.local()
def begin():
    _state.rows = []
def results():
    return list(getattr(_state, "rows", []))
def anySizeToBytes(value):
    if isinstance(value, (int, float)):
        return round(value)
    match = re.fullmatch(r"\s*(\d+(?:\.\d+)?)\s*([KMGTPE]?i?B)?\s*", str(value), re.I)
    if not match:
        return -1
    unit = (match.group(2) or "B").upper()
    return round(float(match.group(1)) * 1024 ** ("BKMGTPE".index(unit[0])))
def prettyPrinter(item):
    rows = getattr(_state, "rows", None)
    if rows is None or not isinstance(item, dict) or len(rows) >= 100:
        return
    if not item.get("name") or not item.get("link"):
        return
    keys = ("name", "link", "size", "seeds", "leech", "engine_url", "desc_link",
            "archive_id", "license", "mediatype", "resolver")
    row = {k: str(item.get(k, ""))[:16000] for k in keys}
    row["size"] = str(anySizeToBytes(item.get("size", -1)))
    rows.append(row)
