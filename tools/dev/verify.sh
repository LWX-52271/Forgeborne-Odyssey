#!/usr/bin/env bash
# 一条命令跑完全部离线静态验证。不跑 gradle、不开游戏（用户要求编译打包由他自己来）。
#
#   用法：bash tools/dev/verify.sh
#
# 三关：
#   1. 全量 javac（--release 17，全新输出目录，0 error 且真的写出 class 才算过）
#   2. 模型/贴图引用校验（blockstate -> model -> parent -> texture，node）
#   3. 教程书结构校验（patchouli 分类/条目/宏括号，python；没 python 就跳过）
#
# 退出码 0 = 三关全过；非 0 = 有失败，最后一行会说哪关挂了。

set -uo pipefail
cd "$(dirname "$0")/../.." || exit 2
ROOT="$PWD"

ARGS_SRC="D:/大肥鱼/.tmp-bellows/args2.txt"
STAMP=$(date +%Y%m%d_%H%M%S)
OUT="C:/Users/86134/AppData/Local/Temp/fbverify_${STAMP}"
ARGFILE="C:/Users/86134/AppData/Local/Temp/fbverify_${STAMP}.args"
mkdir -p "$OUT"

if [ ! -f "$ARGS_SRC" ]; then
  echo "FAIL: 找不到 $ARGS_SRC（classpath 母版），先确认它还在"
  exit 2
fi

fail=0
stage() { printf '\n== %s ==\n' "$1"; }

# ---------------------------------------------------------------- 1. javac
stage "javac 全量编译"
{
  printf '%s\n' '-d' "$OUT"
  sed -n '3,9p' "$ARGS_SRC"          # --release 17 / -nowarn / -encoding UTF-8 / -cp <大 classpath>
  printf '%s\n' '-proc:none'
  find src/main/java -name '*.java' | sed 's|^\./||' | sort
} > "$ARGFILE"

JAVAC_LOG="C:/Users/86134/AppData/Local/Temp/fbverify_${STAMP}.log"
MSYS2_ARG_CONV_EXCL='*' javac "@$ARGFILE" > "$JAVAC_LOG" 2>&1
rc=$?
if [ $rc -ne 0 ]; then
  echo "javac FAIL (exit $rc)，前 40 行："
  head -40 "$JAVAC_LOG"
  echo "... 全量日志：$JAVAC_LOG"
  fail=1
else
  n=$(find "$OUT" -name '*.class' | wc -l | tr -d ' ')
  if [ "${n:-0}" -lt 50 ]; then
    echo "javac FAIL: 只写出 $n 个 class，像是「0 class 假成功」（argfile 路径或编码问题）"
    fail=1
  else
    echo "javac OK: $n 个 class -> $OUT"
  fi
fi

# ---------------------------------------------------------------- 2. 模型引用
stage "模型/贴图引用"
if command -v node >/dev/null 2>&1 && [ -f tools/dev/validate_model_refs.mjs ]; then
  if node tools/dev/validate_model_refs.mjs; then
    echo "模型引用 OK"
  else
    echo "模型引用 FAIL"
    fail=1
  fi
else
  echo "SKIP: 没有 node 或校验脚本"
fi

# ---------------------------------------------------------------- 3. 教程书
stage "教程书结构"
PY=""
if py -3 -c "pass" >/dev/null 2>&1; then PY="py -3"
elif python -c "pass" >/dev/null 2>&1; then PY="python"
fi
if [ -n "$PY" ] && [ -f tools/dev/check_book.py ]; then
  if PYTHONIOENCODING=utf-8 $PY tools/dev/check_book.py; then
    :
  else
    echo "教程书 FAIL"
    fail=1
  fi
else
  echo "SKIP: 没有 python 或校验脚本"
fi

# ---------------------------------------------------------------- 汇总
echo
if [ $fail -eq 0 ]; then
  echo "VERIFY OK"
  exit 0
else
  echo "VERIFY FAILED"
  exit 1
fi
