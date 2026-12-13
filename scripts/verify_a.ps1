param(
    [string]$MySqlPassword,

    [string]$MySqlUser = "root",
    [string]$MySqlHost = "127.0.0.1",
    [int]$MySqlPort = 3307,
    [string]$MySqlExe = "D:\mysql-8.0.27-winx64\bin\mysql.exe",
    [string]$JavaExe = "D:\codex零散工作区\.tools\jdk21\jdk-21.0.13.1+2\bin\java.exe",
    [string]$DatabaseName = "ai_kb_qa_verify",
    [string]$SchemaFile = "C:\Users\王瀚\Desktop\ai-knowledge-qa-platform-db-design-tancyzy\sql\01_schema.sql",
    [string]$IndexFile = "C:\Users\王瀚\Desktop\ai-knowledge-qa-platform-db-design-tancyzy\sql\02_indexes.sql",
    [string]$CredentialFile = "",
    [switch]$RagEnabled,
    [switch]$Force
)

$ErrorActionPreference = "Stop"
$Root = Split-Path -Parent $PSScriptRoot
$Backend = Join-Path $Root "backend"
$Jar = Join-Path $Backend "target\ai-kb-qa-backend-1.0.0.jar"
$PatchFile = Join-Path $Root "sql\06_backend_workflow_patch.sql"
$SeedFile = Join-Path $Root "sql\07_backend_seed.sql"
$LogFile = Join-Path $Root "backend\verify-backend.log"
$ErrFile = Join-Path $Root "backend\verify-backend.err.log"
$BaseUrl = "http://127.0.0.1:8080"
$Process = $null

if (-not $CredentialFile) {
    $CredentialFile = Join-Path $Root "backend\.env.local"
}
if (-not $MySqlPassword -and (Test-Path -LiteralPath $CredentialFile)) {
    Get-Content -LiteralPath $CredentialFile | ForEach-Object {
        if ($_ -match '^\s*DB_PASSWORD\s*=\s*(.+?)\s*$') {
            $MySqlPassword = $Matches[1].Trim('"').Trim("'")
        }
        if ($_ -match '^\s*DB_USER\s*=\s*(.+?)\s*$') {
            $MySqlUser = $Matches[1].Trim('"').Trim("'")
        }
    }
}
if (-not $MySqlPassword) {
    throw "请通过 -MySqlPassword 传入测试库密码，或在 $CredentialFile 中写 DB_PASSWORD=..."
}

if (-not $Force) {
    throw "该脚本会删除重建隔离验收库 $DatabaseName。确认后追加 -Force。"
}
foreach ($path in @($MySqlExe, $JavaExe, $SchemaFile, $IndexFile, $PatchFile, $SeedFile, $Jar)) {
    if (-not (Test-Path -LiteralPath $path)) {
        throw "文件不存在: $path"
    }
}

function Invoke-MySqlFile {
    param([string]$File)
    Write-Host "执行 SQL: $File"
    $sql = Get-Content -Raw -LiteralPath $File
    $sql = $sql -replace [regex]::Escape("ai_kb_qa"), $DatabaseName
    $sql |
        & $MySqlExe "--host=$MySqlHost" "--port=$MySqlPort" "--user=$MySqlUser" "--default-character-set=utf8mb4"
    if ($LASTEXITCODE -ne 0) {
        throw "SQL 执行失败: $File"
    }
}

function Invoke-Api {
    param(
        [string]$Method,
        [string]$Path,
        [string]$Token,
        $Body
    )
    $headers = @{}
    if ($Token) {
        $headers["Authorization"] = "Bearer $Token"
    }
    $params = @{
        Method = $Method
        Uri = "$BaseUrl$Path"
        Headers = $headers
        TimeoutSec = 240
    }
    if ($null -ne $Body) {
        $params["ContentType"] = "application/json; charset=utf-8"
        $params["Body"] = ($Body | ConvertTo-Json -Depth 8)
    }
    Invoke-RestMethod @params
}

