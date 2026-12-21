"""Finalize the accepted repair5 build without touching the historic root JAR."""
import json
import re
from zipfile import ZipFile
from build import OUT, ROOT, require, run


def check_baseline(sha, report):
    require(sha == "7686b9b771c231f60ab9a10676591735b8d506d041da3a92a1def4d87b5d8185",
            "unexpected repair5 build")
    # Repeat the original culling audit against repair4, even though the final
    # release must have no asset differences from repair5.
    from build import HERE, digest
    from cull_faces import audit
    old = ROOT/"build/libs/forgeborneodyssey-0.1.19-repair4.jar"
    require(digest(old) == "5d4a66481514bb1b5a8507bfee6c1e315588a530b01c97819db27c0c9b5bd4ed",
            "unexpected repair4 build")
    report["culling"] = audit(old, json.loads((HERE/"profiles/repair5.json").read_text("utf8")))


def release(work, target):
    init = work/"isolated.gradle"
    init.write_text("""gradle.projectsEvaluated {
    def root = gradle.rootProject
    def dest = root.file('build/libs/final119')
    def jar = root.tasks.named('jar').get()
    jar.destinationDirectory.set(dest)
    def expected = new File(dest, 'forgeborneodyssey-0.1.19.jar')
    if (jar.archiveFile.get().asFile != expected || expected.exists()) {
        throw new GradleException('Unexpected or occupied final JAR destination')
    }
}
""", encoding="utf8")
    require(not target.exists() and not target.parent.is_symlink(), "occupied release destination")
    run(work/"gradle.log", [ROOT/"gradlew.bat", "reobfJar", "--offline", "--daemon",
                            "-Pmod_version=0.1.19", "--init-script", init])
    require(target.is_file(), "missing isolated JAR")


def compare_package(base, target):
    manifest, mods = "META-INF/MANIFEST.MF", "META-INF/mods.toml"
    with ZipFile(base) as old, ZipFile(target) as new:
        require(len(new.namelist()) == len(set(new.namelist())), "duplicate entries")
        require(set(new.namelist()) == set(old.namelist()), "entry list changed")
        changed = sorted(k for k in new.namelist() if new.read(k) != old.read(k))
        require(changed == sorted([manifest, mods]), f"unexpected package changes: {changed[:10]}")
        for k in changed:
            before, after = old.read(k), new.read(k)
            require(before.count(b"0.1.19-repair5") == 1, k)
            before = before.replace(b"0.1.19-repair5", b"0.1.19")
            if k == manifest:
                stamp = rb"(?m)^Implementation-Timestamp: [0-9T:+-]+"
                before, after = (re.sub(stamp, b"", data) for data in (before, after))
            require(before == after, f"unexpected metadata: {k}")
        return changed
