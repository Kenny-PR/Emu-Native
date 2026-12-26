"""The committed shader chain headers hold the versions the tools in this tree compute.

vk_android_build.py stops a phone build when engine/gfx/nvn/dmsh_chain_vk.h does not hold
the current Vulkan library version and ABI, and dmsh_chain.py's header gates the translator
front half the same way. A merge that touches any chain input (even a frozen manifest
comment in vk_android_delta.py, whose bytes are part of the tools digest) without
regenerating the header -- or restoring the input -- breaks every on-device shader build
while CI stays green, so this runs in the wiring tests CI already runs.
"""
import os
import re
import subprocess
import sys
import unittest
from pathlib import Path
from unittest import mock

REPO = Path(__file__).resolve().parents[1]
sys.path[:0] = [str(REPO / 'packer')]


def define(header, name):
    m = re.search(r'#define ' + name + r' "([0-9a-f]+)"', (REPO / header).read_text(encoding='utf-8'))
    return m.group(1) if m else None


class ShaderChainHeader(unittest.TestCase):
    def test_committed_headers_match_the_tools(self):
        # Default translator options: the headers are written for those (dmsh_chain.py).
        with mock.patch.dict(os.environ):
            os.environ.pop('XLATE_DEBUG', None)
            os.environ.pop('XLATE_REDUCED', None)
            import dmsh_chain
            import vk_android_delta as delta
            # vk_android_build.py is a script, not a module: ask it for its version.
            vk_version = subprocess.run(
                [sys.executable, str(REPO / 'packer/vk_android_build.py'), '--version'],
                capture_output=True, text=True, env=os.environ).stdout.strip()

            self.assertEqual(
                define('engine/gfx/nvn/dmsh_chain.h', 'DMSH_CHAIN'), dmsh_chain.version(),
                'run packer/dmsh_chain.py --header and commit engine/gfx/nvn/dmsh_chain.h')
            self.assertEqual(
                define('engine/gfx/nvn/dmsh_chain_vk.h', 'DMSH_VK_CHAIN'), vk_version,
                'run packer/vk_android_build.py --header and commit engine/gfx/nvn/dmsh_chain_vk.h, '
                'or restore the changed chain input')
            self.assertEqual(
                define('engine/gfx/nvn/dmsh_chain_vk.h', 'DMSH_VK_ABI'), delta.abi_digest(),
                'run packer/vk_android_build.py --header and commit engine/gfx/nvn/dmsh_chain_vk.h')


if __name__ == '__main__':
    unittest.main()