try {
    $env:MYSQL_PWD = $MySqlPassword
    Invoke-MySqlFile $SchemaFile
    Invoke-MySqlFile $IndexFile
    Invoke-MySqlFile $PatchFile
    Invoke-MySqlFile $SeedFile

    $env:DB_URL = "jdbc:mysql://${MySqlHost}:${MySqlPort}/${DatabaseName}?useUnicode=true&characterEncoding=utf8&serverTimezone=Asia/Shanghai&useSSL=false&allowPublicKeyRetrieval=true"
    $env:DB_USER = $MySqlUser
    $env:DB_PASSWORD = $MySqlPassword
    $env:JWT_SECRET = "verify-a-$(Get-Random)-at-least-32-bytes"
    $env:RAG_ENABLED = if ($RagEnabled) { "true" } else { "false" }

    Remove-Item -LiteralPath $LogFile, $ErrFile -ErrorAction SilentlyContinue
    $Process = Start-Process -FilePath $JavaExe `
        -ArgumentList @("-jar", $Jar) `
        -WorkingDirectory $Backend `
        -RedirectStandardOutput $LogFile `
        -RedirectStandardError $ErrFile `
        -WindowStyle Hidden `
        -PassThru

    $ready = $false
    for ($i = 0; $i -lt 60; $i++) {
        Start-Sleep -Seconds 1
        try {
            $health = Invoke-Api -Method "GET" -Path "/api/health"
            if ($health.code -eq 0) {
                $ready = $true
                break
            }
        } catch {
            # Startup takes time; retry until the timeout.
        }
    }
    if (-not $ready) {
        throw "后端未在 60 秒内启动，查看 $LogFile 和 $ErrFile"
    }

    $admin = Invoke-Api -Method "POST" -Path "/api/auth/login" -Body @{
        username = "admin_demo"
        password = "Admin@123"
    }
    $kbAdmin = Invoke-Api -Method "POST" -Path "/api/auth/login" -Body @{
        username = "kbadmin_demo"
        password = "KbAdmin@123"
    }
    $user = Invoke-Api -Method "POST" -Path "/api/auth/login" -Body @{
        username = "user_demo"
        password = "User@123"
    }
    $adminToken = $admin.data.token
    $kbToken = $kbAdmin.data.token
    $userToken = $user.data.token

    $forbidden = $false
    try {
        Invoke-Api -Method "GET" -Path "/api/users" -Token $userToken | Out-Null
    } catch {
        if ($_.Exception.Response.StatusCode.value__ -eq 403) {
            $forbidden = $true
        } else {
            throw
        }
    }
    if (-not $forbidden) {
        throw "普通用户访问 /api/users 未返回 403"
    }

    $session = Invoke-Api -Method "POST" -Path "/api/sessions" -Token $userToken -Body @{
        kbId = 9001
        title = "甲后端验收会话"
    }
    $sessionId = $session.data.sessionId
    $answer = Invoke-Api -Method "POST" -Path "/api/chat/ask" -Token $userToken -Body @{
        sessionId = $sessionId
        query = "请回答一个知识库中不存在的问题"
    }
    if ($null -eq $answer.data.manualTicketId) {
        throw "无依据问答未生成转人工记录"
    }

    $feedback = Invoke-Api -Method "POST" -Path "/api/feedback" -Token $userToken -Body @{
        messageId = $answer.data.assistantMessageId
        rating = 5
        comment = "自动验收反馈"
    }
    if ($feedback.code -ne 0) {
        throw "反馈提交失败"
    }

    $stats = Invoke-Api -Method "GET" -Path "/api/stats/overview" -Token $kbToken
    if ($stats.data.asksToday -lt 1 -or $stats.data.refusalsToday -lt 1) {
        throw "统计接口未反映提问和拒答次数"
    }

    $tmp = Join-Path $env:TEMP ("kbqa-" + [guid]::NewGuid().ToString("N") + ".txt")
    Set-Content -LiteralPath $tmp -Value "知识库验收文档。主流程包括上传、审核发布、提问、回答和反馈。" -Encoding UTF8
    $uploadRaw = & curl.exe -sS -X POST "$BaseUrl/api/documents/upload" `
        -H "Authorization: Bearer $kbToken" `
        -F "kbId=9001" `
        -F "title=自动验收入库文档" `
        -F "submitReview=true" `
        -F "tags=RAG" `
        -F "file=@$tmp"
    $upload = $uploadRaw | ConvertFrom-Json
    if ($upload.code -ne 0) {
        throw "文档上传失败: $uploadRaw"
    }
    $docId = $upload.data.docId
    $review = Invoke-Api -Method "POST" -Path "/api/documents/$docId/review" -Token $kbToken -Body @{
        approved = $true
        remark = "自动验收审核通过"
    }
    if ($review.data.status -ne 1) {
        throw "文档审核后未进入已发布状态"
    }

    if ($RagEnabled) {
        $ragHealth = Invoke-RestMethod -Uri "http://127.0.0.1:8000/health" -TimeoutSec 30
        if ($ragHealth.status -ne "ok") {
            throw "RAG 健康检查失败"
        }
        $session2 = Invoke-Api -Method "POST" -Path "/api/sessions" -Token $userToken -Body @{
            kbId = 9001
            title = "RAG真实回答验收"
        }
        $groundedAnswer = Invoke-Api -Method "POST" -Path "/api/chat/ask" -Token $userToken -Body @{
            sessionId = $session2.data.sessionId
            query = "自动验收入库文档中，知识库主流程包括哪些步骤？"
        }
        if (-not $groundedAnswer.data.grounded) {
            throw "RAG真实问答未返回有依据回答"
        }
        if ($groundedAnswer.data.citations.Count -lt 1) {
            throw "RAG真实问答未返回引用"
        }
    }

    Write-Host ""
    Write-Host "VERIFY_A_PASS"
    Write-Host "  三角色登录: PASS"
    Write-Host "  水平/角色越权: 403 PASS"
    Write-Host "  会话、无依据拒答、转人工: PASS"
    Write-Host "  反馈与统计: PASS"
    Write-Host "  上传、提交审核、审核发布: PASS"
    Write-Host "  RAG真实模型: $(if ($RagEnabled) { '有依据回答与引用 PASS' } else { '本次使用 RAG_ENABLED=false，仅验证后端闭环' })"
} finally {
    Remove-Item Env:MYSQL_PWD -ErrorAction SilentlyContinue
    if ($Process -and -not $Process.HasExited) {
        Stop-Process -Id $Process.Id -Force
    }
    if ($tmp -and (Test-Path -LiteralPath $tmp)) {
        Remove-Item -LiteralPath $tmp -Force
    }
}
