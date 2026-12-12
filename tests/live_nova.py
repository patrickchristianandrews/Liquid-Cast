"""Live diagnostics of actual qBittorrent plugins using openly licensed search terms."""
import json,sys,re
import nova_runner
errors=[]
for plugin in ("torrentscsv","solidtorrents"):
    try:
        rows=json.loads(nova_runner.run(plugin,"Sintel","all"))
        matches=[r for r in rows if re.match(r"magnet:\?xt=urn:btih:",r.get("link",""),re.I)]
        print(plugin,"returned",len(rows),"results,",len(matches),"magnet results",flush=True)
        if not matches:
            raise ValueError("No usable magnet results returned")
    except Exception as exc:
        errors.append(plugin)
        print(plugin,"LIVE CHECK FAILED:",type(exc).__name__,str(exc),flush=True)
sys.exit(bool(errors))
