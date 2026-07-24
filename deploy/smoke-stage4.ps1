param(
    [string]$BaseUrl = 'http://localhost:8080/api/v1'
)

$ErrorActionPreference = 'Stop'
if ([string]::IsNullOrWhiteSpace($env:DEMO_PASSWORD)) { throw 'DEMO_PASSWORD is required for smoke tests' }

for ($attempt = 0; $attempt -lt 30; $attempt++) {
    try {
        $health = (Invoke-RestMethod "$BaseUrl/health").data.status
        if ($health -eq 'UP') { break }
    } catch {
        Start-Sleep -Seconds 2
    }
}
if ($health -ne 'UP') { throw 'Backend is unavailable' }

$admin = (Invoke-RestMethod -Method POST -Uri "$BaseUrl/auth/login" -ContentType 'application/json' `
    -Body (ConvertTo-Json @{ username = 'admin'; password = $env:DEMO_PASSWORD })).data
$headers = @{ Authorization = "Bearer $($admin.accessToken)" }
$forms = (Invoke-RestMethod -Uri "$BaseUrl/admin/forms" -Headers $headers).data
$form = $forms | Select-Object -First 1
$published = $form.versions | Where-Object { $_.status -eq 'PUBLISHED' } |
    Sort-Object versionNo -Descending | Select-Object -First 1
$formVersionId = [long]$published.id
$stamp = [DateTimeOffset]::UtcNow.ToUnixTimeSeconds()
$code = "PROCESS_$stamp"

function New-Node($id, $type, $name, $x, $y, $rule) {
    $node = [ordered]@{
        id = $id
        type = $type
        name = $name
        position = @{ x = $x; y = $y }
        display = @{ color = '#409EFF'; description = $name }
    }
    if ($rule) { $node.assigneeRule = $rule }
    return $node
}

$leaderRule = @{ type = 'APPLICANT_DEPARTMENT_LEADER'; value = $null }
$nodes = @(
    (New-Node 'start' 'START' 'Start' 50 250 $null),
    (New-Node 'condition' 'CONDITION' 'Amount condition' 250 250 $null),
    (New-Node 'approval_high' 'APPROVAL' 'Leader approval' 500 100 $leaderRule),
    (New-Node 'action_handle' 'ACTION' 'Manual action' 720 100 $leaderRule),
    (New-Node 'cc_notice' 'CC' 'CC' 940 100 @{ type = 'SPECIFIED_ROLE'; value = 'COUNSELOR' }),
    (New-Node 'approval_low' 'APPROVAL' 'Counselor approval' 500 400 @{ type = 'SPECIFIED_ROLE'; value = 'COUNSELOR' }),
    (New-Node 'end' 'END' 'End' 1200 250 $null)
)
$edges = @(
    @{ id = 'e1'; sourceNodeId = 'start'; targetNodeId = 'condition'; label = '' },
    @{ id = 'e2'; sourceNodeId = 'condition'; targetNodeId = 'approval_high'; label = 'High'; condition = @{ fieldKey = 'amount'; operator = 'gte'; value = 5 } },
    @{ id = 'e3'; sourceNodeId = 'condition'; targetNodeId = 'approval_low'; label = 'Low'; condition = @{ fieldKey = 'amount'; operator = 'lt'; value = 5 } },
    @{ id = 'e4'; sourceNodeId = 'approval_high'; targetNodeId = 'action_handle'; label = '' },
    @{ id = 'e5'; sourceNodeId = 'action_handle'; targetNodeId = 'cc_notice'; label = '' },
    @{ id = 'e6'; sourceNodeId = 'cc_notice'; targetNodeId = 'end'; label = '' },
    @{ id = 'e7'; sourceNodeId = 'approval_low'; targetNodeId = 'end'; label = '' }
)
$dsl = [ordered]@{
    dslVersion = '1.0'
    processKey = $code
    name = 'Stage 4 Process'
    formVersionId = $formVersionId
    nodes = $nodes
    edges = $edges
}

$createBody = @{
    code = $code
    name = 'Stage 4 Process'
    description = 'DAG acceptance'
    dsl = $dsl
} | ConvertTo-Json -Depth 30
$created = (Invoke-RestMethod -Method POST -Uri "$BaseUrl/admin/processes" -Headers $headers `
    -ContentType 'application/json' -Body $createBody).data
