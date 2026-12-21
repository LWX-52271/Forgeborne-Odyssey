"""Small failure-path tests. No Gradle, Minecraft or GPU required."""
import os
import sys
import tempfile
import unittest
from pathlib import Path
from unittest.mock import patch
from zipfile import ZipFile

import numpy as np
from build import DEV, export
from compare import compare, crop
from verify_jar import resources

sys.path.insert(0, str(DEV))
from xia_render.blueprint import Blueprint, load_blueprint


def grid(keys, cells):
    return Blueprint(-3, 5, -8, 2, 1, 1, keys, np.array(cells, dtype="<u2").reshape(2,1,1))


class PipelineTests(unittest.TestCase):
    def test_palette_order_and_state(self):
        a=grid(["a","b[facing=north]"],[1,0])
        b=grid(["b[facing=north]","a"],[0,1])
        self.assertEqual(compare(a,b,[]),0)
        b.palette[0]="b[facing=south]"
        self.assertEqual(compare(a,b,[[-3,5,-8,-3,5,-8]]),1)
        with self.assertRaisesRegex(ValueError,"outside stage"):
            compare(a,b,[[-2,5,-8,-2,5,-8]])

    def test_crop_and_truncation(self):
        with tempfile.TemporaryDirectory() as tmp:
            path=Path(tmp)/"view.bin"
            city=grid(["a","b"],[1,0])
            crop(city,[-3,-8,-3,-8],path)
            self.assertEqual(load_blueprint(path).grid.tolist(),[[[1]]])
            with self.assertRaisesRegex(ValueError,"invalid camera"):
                crop(city,[-4,-8,-3,-8],path)
            path.write_bytes(path.read_bytes()[:-1])
            with self.assertRaisesRegex(RuntimeError,"payload"):
                load_blueprint(path)

    def test_qa_and_corrupt_cache(self):
        with tempfile.TemporaryDirectory() as tmp:
            root=Path(tmp)
            jar=root/"base.jar"
            jar.write_bytes(b"test")
            def fake(log,args):
                self.assertNotIn(str(root/"classes"),args[3].split(os.pathsep))
                Path(args[-3]).write_bytes(b"valid")
                log.write_text("QA PASS | roofs=1 badRoofColumns=0 floatingClusters=0 "
                               "floatingCells=0 cells_unset=0 doors=2 matBeds=3 cores=4 mats=5")
            with patch("build.CACHE",root),patch("build.run",side_effect=fake) as run:
                args=(root/"classes",jar,42,root,"sample")
                path,_=export(*args)
                export(*args)
                self.assertEqual(run.call_count,1)
                path.write_bytes(b"corrupt")
                export(*args)
                self.assertEqual(run.call_count,2)
                jar.write_bytes(b"revised")
                run.side_effect=lambda log,args:log.write_text("QA FAIL")
                with self.assertRaisesRegex(ValueError,"QA failed"):
                    export(*args)

    def test_extra_assets_fail(self):
        with tempfile.TemporaryDirectory() as tmp:
            with ZipFile(Path(tmp)/"a.jar","w") as old, ZipFile(Path(tmp)/"b.jar","w") as new:
                new.writestr("assets/unrelated.json","{}")
                with self.assertRaisesRegex(ValueError,"unrelated.json"):
                    resources(old,new,{"blocks":[]})


if __name__=="__main__":
    unittest.main()
