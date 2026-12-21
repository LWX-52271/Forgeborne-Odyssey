"""Xia offline QA. Run xia.ps1 --help from the project root."""
import argparse
import json
import os
from pathlib import Path
import re
import sys
import time
import traceback

from build import (StepError, ASSETS, CACHE, DEV, HERE, JAVA, OUT, ROOT, SOURCES, compile_java,
                   digest, export, fingerprint, package, require, write_json)

sys.path.insert(0,str(DEV))


def slug(s):
    if not re.fullmatch(r"[a-z0-9][a-z0-9_-]*",s):
        raise argparse.ArgumentTypeError("use a stage name such as rear1")
    return s


def options():
    parser=argparse.ArgumentParser(description="夏都离线验收。默认双种子回归并生成对照页。")
    parser.add_argument("--stage",type=slug,required=True)
    parser.add_argument("--baseline",type=slug,help="默认取阶段配置里的上一版")
    modes=parser.add_mutually_exclusive_group()
    modes.add_argument("--check",action="store_true",help="仅做双种子和专项检查")
    modes.add_argument("--verify-existing",action="store_true",help="含预览，核验已有发行包，不运行 Gradle")
    modes.add_argument("--release",action="store_true",help="复核预览后运行一次离线打包并验包")
    modes.add_argument("--quick",action="store_true",help="双种子检查，可复用未变专项，不渲染")
    modes.add_argument("--incremental",action="store_true",help="复用未变专项，完整机位预览")
    modes.add_argument("--preview-changed",action="store_true",help="仅预览可能受影响的机位，不能用于发布")
    modes.add_argument("--full",action="store_true",help="全专项及完整预览，与默认模式一致")
    modes.add_argument("--summary",action="store_true",help="只读最近一次摘要，不运行检查")
    modes.add_argument("--diagnose",action="store_true",help="只读最近一次错误和相关日志短摘")
    parser.add_argument("--isolated",action="store_true",help="写入独立验收目录，保留历史报告")
    args=parser.parse_args()
    if args.isolated and args.release:
        parser.error("独立验收不能发布")
    return args


