import unittest,tempfile,urllib.request
from pathlib import Path
from liquid_cast import public_id,https_url,is_cdn,byte_range,LocalRelay
class Tests(unittest.TestCase):
 def test_urls(self):
  self.assertEqual(public_id("https://x.com/i/web/status/1234567890"),"1234567890")
  self.assertIsNone(public_id("https://x.com.evil.test/a/status/1234567890"))
  self.assertIsNone(https_url("https://user:pass@example.org"))
  self.assertFalse(is_cdn("https://video.twimg.com.evil.test/a.mp4"))
 def test_ranges(self):
  self.assertEqual(byte_range("bytes=3-5",10),(3,5,True))
  self.assertEqual(byte_range("bytes=-3",10),(7,9,True))
  with self.assertRaises(ValueError):byte_range("bytes=10-",10)
 def test_relay(self):
  with tempfile.TemporaryDirectory() as tmp:
   p=Path(tmp)/"media.mp4";p.write_bytes(b"0123456789");r=LocalRelay("127.0.0.1",p)
   try:
    with urllib.request.urlopen(urllib.request.Request(r.url,headers={"Range":"bytes=2-5"})) as res:
     self.assertEqual(res.status,206);self.assertEqual(res.read(),b"2345")
   finally:r.close()
if __name__=="__main__":unittest.main()
