param(
    [string]$BaseUrl = 'http://127.0.0.1:8080/api',
    [string]$SourceBaseUrl = 'http://127.0.0.1:5173/knowledge'
)

$ErrorActionPreference = 'Stop'
Set-StrictMode -Version Latest

$repositoryRoot = [System.IO.Path]::GetFullPath(
    (Join-Path $PSScriptRoot '..')
)
$documentRoot = Join-Path $repositoryRoot 'frontend/public/knowledge'

function ConvertFrom-Utf8Base64 {
    param([Parameter(Mandatory = $true)][string]$Value)

    return [Text.Encoding]::UTF8.GetString(
        [Convert]::FromBase64String($Value)
    )
}

function Invoke-KnowledgeApi {
    param(
        [Parameter(Mandatory = $true)][string]$Method,
        [Parameter(Mandatory = $true)][string]$Path,
        [string]$Token,
        [object]$Body
    )

    Add-Type -AssemblyName System.Net.Http
    $client = [Net.Http.HttpClient]::new()
    $client.Timeout = [TimeSpan]::FromSeconds(180)
    $request = [Net.Http.HttpRequestMessage]::new(
        [Net.Http.HttpMethod]::new($Method.ToUpperInvariant()),
        "$BaseUrl$Path"
    )
    if (-not [string]::IsNullOrWhiteSpace($Token)) {
        $request.Headers.Authorization =
            [Net.Http.Headers.AuthenticationHeaderValue]::new('Bearer', $Token)
    }
    if ($null -ne $Body) {
        $json = $Body | ConvertTo-Json -Depth 8 -Compress
        $request.Content = [Net.Http.StringContent]::new(
            $json,
            [Text.Encoding]::UTF8,
            'application/json'
        )
    }
    try {
        $response = $client.SendAsync($request).GetAwaiter().GetResult()
        $bytes = $response.Content.ReadAsByteArrayAsync().GetAwaiter().GetResult()
        $raw = [Text.Encoding]::UTF8.GetString($bytes)
        if (-not $response.IsSuccessStatusCode) {
            throw "$Method $Path returned HTTP $([int]$response.StatusCode): $raw"
        }
        if ([string]::IsNullOrWhiteSpace($raw)) {
            return $null
        }
        return $raw | ConvertFrom-Json
    }
    finally {
        $request.Dispose()
        $client.Dispose()
    }
}

function Get-DemoToken {
    $response = Invoke-KnowledgeApi -Method Post -Path '/auth/login' -Body @{
        principalType = 'ADMIN'
        username = 'demo'
        password = 'LocalDemo123!' # Stable local demo credential only.
    }
    return [string]$response.accessToken
}

function Add-KnowledgeDocument {
    param(
        [Parameter(Mandatory = $true)][string]$Token,
        [Parameter(Mandatory = $true)][long]$KnowledgeBaseId,
        [Parameter(Mandatory = $true)][string]$FileName
    )

    Add-Type -AssemblyName System.Net.Http
    $client = [Net.Http.HttpClient]::new()
    $client.Timeout = [TimeSpan]::FromSeconds(180)
    $client.DefaultRequestHeaders.Authorization =
        [Net.Http.Headers.AuthenticationHeaderValue]::new('Bearer', $Token)
    $multipart = [Net.Http.MultipartFormDataContent]::new()
    $filePath = Join-Path $documentRoot $FileName
    $bytes = [IO.File]::ReadAllBytes($filePath)
    $fileContent = [Net.Http.ByteArrayContent]::new($bytes)
    $fileContent.Headers.ContentType =
        [Net.Http.Headers.MediaTypeHeaderValue]::new('text/markdown')
    $multipart.Add($fileContent, 'file', $FileName)
    $sourceUrl = "$($SourceBaseUrl.TrimEnd('/'))/$FileName"
    $multipart.Add([Net.Http.StringContent]::new($sourceUrl), 'sourceUrl')
    try {
        $response = $client.PostAsync(
            "$BaseUrl/admin/knowledge-bases/$KnowledgeBaseId/documents",
            $multipart
        ).GetAwaiter().GetResult()
        $raw = $response.Content.ReadAsStringAsync().GetAwaiter().GetResult()
        if (-not $response.IsSuccessStatusCode) {
            throw "Upload $FileName returned HTTP $([int]$response.StatusCode): $raw"
        }
        return $raw | ConvertFrom-Json
    }
    finally {
        $multipart.Dispose()
        $client.Dispose()
    }
}

