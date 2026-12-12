"""Actual upstream Nova3 dispatcher plus Android execution adapter."""
import json
from urllib.parse import quote, urlsplit
import nova2, novaprinter, helpers, plugin_store
# Desktop CI uses the packaged reviewed fixtures. Android uses the private installed store.
_BUNDLED=("torrentscsv","solidtorrents")
def configure(root,bundles):
    plugin_store.configure(root,bundles)
def catalog():
    return plugin_store.catalog()
def inspect(source):
    return json.dumps(plugin_store.inspect(source),ensure_ascii=False)
def install(source,origin,sha):
    return plugin_store.install(source,origin,sha)
def restore(plugin):
    plugin_store.restore(plugin)
def remove(plugin):
    plugin_store.remove(plugin)
def source(plugin):
    return plugin_store.source(plugin)
def capabilities():
    if plugin_store.configured():
        # Metadata is obtained without executing any user-installed code.
        return catalog()
    return nova2.get_capabilities(_BUNDLED)
def run(plugin, query, category):
    if not isinstance(query,str) or not 1<=len(query.strip())<=150:
        raise ValueError("Invalid query")
    cat=nova2.Category[category]
    novaprinter.begin()
    try:
        if plugin_store.configured():
            # The helper allowlist is a compatibility boundary, NOT a Python sandbox.
            # Explicitly trusted plugin code may use other Python APIs.
            import pathlib
            rec=plugin_store._record(plugin)
            helpers.set_host(urlsplit(rec["url"]).hostname)
            engine,rec=plugin_store.engine(plugin)
        else:
            if plugin not in _BUNDLED:
                raise ValueError("Unapproved plugin")
            engine=nova2.import_engine(plugin)
            if engine is None:
                raise RuntimeError("Nova3 could not import plugin")
            helpers.set_host(urlsplit(engine.url).hostname)
        if category not in getattr(engine,"supported_categories",{"all":""}):
            return "[]"
        if not nova2.run_search((engine,quote(query.strip()),cat)):
            raise RuntimeError("Nova3 plugin search failed")
        return json.dumps(novaprinter.results(),ensure_ascii=False)
    finally:
        helpers.set_host(None)
        novaprinter.begin()
