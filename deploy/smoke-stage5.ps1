$ErrorActionPreference = 'Stop'
if ([string]::IsNullOrWhiteSpace($env:DEMO_PASSWORD)) { throw 'DEMO_PASSWORD is required for smoke tests' }
$base = 'http://localhost:8080/api/v1'

function Api($method, $path, $body = $null, $headers = @{}) {
    $parameters = @{ Method = $method; Uri = "$base$path"; Headers = $headers; ContentType = 'application/json' }
    if ($null -ne $body) { $parameters.Body = ($body | ConvertTo-Json -Depth 30 -Compress) }
    Invoke-RestMethod @parameters
}

function StatusOf($method, $path, $body, $headers) {
    try {
        Api $method $path $body $headers | Out-Null
        return 200
    } catch {
        $status = [int]$_.Exception.Response.StatusCode
        $global:LASTEXITCODE = 0
        return $status
    }
}

$login = Api POST '/auth/login' @{ username = 'admin'; password = $env:DEMO_PASSWORD }
$headers = @{ Authorization = "Bearer $($login.data.accessToken)" }
$forms = (Api GET '/admin/forms' $null $headers).data
$selected = $null
$selectedVersion = $null
$amount = $null
foreach ($form in $forms) {
    foreach ($version in $form.versions) {
        if ($version.status -ne 'PUBLISHED') { continue }
        $candidate = $version.schema.fields | Where-Object stableKey -eq 'amount' | Select-Object -First 1
        if ($candidate) {
            $selected = $form
            $selectedVersion = $version
            $amount = $candidate
            break
        }
    }
    if ($selectedVersion) { break }
}
if (-not $selectedVersion) { throw 'No published form version containing amount was found' }

$suffix = [DateTimeOffset]::UtcNow.ToUnixTimeSeconds()
$brokenDsl = @{
    dslVersion = '1.0'; processKey = "BROKEN_$suffix"; name = 'Broken process'
    formVersionId = $selectedVersion.id
    nodes = @(
        @{ id = 'start1'; type = 'START'; name = 'Start 1'; position = @{ x = 20; y = 20 } },
        @{ id = 'start2'; type = 'START'; name = 'Start 2'; position = @{ x = 200; y = 20 } },
        @{ id = 'orphan'; type = 'ACTION'; name = 'Orphan action'; position = @{ x = 400; y = 20 } }
    )
    edges = @(
        @{ id = 'dangling'; sourceNodeId = 'start1'; targetNodeId = 'missing'; defaultBranch = $false }
    )
}
$broken = (Api POST '/admin/processes' @{
    code = $brokenDsl.processKey; name = $brokenDsl.name; description = 'stage5 smoke'
    dsl = $brokenDsl
} $headers).data
$brokenReport = (Api GET "/admin/processes/$($broken.id)/validation" $null $headers).data
$brokenPublishStatus = StatusOf POST "/admin/processes/$($broken.id)/publish" @{ confirmWarnings = $true } $headers
$exportedReport = Invoke-RestMethod -Method GET -Uri "$base/admin/processes/$($broken.id)/validation/export" -Headers $headers

$minimum = if ($null -ne $amount.min) { [decimal]$amount.min } else { 0 }
$warningDsl = @{
    dslVersion = '1.0'; processKey = "WARNING_$suffix"; name = 'Warning confirmation'
    formVersionId = $selectedVersion.id
    nodes = @(
        @{ id = 'start'; type = 'START'; name = 'Start'; position = @{ x = 20; y = 100 } },
        @{ id = 'gateway'; type = 'CONDITION'; name = 'Condition'; position = @{ x = 220; y = 100 } },
        @{ id = 'approvalA'; type = 'APPROVAL'; name = 'Approval A'; position = @{ x = 450; y = 20 };
           assigneeRule = @{ type = 'SPECIFIED_ROLE'; value = 'COUNSELOR' } },
        @{ id = 'approvalB'; type = 'APPROVAL'; name = 'Approval B'; position = @{ x = 450; y = 200 };
           assigneeRule = @{ type = 'SPECIFIED_ROLE'; value = 'COUNSELOR' } },
        @{ id = 'end'; type = 'END'; name = 'End'; position = @{ x = 700; y = 100 } }
    )
    edges = @(
        @{ id = 'e1'; sourceNodeId = 'start'; targetNodeId = 'gateway'; defaultBranch = $false },
        @{ id = 'e2'; sourceNodeId = 'gateway'; targetNodeId = 'approvalA'; defaultBranch = $false;
           condition = @{ fieldKey = 'amount'; operator = 'gte'; value = $minimum } },
        @{ id = 'e3'; sourceNodeId = 'gateway'; targetNodeId = 'approvalB'; defaultBranch = $true },
        @{ id = 'e4'; sourceNodeId = 'approvalA'; targetNodeId = 'end'; defaultBranch = $false },
        @{ id = 'e5'; sourceNodeId = 'approvalB'; targetNodeId = 'end'; defaultBranch = $false }
    )
}
$warning = (Api POST '/admin/processes' @{
    code = $warningDsl.processKey; name = $warningDsl.name; description = 'stage5 warning confirmation'
    dsl = $warningDsl
} $headers).data
$warningReport = (Api GET "/admin/processes/$($warning.id)/validation" $null $headers).data
$unconfirmedStatus = StatusOf POST "/admin/processes/$($warning.id)/publish" @{ confirmWarnings = $false } $headers
$published = (Api POST "/admin/processes/$($warning.id)/publish" @{ confirmWarnings = $true } $headers).data
$immutableStatus = StatusOf PUT "/admin/processes/$($warning.id)" @{
    name = $warningDsl.name; description = 'must fail'; dsl = $warningDsl
} $headers

[ordered]@{
    brokenIssueCount = $brokenReport.issues.Count
    brokenCodes = @($brokenReport.issues.code)
    reportExportIssueCount = $exportedReport.issues.Count
    errorPublicationStatus = $brokenPublishStatus
    warningErrorCount = $warningReport.errorCount
    warningCount = $warningReport.warningCount
    unconfirmedWarningStatus = $unconfirmedStatus
    publishedStatus = $published.status
    publishedUpdateStatus = $immutableStatus
} | ConvertTo-Json -Depth 10
