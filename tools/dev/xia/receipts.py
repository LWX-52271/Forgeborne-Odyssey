"""Content-addressed receipts. A partial or corrupt write is always a miss."""
import hashlib
import json
import os
import tempfile
from pathlib import Path


def key(value):
    return hashlib.sha256(json.dumps(value, sort_keys=True, separators=(",", ":"),
                                     ensure_ascii=False, allow_nan=False).encode()).hexdigest()


def atomic_json(path, value):
    path = Path(path)
    path.parent.mkdir(parents=True, exist_ok=True)
    with tempfile.NamedTemporaryFile(dir=path.parent, delete=False) as f:
        tmp = Path(f.name)
        try:
            f.write(json.dumps(value, ensure_ascii=False, indent=2, allow_nan=False).encode())
        except BaseException:
            f.close()
            tmp.unlink(missing_ok=True)
            raise
    try:
        os.replace(tmp, path)
    finally:
        tmp.unlink(missing_ok=True)


def save(path, identity, result):
    atomic_json(path, {"id": identity, "result": result, "checksum": key([identity, result])})


def read(path, identity):
    try:
        data = json.loads(path.read_text("utf8"))
        if data["id"] == identity and data["checksum"] == key([identity, data["result"]]):
            return data["result"]
    except (OSError, ValueError, KeyError, TypeError):
        pass
    return None

