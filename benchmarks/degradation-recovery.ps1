param([string]$BaseUrl='http://localhost:8080',[string]$Jwt,[string]$DevToken,[int]$Duration=60)
$headers=@{Authorization="Bearer $Jwt";'X-Dev-Token'=$DevToken}
$body='{"latencyMs":1200,"failureRate":0.15}';Invoke-RestMethod -Method Put -Uri "$BaseUrl/dev/simulation" -Headers $headers -ContentType 'application/json' -Body $body | Out-Null
$env:BASE_URL=$BaseUrl;$env:TOKEN=$Jwt;$env:DURATION="${Duration}s";$env:MODE='ADAPTIVE';$env:RUN_NAME='degraded'
k6 run benchmarks/base.js
$body='{"latencyMs":0,"failureRate":0}';Invoke-RestMethod -Method Put -Uri "$BaseUrl/dev/simulation" -Headers $headers -ContentType 'application/json' -Body $body | Out-Null
$env:RUN_NAME='recovery';k6 run benchmarks/base.js
