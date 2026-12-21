"""Local JDK/Gradle jobs. All commands log to files, never start Minecraft."""
import hashlib
import json
import os
from pathlib import Path
import re
import subprocess
import sys
import tempfile
import shutil
import uuid
from functools import lru_cache
from receipts import atomic_json as write_json, key, read, save

HERE = Path(__file__).resolve().parent
DEV = HERE.parent
ROOT = DEV.parents[1]
OUT = DEV / "out/xia_capital/pipeline"
CACHE = OUT / "_cache"
JAVA = ROOT / "src/main/java/com/lwx/forgeborneodyssey"
DUMPER = DEV / "xia_dump/XiaDumpMain.java"
SOURCES = JAVA / "world/xia"
ASSETS = ROOT / "src/main/resources/assets/forgeborneodyssey"
PY = [sys.executable, "-B", "-X", "utf8"]


def require(ok, message):
    if not ok:
        raise ValueError(message)


def digest(path):
    with path.open("rb") as f:
        return hashlib.file_digest(f, "sha256").hexdigest()


def fingerprint(paths):
    h = hashlib.sha256()
    for path in sorted(paths):
        h.update(str(path.relative_to(ROOT)).encode())
        h.update(digest(path).encode())
    return h.hexdigest()


class StepError(RuntimeError):
    def __init__(self, log, status):
        from brief import errors
        self.log = log
        super().__init__(f"{log.name} (exit {status}): " + " | ".join(errors(log))[:400])


@lru_cache(maxsize=2)
def jdk(tool):
    binary = Path(shutil.which(tool) or tool).resolve()
    release = binary.parent.parent/"release"
    return [str(binary), digest(binary), digest(release) if release.is_file() else None]


def run(log, args):
    with log.open("wb") as stream:
        result = subprocess.run([str(v) for v in args], cwd=ROOT, stdout=stream,
                                stderr=subprocess.STDOUT, stdin=subprocess.DEVNULL)
    if result.returncode:
        raise StepError(log, result.returncode)


def compile_java(work):
    sources = sorted(SOURCES.rglob("*.java"))
    identity = key([fingerprint([DUMPER, *sources]), jdk("javac"), "--release 17", digest(HERE/"build.py")])
    classes = CACHE / ("classes-v2-" + identity)
    stamp = classes / ".ready"
    if stamp.is_file() and read(stamp, identity) == fingerprint(classes.rglob("*.class")):
        return classes
    # Rebuild in isolation; never merge stale .class files into a fresh compilation.
    with tempfile.TemporaryDirectory(dir=CACHE) as tmp:
        output = Path(tmp)/"compiled"
        output.mkdir()
        run(work/"compile.log", ["javac", "-encoding", "UTF-8", "--release", "17",
                                "-d", output, *sources, DUMPER])
        (output/"driver").mkdir()
        (output/"XiaDumpMain.class").replace(output/"driver/XiaDumpMain.class")
        if classes.exists():
            classes.rename(CACHE / ("invalid-classes-" + uuid.uuid4().hex))
        output.rename(classes)
        save(stamp, identity, fingerprint(classes.rglob("*.class")))
    return classes


def export(classes, artifact, seed, work, role):
    """Cache immutable snapshots by compiled input, dumper and seed. Verify before reuse."""
    source = digest(artifact) if artifact.is_file() else fingerprint(artifact.rglob("*.class"))
    driver = classes / "driver/XiaDumpMain.class"
    identity = key([source, digest(DUMPER), digest(driver) if driver.is_file() else None,
                    seed, jdk("java"), digest(HERE/"build.py")])
    name = f"{source}-v2-{identity[:16]}-{seed}"
    folder = CACHE / name
    folder.mkdir(exist_ok=True)
    dump = folder / "city.bin"
    meta = folder / "ok.json"
    if meta.exists() and dump.exists():
        record = read(meta, identity)
        if record and digest(dump) == record["sha256"]:
            return dump, record
    log = work / f"{role}-{seed}.log"
    cp = os.pathsep.join(map(str, [artifact, classes / "driver"]))
    with tempfile.TemporaryDirectory(dir=folder) as tmp:
        path = Path(tmp) / "dump.bin"
        run(log, ["java", "-Xmx2G", "-cp", cp, "XiaDumpMain", path, folder / "stats.txt", seed])
        text = log.read_text("utf8", errors="replace")
        require("QA PASS |" in text, f"QA failed: {log}")
        metrics = {k: int(v) for k, v in re.findall(r"(\w+)=(\d+)", text)}
        for metric in ("badRoofColumns", "floatingClusters", "floatingCells", "cells_unset"):
            require(metrics.get(metric) == 0, f"{metric}={metrics.get(metric)}: {log}")
        record = {k: metrics[k] for k in ("roofs","floatingCells","doors","matBeds","cores","mats")}
        record["sha256"] = digest(path)
        path.replace(dump)
        save(meta, identity, record)
    return dump, record


def package(work, version, target):
    require(re.fullmatch(r"[a-z0-9][a-z0-9.-]*", version), "invalid mod version")
    run(work / "gradle.log", [ROOT / "gradlew.bat", "reobfJar", "--offline", "--daemon",
                              "-Pmod_version=" + version])
    require(target.is_file(), f"Gradle did not produce {target}")
