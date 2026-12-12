import json, unittest, tempfile, pathlib
from unittest.mock import patch
import nova_runner, nova2, novaprinter
from engines import torrentscsv, solidtorrents
class NovaTest(unittest.TestCase):
    def test_original_csv_plugin_dispatch(self):
        fixture={"torrents":[{"name":"Sintel open film","size_bytes":1024,"seeders":5,"leechers":2,"infohash":"a"*40,"created_unix":123}]}
        with patch.object(torrentscsv,"retrieve_url",return_value=json.dumps(fixture)), patch.object(nova2,"run_search",wraps=nova2.run_search) as dispatch:
            rows=json.loads(nova_runner.run("torrentscsv","Sintel","all"))
        self.assertEqual(dispatch.call_count,1)
        self.assertEqual(len(rows),1)
        self.assertTrue(rows[0]["link"].startswith("magnet:?xt=urn:btih:"))
        self.assertEqual(rows[0]["size"],"1024")
        self.assertEqual(rows[0]["seeds"],"5")
    def test_preserves_full_provider_page(self):
        fixture={"torrents":[{"name":"Open test film "+str(i),"size_bytes":1024,"seeders":i,"leechers":2,"infohash":format(i,"040x"),"created_unix":123} for i in range(100)]}
        with patch.object(torrentscsv,"retrieve_url",return_value=json.dumps(fixture)):
            rows=json.loads(nova_runner.run("torrentscsv","Open test film","all"))
        self.assertEqual(len(rows),100)
        self.assertEqual(len({row["link"] for row in rows}),100)
    def test_capabilities_and_size(self):
        self.assertIn("<torrentscsv>",nova_runner.capabilities())
        self.assertIn("<solidtorrents>",nova_runner.capabilities())
        self.assertNotIn("archive_media",nova_runner.capabilities())
        self.assertEqual(novaprinter.anySizeToBytes("1.5 GB"),1610612736)
    def test_plugin_store_lifecycle(self):
        import plugin_store
        fixture='''# VERSION: 1.0
from novaprinter import prettyPrinter
class fixture:
    name="Open test plugin"
    url="https://example.org"
    supported_categories={"all":"", "movies":""}
    def search(self,what,cat="all"):
        prettyPrinter({"name":"Authorized test film","link":"magnet:?xt=urn:btih:"+"a"*40,"size":1024,"seeds":1,"leech":0,"engine_url":self.url})
'''
        with tempfile.TemporaryDirectory() as root:
            try:
                plugin_store.configure(root,"[]")
                meta=json.loads(nova_runner.inspect(fixture))
                self.assertEqual(meta["id"],"fixture")
                with self.assertRaises(ValueError):
                    nova_runner.install(fixture,"","wrong")
                nova_runner.install(fixture,"",meta["sha256"])
                self.assertEqual(json.loads(nova_runner.catalog())[0]["id"],"fixture")
                self.assertEqual(len(json.loads(nova_runner.run("fixture","Authorized","movies"))),1)
                self.assertEqual(json.loads(nova_runner.run("fixture","Authorized","music")),[])
                new=fixture.replace("VERSION: 1.0","VERSION: 1.1").replace("Authorized test film","Updated authorized film")
                nova_runner.install(new,"",json.loads(nova_runner.inspect(new))["sha256"])
                self.assertEqual(json.loads(nova_runner.run("fixture","Authorized","all"))[0]["name"],"Updated authorized film")
                nova_runner.remove("fixture")
                self.assertEqual(json.loads(nova_runner.catalog()),[])
                with self.assertRaises(ValueError):
                    nova_runner.run("fixture","Authorized","all")
            finally:
                plugin_store._root=None
                plugin_store._defaults={}
    def test_unapproved_plugin(self):
        for name in ("unknown","archive_media","publicdomain"):
            with self.assertRaises(ValueError):
                nova_runner.run(name,"Sintel","all")
if __name__=="__main__":
    unittest.main()
