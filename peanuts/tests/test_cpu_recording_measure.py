import pathlib, unittest
root=pathlib.Path(__file__).resolve().parents[2]
def read(p): return (root/p).read_text(errors='ignore')
class Measure(unittest.TestCase):
 def test_counters(self):
  d=read('dm/gfx/vk_android/vka_draw.c'); e=read('dm/gfx/vk_android/vka_enc.c'); p=read('dm/gfx/vk_android/vka_perf.c')
  self.assertIn('char dp[1500], ep[800]; double dus = 0; vka_draw_pace(dp, sizeof dp, &dus); vka_enc_pace(ep, sizeof ep, nf);',p)
  for x in ['cpu-measure','payload repeat','changed descriptors','make_images+hazards','rp_begin']: self.assertIn(x,d)
  for x in ['enc-measure encoder spin','replay spin','g_enc_futex_total_ns','g_rep_futex_total_ns','g_batches']: self.assertIn(x,e)
if __name__=='__main__': unittest.main()
