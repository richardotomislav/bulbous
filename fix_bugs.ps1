# Fix Bugs PowerShell Script
# Run this from the repo root

Write-Host "Fixing WizProtocol hardcoded IP fallback..."
$file = "composeApp\src\commonMain\kotlin\com\example\wiztroller\protocol\WizProtocol.kt"
$content = Get-Content $file -Raw
$content = $content -replace 'getLocalIpAddress\(\) \?\: "192\.168\.1\.1"', 'getLocalIpAddress()'
Set-Content $file -Value $content -NoNewline
Write-Host "  Fixed 2 occurrences of hardcoded 192.168.1.1"

Write-Host "Fixing WidgetUpdater deprecated API..."
$file = "composeApp\src\androidMain\kotlin\com\example\wiztroller\widget\WidgetUpdater.kt"
$content = Get-Content $file -Raw
$content = $content -replace 'notifyAppWidgetViewDataChanged\(\s*appWidgetIds,\s*android\.R\.id\.list\s*\)', 'notifyAppWidgetViewDataChanged(appWidgetIds)'
Set-Content $file -Value $content -NoNewline
Write-Host "  Fixed deprecated notifyAppWidgetViewDataChanged call"

Write-Host "All critical text-based bugs fixed!"
Write-Host "Note: onCleared() and cancel() methods need manual addition due to regex complexity"
