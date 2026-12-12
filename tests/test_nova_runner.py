import json, unittest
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
    def test_capabilities_and_size(self):
        self.assertIn("<torrentscsv>",nova_runner.capabilities())
        self.assertIn("<solidtorrents>",nova_runner.capabilities())
        self.assertNotIn("archive_media",nova_runner.capabilities())
        self.assertEqual(novaprinter.anySizeToBytes("1.5 GB"),1610612736)
    def test_unapproved_plugin(self):
        for name in ("unknown","archive_media","publicdomain"):
            with self.assertRaises(ValueError):
                nova_runner.run(name,"Sintel","all")
if __name__=="__main__":
    unittest.main()
