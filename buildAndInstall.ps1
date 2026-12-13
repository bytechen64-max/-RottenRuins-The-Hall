# 构建 Rotten Ruins 的 Minecraft 1.21.1 / NeoForge 版本，默认联网解析依赖。
# -NoInstall 仅构建。-Offline 使用已有 Gradle 缓存，-LocalMods 使用 libs/ 下的固定版本模组。
# -ModsDir 可指定单独的 NeoForge 实例目录。
param(
    [string]$ModsDir = "",
    [switch]$NoInstall,
    [switch]$LocalMods,
    [switch]$Clean,
    [switch]$Offline
)

$ErrorActionPreference = 'Stop'
$root = Split-Path -Parent $MyInvocation.MyCommand.Path
Push-Location $root
try {
    $gradlew = Join-Path $root 'gradlew.bat'
    if (-not (Test-Path $gradlew)) { throw "找不到 gradlew.bat：$gradlew" }

    $args = @('build', '--console=plain')
    if ($Offline)   { $args += '--offline' }
    if ($LocalMods) { $args += '-PrrLocalMods' }

    if ($Clean) {
        Write-Host '[1/4] clean ...' -ForegroundColor Cyan
        & $gradlew 'clean' '--console=plain' @(if ($Offline) { '--offline' })
        if ($LASTEXITCODE -ne 0) { throw "clean 失败（exit $LASTEXITCODE）" }
    }

    Write-Host "[2/4] $($gradlew) $($args -join ' ')" -ForegroundColor Cyan
    & $gradlew @args
    if ($LASTEXITCODE -ne 0) {
        throw "gradle build 失败（exit $LASTEXITCODE）"
    }

    # ── 产物筛选：只要发布 jar ──────────────────────────────────────
    $libs = Join-Path $root 'build\libs'
    if (-not (Test-Path $libs)) { throw "没有 build/libs，构建可能被跳过：$libs" }

    $candidates = Get-ChildItem $libs -Filter '*.jar' | Where-Object {
        $_.Name -notmatch '-(sources|dev|slim|api)\.jar$' -and
        $_.Name -notmatch '-(sources|dev|slim)-'
    } | Where-Object { $_.Name -like 'rotten_ruins-1.21.1-neoforge-*' }

    if (-not $candidates) { throw "build/libs 下没找到 rotten_ruins-1.21.1-neoforge-*.jar（只有：$((Get-ChildItem $libs -Filter *.jar | ForEach-Object Name) -join ', ')）" }

    $jar = $candidates | Sort-Object LastWriteTime -Descending | Select-Object -First 1
    Write-Host "[3/4] 产物：$($jar.FullName)  ($([math]::Round($jar.Length/1MB,2)) MB)" -ForegroundColor Green

    if ($NoInstall) {
        Write-Host '[4/4] 跳过安装（-NoInstall）' -ForegroundColor Gray
        return
    }

    if (-not $ModsDir) {
        $ModsDir = Join-Path $env:APPDATA '.minecraft\mods'
    }
    if (-not (Test-Path $ModsDir)) { New-Item -ItemType Directory -Force -Path $ModsDir | Out-Null }

    # 先删旧的同名前缀产物，避免多个版本同时被加载
    Get-ChildItem $ModsDir -Filter 'rotten_ruins-1.21.1-neoforge-*.jar' | ForEach-Object {
        Write-Host "  移除旧版本: $($_.Name)" -ForegroundColor DarkGray
        Remove-Item $_.FullName -Force
    }
    Copy-Item $jar.FullName -Destination $ModsDir -Force
    Write-Host "[4/4] 已安装到 $ModsDir" -ForegroundColor Green
    Write-Host '请用 NeoForge 21.1.x (Minecraft 1.21.1) 启动；请在该实例中安装 Curios。GeckoLib 与 Cloth Config 已随包提供。' -ForegroundColor Green
}
finally {
    Pop-Location
}
