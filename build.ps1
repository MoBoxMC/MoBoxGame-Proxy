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

$entries = & jar tf $output
if ($LASTEXITCODE -ne 0) {
    throw "无法检查插件 JAR 内容：$output"
}
if ($entries -notcontains 'plugin.yml') {
    throw 'Proxy JAR 缺少 plugin.yml'
}
if ($entries -notcontains 'org/moboxmc/MoBoxGame/Proxy/MoBoxGameProxy.class') {
    throw 'Proxy JAR 缺少主类'
}
if ($entries -notcontains 'com/mysql/cj/jdbc/Driver.class') {
    throw 'Proxy JAR 缺少内置 MySQL 驱动'
}
$sharedLibEntries = @($entries | Where-Object { $_ -like 'org/moboxmc/MoBoxGame/Lib/*' })
if ($sharedLibEntries.Count -gt 0) {
    throw "Proxy JAR 不应包含共享 Lib 类：$($sharedLibEntries[0])"
}
$snakeYamlEntries = @($entries | Where-Object { $_ -like 'org/yaml/snakeyaml/*' })
if ($snakeYamlEntries.Count -gt 0) {
    throw "Proxy JAR 不应包含 SnakeYAML 类：$($snakeYamlEntries[0])"
}
Write-Host "构建完成：$output"
