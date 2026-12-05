param([int]$Port = 8766, [string]$LootFile = "", [switch]$NoOpen)
$workbenchArgs = @("$PSScriptRoot/loot-workbench/server.py", "--port", $Port)
if ($LootFile) { $workbenchArgs += @("--loot-file", $LootFile) }
if ($NoOpen) { $workbenchArgs += "--no-open" }
python @workbenchArgs
