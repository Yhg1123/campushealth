# 将最新代码推送到 GitHub 的 cj 分支
# 用法：powershell -ExecutionPolicy Bypass -File tools\push-github.ps1
# 前提：本机公钥已添加到 GitHub 账号（Settings → SSH and GPG keys）

param(
  [string]$Branch = "cj",
  [string]$SourceBranch = "dev"
)

$ErrorActionPreference = "Stop"
$root = Split-Path -Parent $PSScriptRoot
$git = "F:\Git\cmd\git.exe"
$key = Join-Path $env:USERPROFILE ".ssh\id_ed25519_campushealth"
$remote = "origin-ssh"

if (-not (Test-Path $key)) { throw "缺少 SSH 私钥：$key" }
$env:GIT_SSH_COMMAND = "ssh -i `"$key`" -o StrictHostKeyChecking=accept-new -p 443"
$env:GIT_TERMINAL_PROMPT = "0"

function Invoke-Git { & $git -C $root @args }

$dirty = (Invoke-Git status --porcelain)
if ($dirty) { throw "工作区有未提交改动，请先提交再推送：`n$dirty" }

Write-Host "==> 同步远端分支列表" -ForegroundColor Cyan
Invoke-Git fetch $remote --prune

Write-Host "==> 合并 $SourceBranch 到 $Branch" -ForegroundColor Cyan
Invoke-Git checkout $Branch
if (Invoke-Git rev-parse --verify --quiet "refs/remotes/$remote/$Branch") {
  Invoke-Git merge --no-edit "$remote/$Branch"
}
Invoke-Git merge --no-ff --no-edit $SourceBranch

Write-Host "==> 推送 $Branch" -ForegroundColor Cyan
Invoke-Git push -u $remote "${Branch}:${Branch}"

Invoke-Git checkout $SourceBranch
Write-Host "==> 推送完成：$Branch" -ForegroundColor Green
