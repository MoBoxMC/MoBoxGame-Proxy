$ErrorActionPreference = 'Stop'

$root = Split-Path -Parent $MyInvocation.MyCommand.Path
$workspace = Split-Path -Parent $root
$localRepo = Join-Path $workspace '.m2repo'
$mvnw = Join-Path $root 'mvnw.cmd'

if (-not (Test-Path $localRepo)) {
    throw '未找到工作区 Maven 仓库：..\.m2repo'
}

$repoArg = '-Dmaven.repo.local=' + ($localRepo -replace '\\','/')
& $mvnw -B $repoArg clean verify
if ($LASTEXITCODE -ne 0) {
    throw 'MoBoxGame-Proxy 构建失败。'
}

$output = Join-Path $root 'target\MoBoxGame-Proxy-0.1.0-SNAPSHOT.jar'
if (-not (Test-Path $output)) {
    throw "构建完成但未找到输出文件：$output"
}
Write-Host "构建完成：$output"
