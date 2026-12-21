"""Short, read-only run summaries; only inspect logs from the recorded run."""
import re
from pathlib import Path

SIGNAL = re.compile(r"^\s*(?:Caused by:|.*?\.java:\d+:|(?:[\w.]*Error|\w*Exception):|"
                    r"\* What went wrong:|FAIL(?:URE)?\b|error:|错误[:：])", re.I)


def errors(path):
    try:
        with path.open("rb") as f:
            end = f.seek(0, 2)
            f.seek(max(end - 65536, 0))
            lines = [x.strip() for x in f.read().decode("utf8", "replace").splitlines() if x.strip()]
    except OSError:
        return []
    hits = [i for i, line in enumerate(lines) if SIGNAL.search(line)]
    indices = [j for i in hits[:2] + hits[-1:] for j in (i, i+1) if j < len(lines)]
    return list(dict.fromkeys(lines[i][:215] for i in (indices or range(max(0,len(lines)-3),len(lines)))))[:5]


def summary(report):
    state = "PASS" if report.get("ok") else "FAIL"
    parts = [state, report.get("stage","?"), report["mode"], f"{report['seconds']}s"]
    if report.get("changes"):
        parts.append("差异 42/2026 " + "/".join(str(report["changes"].get(str(i),report["changes"].get(i))) for i in (42,2026)))
    if "qa_hits" in report:
        parts.append(f"专项复用 {len(report['qa_hits'])}/2")
    if "views" in report:
        parts.append(f"对照 {len(report['views'])}/{report.get('total_views',len(report['views']))} 组")
    if "render_hits" in report:
        parts.append(f"图片复用 {sum(report['render_hits'].values())}/{2*len(report.get('views',[]))}")
    if "grid_hit" in report:
        parts.append("分区复用" if report["grid_hit"] else "分区重检")
    if report.get("selection"):
        parts.append(report["selection"])
    if report.get("focus"):
        parts.append("优先近景 "+", ".join(report["focus"]))
    if report.get("jar_sha256"):
        parts.append(f"验包 {report['jar_sha256'][:12]}")
    if report.get("error"):
        parts.append(report["error"][:280])
    return " | ".join(parts)


def diagnose(report, work):
    print(summary(report))
    if report.get("ok"):
        return
    # No directory scan here. A previous failed run may have left unrelated logs.
    name = report.get("failed_log", "error.log")
    if Path(name).name != name or not name.endswith(".log"):
        name = "error.log"
    path = work / name
    print(path)
    for line in errors(path):
        print("  " + line)

