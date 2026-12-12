"""Measure real Nova3 search coverage with openly licensed Blender films.
No actual media is downloaded; the report contains counts, not download links.
"""
import concurrent.futures, json, re, sys, time
import nova_runner
from urllib.parse import urlsplit, parse_qs
TITLES=("Sintel","Big Buck Bunny","Tears of Steel","Elephants Dream","Cosmos Laundromat")
PLUGINS=("torrentscsv","solidtorrents")
def key(row):
    try:
        u=urlsplit(row.get("link",""))
        for xt in parse_qs(u.query).get("xt",[]):
            if u.scheme=="magnet" and re.fullmatch(r"urn:btih:(?:[0-9a-f]{40}|[a-z2-7]{32})",xt,re.I):
                return xt.lower()
    except ValueError:
        pass
    return None
def words(s):
    return set(re.findall(r"[a-z0-9]+",s.casefold()))
def check(plugin,title):
    start=time.monotonic()
    record={"provider":plugin,"query":title,"status":"ok","raw":0,"valid":0,"relevant":0,"seeded":0,"keys":[]}
    try:
        rows=json.loads(nova_runner.run(plugin,title,"all"))
        record["raw"]=len(rows)
        unique={}
        for r in rows:
            k=key(r)
            if k:
                unique[k]=r
        record["valid"]=len(unique)
        matching={k:r for k,r in unique.items() if words(title)<=words(r.get("name",""))}
        record["keys"]=sorted(matching)
        record["relevant"]=len(matching)
        for r in matching.values():
            try:
                record["seeded"]+=int(r.get("seeds",-1))>0
            except (ValueError,TypeError):
                pass
    except Exception as e:
        record["status"]="unavailable"
        record["error"]=type(e).__name__
    record["seconds"]=round(time.monotonic()-start,2)
    return record
with concurrent.futures.ThreadPoolExecutor(max_workers=4) as pool:
    rows=list(pool.map(lambda args:check(*args),[(p,t) for t in TITLES for p in PLUGINS]))
summary=[]
for title in TITLES:
    subset=[r for r in rows if r["query"]==title]
    keys=set(k for r in subset for k in r["keys"])
    summary.append({"title":title,"unique_relevant":len(keys),"responding_providers":sum(r["status"]=="ok" for r in subset)})
for r in rows:
    r.pop("keys")
    print(json.dumps(r),flush=True)
covered=sum(r["unique_relevant"]>0 for r in summary)
total=sum(r["unique_relevant"] for r in summary)
provider_coverage={p:sum(r["status"]=="ok" for r in rows if r["provider"]==p) for p in PLUGINS}
# Provisional engineering acceptance criteria, not a guarantee about every title:
# at least four of five representative queries with results, ten unique results
# in aggregate, and each of the two providers must respond at least four times.
passed=covered>=4 and total>=10 and all(n>=4 for n in provider_coverage.values())
report={"queries":summary,"providers":rows,"coverage":covered,"total_unique_relevant":total,"provider_coverage":provider_coverage,"passed":passed,"criteria":{"queries_with_results":4,"total_unique_relevant":10,"responses_per_provider":4}}
print("SEARCH_QUALITY "+json.dumps({k:v for k,v in report.items() if k!="providers"}),flush=True)
with open("search-quality.json","w",encoding="utf-8") as f:
    json.dump(report,f,indent=2)
sys.exit(not passed)