def run(args,work,report):
    if sys.flags.optimize:
        raise RuntimeError("Python -O disables regression assertions")
    import validate
    from view_cache import cached_render, prepare_crop, assemble
    import incremental as inc
    from verify_jar import verify
    stage=args.stage
    profile=HERE/"profiles"/(stage+".json")
    cfg=json.loads(profile.read_text("utf8"))
    baseline=args.baseline or slug(cfg["baseline"])
    require(baseline==cfg["baseline"] and baseline!=stage,"baseline must match the stage profile")
    props=dict(re.findall(r"(?m)^(mod_id|mod_version)=(\S+)",(ROOT/"gradle.properties").read_text("utf8")))
    prefix=ROOT/"build/libs"/(props["mod_id"]+"-"+props["mod_version"]+"-")
    base=Path(str(prefix)+baseline+".jar")
    target=Path(str(prefix)+stage+".jar")
    official = stage == "final119"
    if official:
        require(props["mod_version"] == "0.1.19" and baseline == "repair5", "wrong final baseline")
        target = ROOT/"build/libs/final119/forgeborneodyssey-0.1.19.jar"
    require(base.is_file(),f"missing baseline JAR: {base}")
    base_hash=digest(base)
    if official:
        from final119 import check_baseline
        check_baseline(base_hash, report)
    report.update(stage=stage,baseline=baseline,baseline_sha256=base_hash)
    if args.release:
        require(not target.exists(),f"已有同名发行包，请用 --verify-existing 核验：{target}")
    if args.verify_existing:
        require(target.is_file(),f"missing {target}")
    if cfg.get("boundary_culling"):
        from cull_faces import audit
        report["culling"] = audit(base, cfg)
    validate.block_files(cfg["blocks"])
    if stage=="refine1":
        from refine_models import check_models
        check_models(cfg)
    if cfg.get("gates"):
        from gate_pose import poses
        from gate_check import models
        models()
        poses(work)
    classes=compile_java(work)
    records,changes,results,paths={},{},[],{}
    report["qa_hits"]=[]
    allow_cache=args.quick or args.incremental or args.preview_changed
    signature=inc.checks_signature()
    for seed in (42,2026):
        before=export(classes,base,seed,work,"baseline")
        after=export(classes,classes,seed,work,"source")
        result=inc.seed_checks(stage,seed,work,cfg,before,after,signature,allow_cache,report)
        results.append(result)
        if "field_ridges" in result:
            report.setdefault("field_ridges",{})[seed]=result["field_ridges"]
        if "support_audit" in result:
            report.setdefault("support_audit",{})[seed]=result["support_audit"]
            report.setdefault("plant_moves",{})[seed]=result["plant_moves"]
        changes[seed]=result["count"]
        records[seed]=metrics=after[1]
        if seed==42:
            paths={"before":before[0],"after":after[0]}
    if official:
        require(not any(changes.values()), "final blueprint changed")
    report.update(seeds=records,changes=changes)
    if stage in ("worldcheck1","refine1") or cfg.get("protection"):
        from check_grid import audit_grid
        report["grid"]=inc.source_grid(work,classes,allow_cache,report)
    if not allow_cache:
        print(f"PASS {baseline} → {stage} | 42 / 2026 差异 {changes[42]} / {changes[2026]} | "
          f"越界 0 | 屋面 {metrics['roofs']} | 悬空 0 | 床位 {metrics['matBeds']}",flush=True)
    if args.check or args.quick:
        return
    camera=inc.cameras(cfg)
    labels=dict(zip([v["name"] for v in camera["views"]],cfg["labels"]))
    names=list(labels)
    report["total_views"]=len(names)
    if args.preview_changed:
        names,report["selection"]=inc.select(camera,results,cfg["crop"],base)
    report.update(views=names,render_hits={},focus=inc.priorities(camera,results,names))
    if not names:
        return
    assets=fingerprint(p for p in ASSETS.parent.rglob("*") if p.is_file())
    for side,path in paths.items():
        prepare_crop(path,cfg["crop"],work/(side+".bin"))
        prior=side=="before"
        report["render_hits"][side]=cached_render(work,cfg,camera,names,side,
            base_hash if prior else assets,base if prior else None)
    title=cfg["title"]+(" · 局部辅助预览" if args.preview_changed else "")
    assemble(work,names,[labels[n] for n in names],title,baseline,stage)
    if not allow_cache:
        print(f"PASS {len(names)} 组对照 | {work.relative_to(ROOT)}/overview.jpg · compare.html",flush=True)
    if allow_cache:
        return
    review=work/"preview.json"
    snapshot={"checks":signature,"tools":fingerprint([*HERE.glob("*.py"),*HERE.glob("*.java"),
              DEV/"xia_hall_check.py",HERE/"xia.ps1",DEV/cfg["views"]]),"profile":digest(profile),"classes":classes.name,"baseline":base_hash,
              "registry":digest(JAVA/"core/registration/ModBlocks.java"),"resources":assets,
              "images":[digest(work/side/"cache.json") for side in ("before","after")]}
    if stage in ("worldcheck1","refine1") or cfg.get("protection"):
        if stage=="refine1":
            snapshot["detail"]=fingerprint([HERE/"refine_models.py",HERE/"refine_check.py",
                JAVA/"core/registration/ModItems.java",*(JAVA/"blocks"/(s+".java") for s in
                ("WoodenDoubleDoorBlock","RoadSoilBlock","XiaDisplayBlock"))])
        snapshot["generation"]=fingerprint([*JAVA.glob("world/Xia*.java"),
            JAVA/"core/registration/ModStructures.java",JAVA/"core/ForgeborneOdyssey.java",
            HERE/"CapitalCheck.java",HERE/"check_grid.py"])
    if cfg.get("protection"):
        snapshot["runtime"]=fingerprint([*JAVA.rglob("*.java"), HERE/"ProtectionCheck.java",
            HERE/"GateCheck.java",HERE/"gate_pose.py",HERE/"gate_check.py",HERE/"verify_jar.py",
            ROOT/"src/main/resources/forgeborneodyssey.mixins.json",HERE/"pipeline.py"])
    if args.release:
        require(review.exists() and json.loads(review.read_text("utf8"))==snapshot,
                "预览缺失或输入有变化。先运行默认预览，核对近景后再发布。")
        require(official or any(changes.values()) or cfg["blocks"] or cfg.get("extra_resources")
                or cfg.get("runtime_changes"),"no stage changes")
        require(not target.exists(),f"已有同名发行包，请用 --verify-existing 核验或给新阶段命名：{target}")
        if official:
            from final119 import release
            release(work, target)
        else:
            package(work,props["mod_version"]+"-"+stage,target)
    elif not args.verify_existing:
        write_json(review,snapshot)
    if args.release or args.verify_existing:
        require(target.is_file(),f"missing {target}")
        require(base_hash==digest(base),"baseline changed during run")
        if official:
            from final119 import compare_package
            report["metadata_only"] = compare_package(base, target)
        n=verify(base,target,cfg,work,classes,records)
        if stage in ("worldcheck1","refine1") or cfg.get("protection"):
            require(audit_grid(work,target)==report["grid"],"packaged grid differs from source")
        report.update(jar=str(target),jar_sha256=digest(target),resource_changes=n)
        print(f"PASS {target.name} | 资源差异 {n} | 包内两份蓝图与源码一致")


