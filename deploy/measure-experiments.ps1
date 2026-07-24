param([string]$BaseUrl = 'http://localhost:8080', [int]$Requests = 10, [string]$Output = 'docs/experiments/performance-results.csv')
$ErrorActionPreference = 'Stop'
$rows = [System.Collections.Generic.List[object]]::new()
for ($i = 1; $i -le $Requests; $i++) {
  $sw = [Diagnostics.Stopwatch]::StartNew()
  try {
    $response = Invoke-WebRequest -Uri ($BaseUrl.TrimEnd('/') + '/api/v1/health') -Method Get -UseBasicParsing
    $sw.Stop()
    $rows.Add([pscustomobject]@{ scenario='health'; iteration=$i; status=[int]$response.StatusCode; elapsedMs=$sw.Elapsed.TotalMilliseconds; error='' })
  } catch {
    $sw.Stop()
    $rows.Add([pscustomobject]@{ scenario='health'; iteration=$i; status=0; elapsedMs=$sw.Elapsed.TotalMilliseconds; error=$_.Exception.GetType().Name })
  }
}
$dir = Split-Path -Parent $Output
if ($dir -and !(Test-Path -LiteralPath $dir)) { New-Item -ItemType Directory -Path $dir | Out-Null }
$rows | Export-Csv -LiteralPath $Output -NoTypeInformation
Write-Host "Recorded $($rows.Count) real requests to $Output. No synthetic metrics are generated."
