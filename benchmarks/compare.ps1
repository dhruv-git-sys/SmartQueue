param([string]$BaseUrl='http://localhost:8080',[string]$Token,[string]$Duration='60s',[int]$Vus=20)
$env:BASE_URL=$BaseUrl;$env:TOKEN=$Token;$env:DURATION=$Duration;$env:VUS="$Vus"
$env:MODE='FIXED';$null=Invoke-RestMethod -Method Put -Uri "$BaseUrl/api/admin/mode" -Headers @{Authorization="Bearer $Token"} -ContentType 'application/json' -Body '{"mode":"FIXED"}';k6 run --summary-export results/fixed-summary.json benchmarks/base.js
$env:MODE='ADAPTIVE';$null=Invoke-RestMethod -Method Put -Uri "$BaseUrl/api/admin/mode" -Headers @{Authorization="Bearer $Token"} -ContentType 'application/json' -Body '{"mode":"ADAPTIVE"}';k6 run --summary-export results/adaptive-summary.json benchmarks/base.js
