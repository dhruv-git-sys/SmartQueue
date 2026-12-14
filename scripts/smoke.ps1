$ErrorActionPreference = 'Stop'
# PowerShell 7 may not auto-load HttpClient in a fresh session.
Add-Type -AssemblyName System.Net.Http
$baseUrl = if ($env:SMARTQUEUE_BASE_URL) { $env:SMARTQUEUE_BASE_URL.TrimEnd('/') } else { 'http://localhost:8080' }

function Get-ProjectSetting([string]$Name, [string]$Fallback) {
    $value = [Environment]::GetEnvironmentVariable($Name)
    $envFile = Join-Path $PSScriptRoot '..\.env'
    if (-not $value -and (Test-Path $envFile)) {
        $line = Get-Content $envFile | Where-Object { $_ -match "^\s*$Name\s*=" } | Select-Object -First 1
        if ($line) {
            $value = ($line -replace "^\s*$Name\s*=", '').Trim()
            if ($value.Length -ge 2 -and (($value[0] -eq '"' -and $value[-1] -eq '"') -or ($value[0] -eq "'" -and $value[-1] -eq "'"))) { $value = $value.Substring(1, $value.Length - 2) }
        }
    }
    if (-not $value) { return $Fallback }
    return $value
}

$secret = Get-ProjectSetting 'JWT_SECRET' 'development-secret-key-change-this-to-32-bytes-minimum'
$issuer = Get-ProjectSetting 'JWT_ISSUER' 'smartqueue'
$audience = Get-ProjectSetting 'JWT_AUDIENCE' 'smartqueue-api'

function New-Token([string]$Role, [string]$Subject) {
    $oldSecret = $env:JWT_SECRET
    $oldIssuer = $env:JWT_ISSUER
    $oldAudience = $env:JWT_AUDIENCE
    try {
        $env:JWT_SECRET = $secret
        $env:JWT_ISSUER = $issuer
        $env:JWT_AUDIENCE = $audience
        $token = & node (Join-Path $PSScriptRoot 'dev-token.mjs') --role $Role --subject $Subject
        if ($LASTEXITCODE -ne 0 -or -not $token) { throw 'Token generation failed.' }
        return ($token | Select-Object -Last 1).Trim()
    }
    finally {
        $env:JWT_SECRET = $oldSecret
        $env:JWT_ISSUER = $oldIssuer
        $env:JWT_AUDIENCE = $oldAudience
    }
}

function Invoke-Api([string]$Path, [string]$Method = 'GET', [string]$Token = '', [object]$Body = $null) {
    $request = [System.Net.Http.HttpRequestMessage]::new([System.Net.Http.HttpMethod]::new($Method), "$baseUrl$Path")
    if ($Token) { $request.Headers.Authorization = [System.Net.Http.Headers.AuthenticationHeaderValue]::new('Bearer', $Token) }
    if ($null -ne $Body) { $request.Content = [System.Net.Http.StringContent]::new(($Body | ConvertTo-Json -Compress), [System.Text.Encoding]::UTF8, 'application/json') }
    $response = $script:http.SendAsync($request).GetAwaiter().GetResult()
    $content = $response.Content.ReadAsStringAsync().GetAwaiter().GetResult()
    return [pscustomobject]@{ Status = [int]$response.StatusCode; Body = $content; Headers = $response.Headers }
}

function Assert-Status($Response, [int]$Expected, [string]$Label) {
    if ($Response.Status -ne $Expected) { throw "$Label expected HTTP $Expected but got $($Response.Status): $($Response.Body)" }
    Write-Host "PASS $Label (HTTP $Expected)"
}

$script:http = [System.Net.Http.HttpClient]::new()
$script:http.Timeout = [TimeSpan]::FromSeconds(8)
$user = New-Token 'USER' 'smoke-user'
$admin = New-Token 'ADMIN' 'smoke-admin'

try {
    $ready = Invoke-Api '/actuator/health/readiness'
    Assert-Status $ready 200 'Gateway readiness'
    Assert-Status (Invoke-Api '/api/orders') 401 'Missing JWT rejection'
    Assert-Status (Invoke-Api '/api/orders' 'GET' 'not-a-jwt') 401 'Invalid JWT rejection'
    Assert-Status (Invoke-Api '/api/admin/mode' 'PUT' $user @{ mode = 'FIXED' }) 403 'USER admin authorization rejection'
    Assert-Status (Invoke-Api '/api/orders' 'GET' $user) 200 'Authenticated order routing'
    Assert-Status (Invoke-Api '/api/products' 'GET' $user) 200 'Authenticated product routing'
    Assert-Status (Invoke-Api '/api/admin/mode' 'PUT' $admin @{ mode = 'FIXED' }) 200 'ADMIN authorization'
    Assert-Status (Invoke-Api '/api/admin/limits/orders' 'PUT' $admin @{ limit = 1 }) 200 'Set test route limit'

    $third = $null
    1..3 | ForEach-Object { $third = Invoke-Api '/api/orders' 'GET' $user }
    Assert-Status $third 429 'Distributed route token bucket limit'
    if (-not $third.Headers.Contains('Retry-After')) { throw '429 response omitted Retry-After.' }
    Write-Host 'PASS Retry-After rate-limit header'
}
finally {
    try {
        [void](Invoke-Api '/api/admin/limits/orders' 'PUT' $admin @{ limit = 100 })
        [void](Invoke-Api '/api/admin/mode' 'PUT' $admin @{ mode = 'ADAPTIVE' })
    }
    catch { Write-Warning "Could not restore demo rate settings: $($_.Exception.Message)" }
    $script:http.Dispose()
}
