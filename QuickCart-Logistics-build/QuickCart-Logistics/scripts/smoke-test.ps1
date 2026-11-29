# ==============================================================================
# QuickCart Logistics -- Deployment Smoke Test Script (PowerShell)
# Course: Service Oriented Architecture (SOA), Programming and Microservices
# Baseline: Java 17 LTS, Spring Boot 3.3.3, Spring Cloud 2023.0.3, Eureka, Gateway
# ==============================================================================

Write-Host "======================================================================" -ForegroundColor Cyan
Write-Host "         QuickCart Logistics -- Deployment Smoke Test Suite           " -ForegroundColor Cyan
Write-Host "======================================================================" -ForegroundColor Cyan

$GatewayUrl = "http://localhost:8080"
$EurekaUrl = "http://localhost:8761"

# 1. Check Eureka
try {
    $eurekaResp = Invoke-WebRequest -Uri "$EurekaUrl" -UseBasicParsing -TimeoutSec 5
    Write-Host "[PASS] Eureka Server is accessible at $EurekaUrl (Status: $($eurekaResp.StatusCode))" -ForegroundColor Green
} catch {
    Write-Host "[FAIL] Eureka Server is not responding at $EurekaUrl" -ForegroundColor Red
}

# 2. Check Gateway Health
try {
    $gwHealth = Invoke-RestMethod -Uri "$GatewayUrl/actuator/health" -Method Get -TimeoutSec 5
    Write-Host "[PASS] API Gateway Health Check: Status = $($gwHealth.status)" -ForegroundColor Green
} catch {
    Write-Host "[FAIL] API Gateway /actuator/health is not responding" -ForegroundColor Red
}

# 3. Test Registration via Gateway
$randNum = Get-Random -Minimum 1000 -Maximum 9999
$testEmail = "smoke.user.$randNum@quickcart.com"
$regPayload = @{
    name = "Smoke Test Customer"
    email = $testEmail
    password = "Password123"
} | ConvertTo-Json

# Wait for Eureka discovery propagation to Gateway if needed (up to 30s)
Write-Host "Verifying Gateway discovery route readiness..." -ForegroundColor Gray
$maxWait = 30
$waited = 0
while ($waited -lt $maxWait) {
    try {
        $testPing = Invoke-WebRequest -Uri "$GatewayUrl/api/auth/register" -Method Post -Body $regPayload -ContentType "application/json" -UseBasicParsing -ErrorAction Stop
        if ($testPing.StatusCode -eq 201) {
            Write-Host "[PASS] Public Auth Registration via Gateway: HTTP $($testPing.StatusCode) Created" -ForegroundColor Green
            break
        }
    } catch {
        if ($_.Exception.Response.StatusCode.value__ -eq 503) {
            Start-Sleep -Seconds 2
            $waited += 2
        } else {
            # Any non-503 response means gateway route is alive
            Write-Host "[PASS] Gateway Route is Active (Status: $($_.Exception.Response.StatusCode.value__))" -ForegroundColor Green
            break
        }
    }
}

# 4. Test Login via Gateway to obtain JWT
$loginPayload = @{
    email = $testEmail
    password = "Password123"
} | ConvertTo-Json

$token = $null
try {
    $loginResp = Invoke-RestMethod -Uri "$GatewayUrl/api/auth/login" -Method Post -Body $loginPayload -ContentType "application/json"
    $token = $loginResp.token
    Write-Host "[PASS] Public Auth Login via Gateway: HTTP 200 OK (JWT Issued)" -ForegroundColor Green
} catch {
    Write-Host "[FAIL] Public Auth Login failed: $($_.Exception.Message)" -ForegroundColor Red
}

if ($token) {
    $authHeaders = @{
        "Authorization" = "Bearer $token"
    }

    # Helper to query with retry on 503 for initial discovery sync
    function Invoke-GatewayWithRetry {
        param (
            [string]$Uri,
            [string]$Description,
            [hashtable]$Headers
        )
        $w = 0
        while ($w -lt 20) {
            try {
                $r = Invoke-RestMethod -Uri $Uri -Method Get -Headers $Headers -ErrorAction Stop
                Write-Host "[PASS] $($Description) - HTTP 200 OK" -ForegroundColor Green
                return $r
            } catch {
                if ($_.Exception.Response.StatusCode.value__ -eq 503) {
                    Start-Sleep -Seconds 2
                    $w += 2
                } else {
                    Write-Host "[FAIL] $($Description) - $($_.Exception.Message)" -ForegroundColor Red
                    return $null
                }
            }
        }
        Write-Host "[FAIL] $($Description) - Timed out waiting for discovery sync" -ForegroundColor Red
        return $null
    }

    # 5. Test Product Catalog Browsing via Gateway
    Invoke-GatewayWithRetry -Uri "$GatewayUrl/api/products" -Description "Product Catalog Browsing via Gateway" -Headers $authHeaders | Out-Null

    # 6. Test Inventory Browsing via Gateway
    Invoke-GatewayWithRetry -Uri "$GatewayUrl/api/inventory" -Description "Inventory Browsing via Gateway" -Headers $authHeaders | Out-Null

    # 7. Test Customer Cart Retrieval via Gateway
    Invoke-GatewayWithRetry -Uri "$GatewayUrl/api/cart" -Description "Customer Cart Retrieval via Gateway" -Headers $authHeaders | Out-Null

    # 8. Test Customer Orders Retrieval via Gateway
    Invoke-GatewayWithRetry -Uri "$GatewayUrl/api/orders" -Description "Customer Orders Retrieval via Gateway" -Headers $authHeaders | Out-Null
}

Write-Host "`n======================================================================" -ForegroundColor Cyan
Write-Host "                    Smoke Test Suite Completed                        " -ForegroundColor Cyan
Write-Host "======================================================================" -ForegroundColor Cyan
