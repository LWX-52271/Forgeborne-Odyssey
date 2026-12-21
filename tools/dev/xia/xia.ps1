# Run from any directory. Use the project's Python, then the local offline renderer environment.
$ErrorActionPreference = 'Stop'
$local = Join-Path $PSScriptRoot '.venv/Scripts/python.exe'
$existing = Join-Path $HOME '.codex/tools/markitdown-env/Scripts/python.exe'
$python = if ($env:XIA_PYTHON) { $env:XIA_PYTHON } elseif (Test-Path $local) { $local } elseif (Test-Path $existing) { $existing } else { 'py' }
& $python -B -X utf8 (Join-Path $PSScriptRoot 'pipeline.py') @args
exit $LASTEXITCODE