function Wait-KnowledgeTask {
    param(
        [Parameter(Mandatory = $true)][string]$Token,
        [Parameter(Mandatory = $true)][string]$TaskId
    )

    $deadline = [DateTime]::UtcNow.AddMinutes(5)
    do {
        $task = (
            Invoke-KnowledgeApi `
                -Method Get `
                -Path "/admin/knowledge-bases/tasks/$TaskId" `
                -Token $Token
        ).data
        if ([string]$task.status -eq 'SUCCEEDED') {
            return $task
        }
        if ([string]$task.status -eq 'FAILED') {
            throw "Knowledge task $TaskId failed: $($task.errorCode) $($task.errorMessage)"
        }
        Start-Sleep -Milliseconds 750
    } while ([DateTime]::UtcNow -lt $deadline)
    throw "Knowledge task $TaskId did not finish within five minutes"
}

$catalog = @(
    @{
        Name = ConvertFrom-Utf8Base64 '5bmz5Y+w5YWs5YWx5biu5Yqp'
        Description = ConvertFrom-Utf8Base64 '5bmz5Y+w5Y2P6K6u5ryU56S656i/44CB6ZqQ56eB6K+05piO5ZKMIEFnZW50L+efpeivhuW6k+W4uOingemXrumimA=='
        Visibility = 'AUTHENTICATED'
        Files = @(
            'platform-user-agreement-demo.md',
            'privacy-personal-information-demo.md',
            'knowledge-and-agent-faq.md'
        )
    },
    @{
        Name = ConvertFrom-Utf8Base64 '5rGC6IGM6ICF5biu5Yqp5Lit5b+D'
        Description = ConvertFrom-Utf8Base64 '5rGC6IGM6ICF6LWE5paZ44CB566A5Y6G44CB5oqV6YCS5LiO6Z2i6K+V5pON5L2c5omL5YaM'
        Visibility = 'APPLICANT'
        Files = @(
            'applicant-quickstart.md',
            'resume-writing-guide.md',
            'application-and-interview-guide.md'
        )
    },
    @{
        Name = ConvertFrom-Utf8Base64 '5LyB5Lia5oub6IGY6KeE6IyD'
        Description = ConvertFrom-Utf8Base64 '5LyB5Lia5YWl6am744CB6IGM5L2N5Y+R5biD44CB5YWs5bmz5oub6IGY5ZKM5oub6IGY6aOO5o6n6KeE6IyD'
        Visibility = 'ENTERPRISE'
        Files = @(
            'enterprise-onboarding.md',
            'job-posting-rules.md',
            'fair-recruiting-and-interviewer-code.md',
            'recruitment-risk-control.md'
        )
    },
    @{
        Name = ConvertFrom-Utf8Base64 '5bmz5Y+w6L+Q6JCl5omL5YaM'
        Description = ConvertFrom-Utf8Base64 '5LuF566h55CG5ZGY5Y+v5qOA57Si55qE5a6h5qC444CB5aSE572u44CB5a6h6K6h5LiO55+l6K+G5bqT566h55CG5omL5YaM'
        Visibility = 'ADMIN'
        Files = @('admin-review-and-enforcement.md')
    }
)

$token = Get-DemoToken
$existingBases = @(
    (Invoke-KnowledgeApi `
        -Method Get `
        -Path '/admin/knowledge-bases' `
        -Token $token).data
)
$createdCount = 0
$uploadedCount = 0
$skippedCount = 0

foreach ($definition in $catalog) {
    $matches = @(
        $existingBases |
            Where-Object { [string]$_.name -eq [string]$definition.Name }
    )
    if ($matches.Count -gt 1) {
        throw "More than one knowledge base is named $($definition.Name)"
    }
    if ($matches.Count -eq 0) {
        $knowledgeBase = (
            Invoke-KnowledgeApi `
                -Method Post `
                -Path '/admin/knowledge-bases' `
                -Token $token `
                -Body @{
                    name = $definition.Name
                    description = $definition.Description
                    visibility = $definition.Visibility
                }
        ).data
        $createdCount++
    }
    else {
        $knowledgeBase = $matches[0]
        if ([string]$knowledgeBase.visibility -ne [string]$definition.Visibility) {
            throw "Knowledge base $($definition.Name) exists with visibility $($knowledgeBase.visibility)"
        }
    }

    $detail = (
        Invoke-KnowledgeApi `
            -Method Get `
            -Path "/admin/knowledge-bases/$($knowledgeBase.id)" `
            -Token $token
    ).data
    foreach ($fileName in $definition.Files) {
        $existingDocument = @(
            $detail.documents |
                Where-Object { [string]$_.name -eq [string]$fileName }
        )
        if ($existingDocument.Count -gt 0) {
            Write-Output "KNOWLEDGE_DOCUMENT_SKIPPED=$fileName"
            $skippedCount++
            continue
        }
        $upload = Add-KnowledgeDocument `
            -Token $token `
            -KnowledgeBaseId ([long]$knowledgeBase.id) `
            -FileName $fileName
        $task = Wait-KnowledgeTask `
            -Token $token `
            -TaskId ([string]$upload.data.id)
        Write-Output "KNOWLEDGE_DOCUMENT_INDEXED=$fileName"
        Write-Output "KNOWLEDGE_TASK_ID=$($task.id)"
        $uploadedCount++
    }
    Write-Output "KNOWLEDGE_BASE=$($knowledgeBase.id):$($definition.Name):$($definition.Visibility)"
}

$publicBase = @(
    (Invoke-KnowledgeApi `
        -Method Get `
        -Path '/admin/knowledge-bases' `
        -Token $token).data |
        Where-Object {
            [string]$_.name -eq (
                ConvertFrom-Utf8Base64 '5bmz5Y+w5YWs5YWx5biu5Yqp'
            )
        }
)[0]
$query = (
    Invoke-KnowledgeApi `
        -Method Post `
        -Path '/knowledge/query' `
        -Token $token `
        -Body @{
            query = ConvertFrom-Utf8Base64 'TmFOYSDnmoTnn6Xor4blupPlm57nrZTlpoLkvZXnlJ/miJDvvIzlvJXnlKjnvJblj7fku6Pooajku4DkuYjvvJ8='
            knowledgeBaseIds = @([long]$publicBase.id)
            topK = 5
        }
).data
if (@($query.citations).Count -lt 1) {
    throw 'Knowledge query smoke test did not return a citation'
}

Write-Output "KNOWLEDGE_BASES_CREATED=$createdCount"
Write-Output "KNOWLEDGE_DOCUMENTS_INDEXED=$uploadedCount"
Write-Output "KNOWLEDGE_DOCUMENTS_SKIPPED=$skippedCount"
Write-Output "KNOWLEDGE_QUERY_CITATIONS=$(@($query.citations).Count)"
Write-Output 'KNOWLEDGE_SEED=PASS'
