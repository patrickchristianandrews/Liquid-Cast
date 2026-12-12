"""Live-provider diagnostics, independent of APK compilation."""
import json, sys, urllib.request
import nova_runner
from urllib.parse import urlsplit
errors = []
for plugin, query in (("archive_media", "Sintel"), ("publicdomain", "Black Americana")):
    try:
        rows = json.loads(nova_runner.run(plugin, query, "movies"))
        if not rows:
            raise ValueError("No matching search results")
        print(plugin, "returned", len(rows), "matches", flush=True)
        if plugin == "publicdomain":
            url = nova_runner.resolve(plugin, rows[0]["link"])
            from helpers import _allowed, _NoRedirect
            if not _allowed(url):
                raise ValueError("Unexpected torrent host")
            with urllib.request.build_opener(_NoRedirect()).open(urllib.request.Request(url,headers={"User-Agent":"LiquidCast/4.2"}),timeout=20) as response:
                data = response.read(5000001)
            if len(data) > 5000000 or not data.startswith(b"d") or not data.endswith(b"e"):
                raise ValueError("Not torrent metadata")
            print(plugin,"torrent metadata retrieved",len(data),"bytes",flush=True)
        else:
            ident = rows[0]["archive_id"]
            from helpers import retrieve_url
            meta=json.loads(retrieve_url("https://archive.org/metadata/"+ident))
            if not any(f.get("name","").endswith(".torrent") for f in meta.get("files", [])):
                raise ValueError("Catalog match has no published torrent")
            print(plugin,"torrent metadata listing found",flush=True)
    except Exception as exc:
        errors.append(plugin)
        print(plugin, "LIVE CHECK FAILED:", type(exc).__name__,str(exc),flush=True)
sys.exit(bool(errors))
