import json, unittest
from unittest.mock import patch
import nova_runner, nova2
from engines import archive_media, publicdomain
class NovaTest(unittest.TestCase):
    def test_python_plugin_executes_and_filters(self):
        fixture = {"response":{"docs":[{"identifier":"sintel","title":"Sintel","mediatype":"movies","licenseurl":"https://creativecommons.org/licenses/by/3.0/"},{"identifier":"bad","title":"No license"},{"identifier":"../evil","title":"Bad ID","rights":"public domain"}]}}
        with patch.object(archive_media,"retrieve_url",return_value=json.dumps(fixture)) as network:
            rows=json.loads(nova_runner.run("archive_media","Sintel","movies"))
        self.assertEqual(len(rows),1)
        self.assertEqual(rows[0]["archive_id"],"sintel")
        self.assertEqual(rows[0]["seeds"],"-1")
        self.assertIn("Sintel",network.call_args.args[0])
    def test_publicdomain_search_and_resolve(self):
        html = '<a href="nshowmovie.html?movieid=552">Black Americana 1</a><a href="https://evil.example/nshowmovie.html?movieid=6">Black Americana fake</a>'
        with patch.object(publicdomain,"retrieve_url",return_value=html):
            rows=json.loads(nova_runner.run("publicdomain","Black Americana","movies"))
        self.assertEqual(len(rows),1)
        self.assertEqual(rows[0]["resolver"],"publicdomain")
        detail = '<a href="https://www.publicdomaintorrents.com/bt/btdownload.php?file=Black_Americana1_PSP.MP4.torrent&amp;type=torrent">Click for PSP MP4</a>'
        with patch.object(publicdomain,"retrieve_url",return_value=detail):
            self.assertIn("MP4.torrent",nova_runner.resolve("publicdomain",rows[0]["link"]))
        self.assertEqual(json.loads(nova_runner.run("publicdomain","Black Americana","music")),[])
    def test_actual_upstream_dispatcher(self):
        self.assertEqual(nova2.import_engine("archive_media"), archive_media.archive_media)
        self.assertIn("<archive_media>",nova_runner.capabilities())
        with patch.object(nova2,"run_search",wraps=nova2.run_search) as dispatch, patch.object(archive_media,"retrieve_url",return_value='{"response":{"docs":[]}}'):
            nova_runner.run("archive_media","Sintel","movies")
            self.assertEqual(dispatch.call_count,1)
            self.assertIs(dispatch.call_args.args[0][0],archive_media.archive_media)
    def test_legacy_http_catalog_link_upgrades(self):
        self.assertEqual(publicdomain.safe_link(publicdomain.BASE,"http://www.publicdomaintorrents.com/bt/btdownload.php?file=foo.torrent&type=torrent"),"https://www.publicdomaintorrents.com/bt/btdownload.php?file=foo.torrent&type=torrent")
    def test_unapproved_plugin(self):
        with self.assertRaises(ValueError):
            nova_runner.run("unknown","Sintel","all")
    def test_reset(self):
        with patch.object(archive_media,"retrieve_url",return_value='{"response":{"docs":[]}}'):
            self.assertEqual(json.loads(nova_runner.run("archive_media","none","all")),[])
if __name__=="__main__":
    unittest.main()
