"""App-private, atomic plugin records and non-executing metadata inspection."""
import ast, hashlib, json, pathlib, re, threading, types, sys
from urllib.parse import urlsplit
import nova2
import engines
_lock=threading.RLock()
_root=None
_defaults={}
CATEGORIES=set(nova2.Category.__members__)
MAX_BYTES=200000
def inspect(source):
    if not isinstance(source,str) or len(source.encode("utf-8"))>MAX_BYTES:
        raise ValueError("Plugin exceeds source size limit")
    tree=ast.parse(source)
    found=[]
    for node in tree.body:
        if not isinstance(node,ast.ClassDef) or not re.fullmatch(r"[a-zA-Z][a-zA-Z0-9_]{0,63}",node.name):
            continue
        if not any(isinstance(n,(ast.FunctionDef,ast.AsyncFunctionDef)) and n.name=="search" for n in node.body):
            continue
        fields={}
        for item in node.body:
            if isinstance(item,ast.Assign):
                for target in item.targets:
                    if isinstance(target,ast.Name) and target.id in ("name","url","supported_categories"):
                        fields[target.id]=ast.literal_eval(item.value)
            elif isinstance(item,ast.AnnAssign) and isinstance(item.target,ast.Name) and item.target.id in ("name","url","supported_categories"):
                fields[item.target.id]=ast.literal_eval(item.value)
        name=fields.get("name")
        url=fields.get("url")
        cats=fields.get("supported_categories",{"all":""})
        if not isinstance(name,str) or not name.strip() or not isinstance(url,str) or not isinstance(cats,dict):
            continue
        u=urlsplit(url)
        if u.scheme!="https" or not u.hostname or u.username or u.password or u.port not in (None,443):
            continue
        version=re.search(r"(?mi)^#\s*VERSION\s*:\s*([^\r\n]+)",source)
        found.append({"id":node.name,"name":name[:120],"url":url,"categories":sorted(set(cats)&CATEGORIES),"version":version.group(1).strip()[:60] if version else "unknown","sha256":hashlib.sha256(source.encode("utf-8")).hexdigest()})
    if len(found)!=1:
        raise ValueError("Expected one Nova3 plugin class with literal name, HTTPS URL and categories")
    return found[0]
def _write(record):
    path=_root/(record["id"]+".json")
    tmp=path.with_suffix(".tmp")
    tmp.write_text(json.dumps(record,ensure_ascii=False),encoding="utf-8")
    tmp.replace(path)
def configure(root,bundles):
    global _root,_defaults
    with _lock:
        if _root is not None:
            return
        _root=pathlib.Path(root)
        _root.mkdir(parents=True,exist_ok=True)
        _defaults={}
        for item in json.loads(bundles):
            meta=inspect(item["source"])
            meta.update(source=item["source"],origin=item["origin"],reviewed=True)
            _defaults[meta["id"]]=meta
        marker=_root/".initialized"
        if not marker.exists():
            for item in _defaults.values():
                _write(item)
            marker.touch()
def _record(plugin):
    if not re.fullmatch(r"[a-zA-Z][a-zA-Z0-9_]{0,63}",plugin):
        raise ValueError("Invalid plugin id")
    if _root is None:
        raise RuntimeError("Store not configured")
    path=_root/(plugin+".json")
    if not path.is_file():
        raise ValueError("Plugin is not installed")
    rec=json.loads(path.read_text(encoding="utf-8"))
    meta=inspect(rec["source"])
    if meta["id"]!=plugin or meta["sha256"]!=rec["sha256"]:
        raise ValueError("Plugin integrity check failed")
    return rec
def catalog():
    with _lock:
        rows={}
        for path in sorted(_root.glob("*.json")):
            try:
                rec=_record(path.stem)
                rows[rec["id"]]={k:v for k,v in rec.items() if k!="source"}
                rows[rec["id"]]["installed"]=True
            except Exception:
                continue
        for k,rec in _defaults.items():
            if k not in rows:
                rows[k]={k:v for k,v in rec.items() if k!="source"}
                rows[k]["installed"]=False
        return json.dumps(list(rows.values()),ensure_ascii=False)
def install(source,origin,expected_hash):
    with _lock:
        meta=inspect(source)
        if meta["sha256"]!=expected_hash:
            raise ValueError("Source changed after review")
        if not (_root/(meta["id"]+".json")).exists() and len(list(_root.glob("*.json")))>=24:
            raise ValueError("Maximum 24 installed plugins")
        reviewed=meta["id"] in _defaults and _defaults[meta["id"]]["sha256"]==meta["sha256"]
        meta.update(source=source,origin=origin,reviewed=reviewed)
        _write(meta)
        return meta["id"]
def restore(plugin):
    with _lock:
        _write(_defaults[plugin])
def remove(plugin):
    with _lock:
        _record(plugin)
        (_root/(plugin+".json")).unlink()
        nova2.engine_dict.pop(plugin,None)
        sys.modules.pop("engines."+plugin,None)
        if hasattr(engines,plugin):
            delattr(engines,plugin)
def source(plugin):
    with _lock:
        return _record(plugin)["source"]
def engine(plugin):
    with _lock:
        rec=_record(plugin)
        fullname="engines."+plugin
        module=sys.modules.get(fullname)
        if getattr(module,"__liquid_sha__",None)!=rec["sha256"]:
            nova2.engine_dict.pop(plugin,None)
            module=types.ModuleType(fullname)
            module.__package__="engines"
            module.__file__=str(_root/(plugin+".json"))
            module.__liquid_sha__=rec["sha256"]
            sys.modules[fullname]=module
            try:
                exec(compile(rec["source"],module.__file__,"exec"),module.__dict__)
            except BaseException:
                sys.modules.pop(fullname,None)
                raise
            setattr(engines,plugin,module)
        cls=nova2.import_engine(plugin)
        if cls is None:
            raise RuntimeError("Nova3 could not import plugin")
        return cls,rec
def configured():
    return _root is not None