$preview = (Invoke-RestMethod -Method POST -Uri "$BaseUrl/admin/processes/preview" -Headers $headers `
    -ContentType 'application/json' -Body ($dsl | ConvertTo-Json -Depth 30)).data

$dsl.nodes[2].position.x = 555
$dsl.nodes[2].name = 'Leader approval updated'
$updateBody = @{
    name = 'Stage 4 Process'
    description = 'updated'
    dsl = $dsl
} | ConvertTo-Json -Depth 30
Invoke-RestMethod -Method PUT -Uri "$BaseUrl/admin/processes/$($created.id)" -Headers $headers `
    -ContentType 'application/json' -Body $updateBody | Out-Null
$restored = (Invoke-RestMethod -Uri "$BaseUrl/admin/processes/$($created.id)" -Headers $headers).data
$exported = Invoke-RestMethod -Uri "$BaseUrl/admin/processes/$($created.id)/export" -Headers $headers

$copyCode = "${code}_COPY"
$copied = (Invoke-RestMethod -Method POST -Uri "$BaseUrl/admin/processes/$($created.id)/copy" `
    -Headers $headers -ContentType 'application/json' `
    -Body (@{ code = $copyCode; name = 'Copied Process'; description = 'copy' } | ConvertTo-Json)).data

$importDsl = $dsl | ConvertTo-Json -Depth 30 | ConvertFrom-Json
$importDsl.processKey = "${code}_IMPORT"
$importDsl.name = 'Imported Process'
$importBody = @{
    code = $importDsl.processKey
    name = $importDsl.name
    description = 'import'
    dsl = $importDsl
} | ConvertTo-Json -Depth 30
$imported = (Invoke-RestMethod -Method POST -Uri "$BaseUrl/admin/processes/import" -Headers $headers `
    -ContentType 'application/json' -Body $importBody).data

function Get-PostStatus($uri, $body) {
    try {
        Invoke-WebRequest -Method POST -Uri $uri -Headers $headers -ContentType 'application/json' `
            -Body $body | Out-Null
        return 200
    } catch {
        return [int]$_.Exception.Response.StatusCode
    }
}

$unknown = $dsl | ConvertTo-Json -Depth 30 | ConvertFrom-Json
$unknown.edges[1].condition.fieldKey = 'missing_field'
$unknownStatus = Get-PostStatus "$BaseUrl/admin/processes/preview" ($unknown | ConvertTo-Json -Depth 30)

$incompatible = $dsl | ConvertTo-Json -Depth 30 | ConvertFrom-Json
$incompatible.edges[1].condition.fieldKey = 'title'
$incompatible.edges[1].condition.operator = 'gt'
$incompatible.edges[1].condition.value = 'X'
$incompatibleStatus = Get-PostStatus "$BaseUrl/admin/processes/preview" ($incompatible | ConvertTo-Json -Depth 30)

$unknownProperty = $dsl | ConvertTo-Json -Depth 30 | ConvertFrom-Json
$unknownProperty.edges[1].condition | Add-Member -NotePropertyName expression -NotePropertyValue 'not-allowed'
$unknownPropertyStatus = Get-PostStatus "$BaseUrl/admin/processes/preview" `
    ($unknownProperty | ConvertTo-Json -Depth 30)

$references = (Invoke-RestMethod -Uri "$BaseUrl/admin/forms/$($form.id)/fields/amount/references" `
    -Headers $headers).data
$revision = (Invoke-RestMethod -Method POST -Uri "$BaseUrl/admin/forms/$($form.id)/revisions" `
    -Headers $headers).data
$draft = $revision.versions | Where-Object { $_.status -eq 'DRAFT' } | Select-Object -First 1
$draft.schema.fields = @($draft.schema.fields | Where-Object { $_.stableKey -ne 'amount' })
$removeBody = @{
    name = $revision.name
    description = $revision.description
    schema = $draft.schema
} | ConvertTo-Json -Depth 30
try {
    Invoke-WebRequest -Method PUT -Uri "$BaseUrl/admin/forms/$($form.id)/draft" -Headers $headers `
        -ContentType 'application/json' -Body $removeBody | Out-Null
    $removeStatus = 200
} catch {
    $removeStatus = [int]$_.Exception.Response.StatusCode
}

[ordered]@{
    health = $health
    createdId = $created.id
    allSixNodeTypes = (($created.dsl.nodes.type | Sort-Object -Unique).Count -eq 6)
    previewTopologicalNodeCount = $preview.validation.topologicalOrder.Count
    restoredCoordinate = ($restored.dsl.nodes | Where-Object { $_.id -eq 'approval_high' }).position.x
    restoredEdgeCount = $restored.dsl.edges.Count
    exportRoundTripKey = $exported.processKey
    copyCreated = ($copied.code -eq $copyCode)
    importCreated = ($imported.code -eq $importDsl.processKey)
    unknownFieldStatus = $unknownStatus
    incompatibleOperatorStatus = $incompatibleStatus
    unknownPropertyStatus = $unknownPropertyStatus
    formFieldReferenceCount = $references.Count
    referencedFieldRemovalStatus = $removeStatus
} | ConvertTo-Json
