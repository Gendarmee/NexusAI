$ErrorActionPreference = "Stop"
[Console]::OutputEncoding = [System.Text.UTF8Encoding]::new($false)

$base = "http://localhost"
Write-Host "NexusAI demo" -ForegroundColor Cyan
Write-Host "Waiting for the gateway..."

$ready = $false
for ($i = 0; $i -lt 90; $i++) {
    try {
        Invoke-RestMethod -Uri "$base/actuator/health" -TimeoutSec 3 | Out-Null
        $ready = $true
        break
    } catch {
        Start-Sleep -Seconds 2
    }
}
if (-not $ready) {
    throw "Gateway is not ready. Run: docker compose up --build -d"
}

Write-Host "Getting a Keycloak token for demo/demo..."
$token = Invoke-RestMethod -Method Post `
    -Uri "$base/keycloak/realms/nexus/protocol/openid-connect/token" `
    -ContentType "application/x-www-form-urlencoded" `
    -Body @{
        grant_type = "password"
        client_id  = "nexus-web"
        username   = "demo"
        password   = "demo"
    }

$jwtHeaders = @{ Authorization = "Bearer $($token.access_token)" }

$profile = Invoke-RestMethod -Uri "$base/api/v1/users/me" -Headers $jwtHeaders
Write-Host "Profile: $($profile.displayName) <$($profile.email)>" -ForegroundColor Green

$billing = Invoke-RestMethod -Uri "$base/api/v1/billing/me" -Headers $jwtHeaders
Write-Host "Plan: $($billing.plan.name), available tokens: $($billing.balance.available)" -ForegroundColor Green

Write-Host "Calling mock chat..."
$chatBody = @{
    model      = "nexus/chat"
    max_tokens = 256
    messages   = @(@{ role = "user"; content = "Привет, NexusAI! Покажи, что ты умеешь." })
} | ConvertTo-Json -Depth 8

$chat = Invoke-RestMethod -Method Post -Uri "$base/v1/chat/completions" `
    -Headers $jwtHeaders -ContentType "application/json; charset=utf-8" `
    -Body ([System.Text.Encoding]::UTF8.GetBytes($chatBody))
Write-Host "Assistant: $($chat.choices[0].message.content)" -ForegroundColor Green
Write-Host "Usage: prompt=$($chat.usage.prompt_tokens), completion=$($chat.usage.completion_tokens)"

Write-Host "Creating an API key..."
$created = Invoke-RestMethod -Method Post -Uri "$base/api/v1/users/me/api-keys" `
    -Headers $jwtHeaders -ContentType "application/json" -Body '{"name":"demo-script"}'
$keyHeaders = @{ Authorization = "Bearer $($created.key)" }
$models = Invoke-RestMethod -Uri "$base/v1/models" -Headers $keyHeaders
Write-Host "API key works. Models: $($models.data.Count)" -ForegroundColor Green

$after = Invoke-RestMethod -Uri "$base/api/v1/billing/me" -Headers $jwtHeaders
Write-Host "Tokens after the request: $($after.balance.available)" -ForegroundColor Green
Write-Host "Demo completed successfully." -ForegroundColor Cyan
Write-Host "Open http://localhost and sign in as demo/demo."
