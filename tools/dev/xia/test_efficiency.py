"""Offline cache, impact, failure and publication boundary tests."""
import copy
import io
import json
from contextlib import redirect_stdout, redirect_stderr
from pathlib import Path
import sys
from tempfile import TemporaryDirectory
from unittest import TestCase, main
from unittest.mock import patch

import numpy as np
import build, brief, incremental as inc, pipeline, receipts, view_cache
from compare import compare
from test_pipeline import grid


def camera():
    return {"width":320,"height":240,"views":[
        {"name":"north","eye":[0,0,0],"target":[0,0,-5],"fov":55},
        {"name":"south","eye":[0,0,0],"target":[0,0,5],"fov":55}]}


class Offline(TestCase):
    def setUp(self):
        tmp = TemporaryDirectory()
        self.addCleanup(tmp.cleanup)
        self.root = Path(tmp.name)

    def test_receipt_and_image_tampering(self):
        p = self.root/"ok.json"
        src = self.root/"in.png"
        src.write_bytes(b"pixels")
        view_cache.store_view(self.root,"k",src,{"name":"a"},{})
        self.assertIsNotNone(view_cache.load_view(self.root,"k"))
        self.assertIsNone(view_cache.load_view(self.root,"other"))
        (self.root/"view.png").write_bytes(b"edited")
        self.assertIsNone(view_cache.load_view(self.root,"k"))
        old = p.read_text("utf8")
        for corrupt in ("{","[]","null",old.replace('"a"','"b"')):
            p.write_text(corrupt,"utf8")
            self.assertIsNone(receipts.read(p,"k"))

    def test_scene_and_camera_invalidation(self):
        config = camera()
        first = view_cache.identities("scene",config)
        config["views"].reverse()
        self.assertEqual(first,view_cache.identities("scene",config))
        config["views"][0]["eye"][0]=1
        second = view_cache.identities("scene",config)
        self.assertEqual(first["north"],second["north"])
        self.assertNotEqual(first["south"],second["south"])
        config["width"]+=1
        for name in first:
            self.assertNotEqual(view_cache.identities("scene",config)[name],second[name])
            self.assertNotEqual(view_cache.identities("changed",config)[name],second[name])

    def test_crop_hit_and_repair(self):
        a=grid(["a","b"],[1,0])
        src,dst=self.root/"full.bin",self.root/"crop.bin"
        from compare import crop
        crop(a,[-3,-8,-2,-8],src)
        with patch("compare.crop",wraps=crop) as render_crop:
            view_cache.prepare_crop(src,[-3,-8,-3,-8],dst)
            expected=dst.read_bytes()
            view_cache.prepare_crop(src,[-3,-8,-3,-8],dst)
            self.assertEqual(render_crop.call_count,1)
            dst.write_bytes(b"damaged")
            view_cache.prepare_crop(src,[-3,-8,-3,-8],dst)
            self.assertEqual(dst.read_bytes(),expected)
            view_cache.prepare_crop(src,[-2,-8,-2,-8],dst)
            self.assertEqual(render_crop.call_count,3)

    def test_comparison_page_and_image(self):
        from PIL import Image
        for side in ("before","after"):
            d=self.root/side
            d.mkdir()
            (d/"cache.json").write_text("{}")
            Image.new("RGB",(40,32),"red").save(d/"one.png")
        args=(self.root,["one"],["图一"],"标题","old","new")
        from preview import preview
        with patch("preview.preview",wraps=preview) as build_page:
            view_cache.assemble(*args)
            view_cache.assemble(*args)
            self.assertEqual(build_page.call_count,1)
            (self.root/"compare.html").write_text("truncated")
            view_cache.assemble(*args)
            self.assertIn("图一",(self.root/"compare.html").read_text("utf8"))
            (self.root/"overview.jpg").write_bytes(b"")
            view_cache.assemble(*args)
            self.assertEqual(build_page.call_count,3)

    def test_view_selection_and_fallback(self):
        cfg=camera()
        def choose(*points):
            return inc.select(cfg,[{"points":p} for p in points],[-10,-10,10,10],None)[0]
        with patch("incremental.assets_changed",return_value=False):
            self.assertEqual(choose([]),[])
            self.assertEqual(choose([[0,0,-7]]),["north"])
            self.assertEqual(choose([],[[0,0,7]]),["south"])
            for args in (([[0,0,-7]],[[0,0,7]]),(None,),([[0,0,-20]],),([[9,0,0]],)):
                self.assertEqual(choose(*args),["north","south"])
            self.assertTrue(inc.in_frame(np.array([[0,0,-9]]),dict(cfg["views"][0],ortho=5),cfg))
        with patch("incremental.assets_changed",return_value=True):
            self.assertEqual(choose([]),["north","south"])

    def test_bounded_change_collection(self):
        a=grid(["a","b"],[0,0])
        b=grid(["b","a"],[0,1])
        changed=inc.Positions()
        self.assertEqual(compare(a,b,[[-3,5,-8,-3,5,-8]],changed),1)
        self.assertEqual(changed.points,[[-3,5,-8]])
        with patch("incremental.LIMIT",1):
            changed(1,[2],[3])
            self.assertIsNone(changed.points)
        with self.assertRaisesRegex(ValueError,"outside stage"):
            compare(a,b,[],changed)

    def test_seed_identity(self):
        args=["test",42,{"boxes":[]},{"sha256":"a"},{"sha256":"b"},"scripts"]
        original=inc.seed_key(*args)
        camera_only=copy.copy(args)
        camera_only[2]=dict(args[2],views="other.json",title="changed")
        self.assertEqual(original,inc.seed_key(*camera_only))
        for i,v in enumerate(("other",2026,{"boxes":[1]},{"sha256":"changed"},{"doors":1},"script edit")):
            changed=copy.copy(args)
            changed[i]=v
            self.assertNotEqual(original,inc.seed_key(*changed))

    def test_grid_digest(self):
        work=self.root/"gatecheck1"
        work.mkdir()
        classes=self.root/"classes"
        classes.mkdir()
        def mock_audit(work,artifact):
            for name in ("grade-42.png","grade-2026.png","protection.png"):
                (work/name).write_bytes(b"test")
            return ["ok"]
        with patch("incremental.CACHE",self.root/"cache"),patch("check_grid.audit_grid",side_effect=mock_audit) as check:
            report={}
            for _ in range(2):
                inc.source_grid(work,classes,True,report)
            self.assertTrue(report["grid_hit"])
            self.assertEqual(check.call_count,1)
            next((self.root/"cache").rglob("protection.png")).write_bytes(b"broken")
            inc.source_grid(work,classes,True,report)
            self.assertFalse(report["grid_hit"])
            inc.source_grid(work,classes,False,report)
            self.assertEqual(check.call_count,3)

    def test_no_failed_or_final_reuse(self):
        city=grid(["a","b"],[1,0])
        pair=(self.root/"file",{"sha256":"a"})
        report={"qa_hits":[]}
        def run(reuse):
            return inc.seed_checks("test",42,self.root,{"boxes":[]},pair,pair,"s",reuse,report)
        with patch("incremental.CACHE",self.root),patch("xia_render.blueprint.load_blueprint",return_value=city),patch("validate.check") as audit:
            audit.side_effect=ValueError("failed")
            with self.assertRaisesRegex(ValueError,"failed"):
                run(True)
            self.assertFalse(list(self.root.rglob("*.json")))
            audit.side_effect=None
            run(True)
            run(True)
            self.assertEqual(audit.call_count,2)
            self.assertEqual(report["qa_hits"],[42])
            audit.side_effect=ValueError("must recheck")
            with self.assertRaisesRegex(ValueError,"must recheck"):
                run(False)

    def test_read_only_diagnostics(self):
        folder=self.root/"demo"
        folder.mkdir()
        log=folder/"compile.log"
        log.write_text("filler\n"*20000+"Foo.java:18: error: bad\n bad line\n"+"more\n"*100)
        (folder/"old.log").write_text("Error: stale")
        path=folder/"report.json"
        state={"stage":"demo","mode":"quick","seconds":1,"ok":False,"failed_log":"compile.log"}
        receipts.atomic_json(path,state)
        stamp=path.stat().st_mtime_ns
        out=io.StringIO()
        with patch("pipeline.OUT",self.root), patch("pipeline.run") as task,redirect_stdout(out),patch.object(sys,"argv",["test","--stage","demo","--diagnose"]):
            self.assertEqual(pipeline.main(),1)
            task.assert_not_called()
        self.assertEqual(path.stat().st_mtime_ns,stamp)
        self.assertIn("Foo.java:18",out.getvalue())
        self.assertNotIn("stale",out.getvalue())
        self.assertLess(len(out.getvalue()),1200)

    def test_release_guards(self):
        for flags in (["--isolated","--release"],["--release","--quick"],["--release","--preview-changed"],
                      ["--incremental","--verify-existing"],["--summary","--release"]):
            with patch.object(sys,"argv",["test","--stage","demo",*flags]),redirect_stderr(io.StringIO()),self.assertRaises(SystemExit):
                pipeline.options()

    def test_keep_published_report(self):
        folder=self.root/"demo"
        folder.mkdir()
        path=folder/"report.json"
        receipts.atomic_json(path,{"ok":True,"mode":"release"})
        before=path.read_bytes()
        with patch("pipeline.OUT",self.root),patch("pipeline.CACHE",self.root/"cache"),patch("pipeline.run",side_effect=ValueError("broken")),redirect_stdout(io.StringIO()),patch.object(sys,"argv",["test","--stage","demo","--full"]):
            self.assertEqual(pipeline.main(),1)
        self.assertEqual(before,path.read_bytes())
        self.assertIn("broken",(self.root/"_runs/preview/demo/error.log").read_text("utf8"))


if __name__=="__main__":
    main()

