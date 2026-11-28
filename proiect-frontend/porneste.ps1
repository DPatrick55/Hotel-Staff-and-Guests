$ErrorActionPreference = 'Stop'
$runtime = Join-Path $env:USERPROFILE '.cache\codex-runtimes\codex-primary-runtime\dependencies'
$node = Join-Path $runtime 'node\bin\node.exe'
$pnpm = Join-Path $runtime 'bin\fallback\pnpm.cmd'
$cli = Join-Path $PSScriptRoot 'node_modules\@vue\cli-service\bin\vue-cli-service.js'

if (-not (Test-Path $node) -or -not (Test-Path $pnpm)) {
    throw 'Nu am găsit Node și pnpm din Codex. Instalează Node.js și pnpm pentru a porni proiectul.'
}
if (-not (Test-Path $cli)) {
    throw 'Lipsesc dependențele proiectului. Instalează-le înainte de pornire.'
}

$env:PATH = "$(Join-Path $runtime 'node\bin');$(Join-Path $runtime 'bin\fallback');$env:PATH"
Push-Location $PSScriptRoot
try {
    & $node $cli serve
    exit $LASTEXITCODE
} finally {
    Pop-Location
}