def main():
    from brief import summary, diagnose
    args=options()
    os.chdir(ROOT)
    stage=args.stage
    latest=OUT/"_runs"/"latest"/(stage+".json")
    if args.summary or args.diagnose:
        try:
            work=OUT/stage
            if latest.exists():
                relative=Path(json.loads(latest.read_text("utf8"))["work"])
                work=(OUT/relative).resolve()
                require(work.is_relative_to(OUT.resolve()) and work.name==stage,"invalid report location")
            report=json.loads((work/"report.json").read_text("utf8"))
            if args.diagnose:
                diagnose(report,work)
            else:
                print(summary(report))
            print(work/"report.json")
            return 0 if report["ok"] else 1
        except (OSError,ValueError,KeyError,TypeError) as exc:
            print(f"无法读取报告：{exc}",file=sys.stderr)
            return 2
    mode=next((name for name in ("quick","incremental","preview_changed","check","release")
               if getattr(args,name)), "verify" if args.verify_existing else "preview")
    # A failed rerun must not replace a successful historical release report.
    published = (OUT/stage/"report.json")
    try:
        previous=json.loads(published.read_text("utf8"))
        preserve=previous.get("ok") and previous.get("mode") in ("verify","release")
    except (ValueError,OSError,AttributeError):
        preserve=published.exists()
    isolated=args.isolated or args.quick or args.incremental or args.preview_changed or preserve
    work=OUT/"_runs"/mode/stage if isolated else OUT/stage
    work.mkdir(parents=True,exist_ok=True)
    CACHE.mkdir(exist_ok=True)
    report={"stage":stage,"mode":mode,"ok":False}
    start=time.monotonic()
    try:
        run(args,work,report)
        report["ok"]=True
    except Exception as exc:
        log=work/"error.log"
        log.write_text(traceback.format_exc(),encoding="utf8")
        report["error"]=f"{type(exc).__name__}: {exc}"[:500]
        if isinstance(exc,StepError):
            report["failed_log"]=exc.log.name
    finally:
        report["seconds"]=round(time.monotonic()-start,1)
        write_json(work/"report.json",report)
        write_json(latest,{"work":str(work.relative_to(OUT))})
    if report["ok"]:
        print(summary(report))
        if report.get("views") and mode in ("incremental","preview_changed"):
            print(work/"compare.html")
    else:
        diagnose(report,work)
    return 0 if report["ok"] else 1


if __name__=="__main__":
    sys.exit(main())
