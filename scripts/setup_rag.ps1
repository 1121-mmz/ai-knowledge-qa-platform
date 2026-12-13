param(
    [switch]$InstallOllama,
    [switch]$PullModels,
    [switch]$InstallPythonDependencies,
    [switch]$StartService
)

$ErrorActionPreference = "Stop"
$Root = Split-Path -Parent $PSScriptRoot
$RagDir = Join-Path $Root "rag-service"

$ollamaPath = (Get-Command ollama -ErrorAction SilentlyContinue).Source
if (-not $ollamaPath) {
    $defaultOllama = Join-Path $env:LOCALAPPDATA "Programs\Ollama\ollama.exe"
    if (Test-Path -LiteralPath $defaultOllama) {
        $ollamaPath = $defaultOllama
    }
}
if (-not $ollamaPath) {
    if ($InstallOllama) {
        Write-Host "使用 winget 安装 Ollama..."
        winget install --id Ollama.Ollama -e --accept-source-agreements --accept-package-agreements
        $ollamaPath = (Get-Command ollama -ErrorAction SilentlyContinue).Source
        if (-not $ollamaPath) {
            $defaultOllama = Join-Path $env:LOCALAPPDATA "Programs\Ollama\ollama.exe"
            if (Test-Path -LiteralPath $defaultOllama) {
                $ollamaPath = $defaultOllama
            }
        }
    }
}
if (-not $ollamaPath) {
    throw "未找到 Ollama。安装后重新运行，或追加 -InstallOllama。"
}

if ($PullModels) {
    Write-Host "拉取对话模型 qwen:4b..."
    & $ollamaPath pull qwen:4b
    Write-Host "拉取向量模型 nomic-embed-text..."
    & $ollamaPath pull nomic-embed-text
}

if ($InstallPythonDependencies) {
    Push-Location $RagDir
    try {
        python -m pip install -r requirements.txt
    } finally {
        Pop-Location
    }
}

if ($StartService) {
    Push-Location $RagDir
    try {
        Write-Host "启动 RAG: http://127.0.0.1:8000"
        python -m uvicorn main:app --host 127.0.0.1 --port 8000
    } finally {
        Pop-Location
    }
}
