# ==============================================================================
# QuickCart Logistics — Automated Microservices Startup Script (PowerShell)
# Course: Service Oriented Architecture (SOA), Programming and Microservices
# Baseline: Java 17 LTS, Spring Boot 3.3.3, Spring Cloud 2023.0.3, Eureka, Gateway
# ==============================================================================

param (
    [switch]$IncludeSecondaryProductInstance = $true,
    [switch]$BuildFirst = $false
)

$ErrorActionPreference = "Continue"
$RootDir = Split-Path -Parent $PSScriptRoot

Write-Host "======================================================================" -ForegroundColor Cyan
Write-Host "   QuickCart Logistics -- Microservices Cluster Deployment Script     " -ForegroundColor Cyan
Write-Host "======================================================================" -ForegroundColor Cyan
Write-Host "Project Root: $RootDir" -ForegroundColor Gray

# Optional Build Step
if ($BuildFirst) {
    Write-Host "`n[1/7] Building fat JARs across all modules (mvn clean package -DskipTests)..." -ForegroundColor Yellow
    Set-Location $RootDir
    mvn clean package -DskipTests
    if ($LASTEXITCODE -ne 0) {
        Write-Host "Build failed! Please resolve compilation errors before running." -ForegroundColor Red
        exit 1
    }
}

# Helper function to wait for a port to be actively listening
function Wait-ForPort {
    param (
        [int]$Port,
        [string]$ServiceName,
        [int]$TimeoutSeconds = 45
    )
    Write-Host "  Waiting for $ServiceName on port $Port..." -NoNewline -ForegroundColor Gray
    $startTime = Get-Date
    while ((Get-Date) - $startTime -lt (New-TimeSpan -Seconds $TimeoutSeconds)) {
        try {
            $tcp = New-Object System.Net.Sockets.TcpClient
            $connect = $tcp.BeginConnect("127.0.0.1", $Port, $null, $null)
            $wait = $connect.AsyncWaitHandle.WaitOne(1000, $false)
            if ($wait -and $tcp.Connected) {
                $tcp.EndConnect($connect)
                $tcp.Close()
                Write-Host " [READY]" -ForegroundColor Green
                return $true
            }
            $tcp.Close()
        } catch {}
        Start-Sleep -Milliseconds 1000
    }
    Write-Host " [TIMEOUT]" -ForegroundColor Red
    return $false
}

# 1. Start Eureka Server (Port 8761)
$eurekaJar = Join-Path $RootDir "eureka-server\target\eureka-server-1.0.0-SNAPSHOT.jar"
if (-not (Test-Path $eurekaJar)) {
    Write-Host "Eureka JAR not found. Building project first..." -ForegroundColor Yellow
    Set-Location $RootDir
    mvn clean package -DskipTests
}

Write-Host "`n[Step 1] Starting Eureka Server (:8761)..." -ForegroundColor Cyan
$pEureka = Start-Process java -ArgumentList "-jar", "`"$eurekaJar`"" -WorkingDirectory (Split-Path $eurekaJar) -PassThru -WindowStyle Hidden
if (-not (Wait-ForPort -Port 8761 -ServiceName "Eureka Server" -TimeoutSeconds 45)) {
    Write-Host "Failed to start Eureka Server." -ForegroundColor Red
    exit 1
}
Start-Sleep -Seconds 6

# 2. Start User Service (Port 8081)
$userJar = Join-Path $RootDir "user-service\target\user-service-1.0.0-SNAPSHOT.jar"
Write-Host "`n[Step 2] Starting User Service (:8081)..." -ForegroundColor Cyan
$pUser = Start-Process java -ArgumentList "-jar", "`"$userJar`"" -WorkingDirectory (Split-Path $userJar) -PassThru -WindowStyle Hidden
Wait-ForPort -Port 8081 -ServiceName "User Service" -TimeoutSeconds 45 | Out-Null

# 3. Start Product Service Primary Instance (Port 8082)
$productJar = Join-Path $RootDir "product-service\target\product-service-1.0.0-SNAPSHOT.jar"
Write-Host "`n[Step 3] Starting Product Service (Instance 1 :8082)..." -ForegroundColor Cyan
$pProduct1 = Start-Process java -ArgumentList "-jar", "`"$productJar`"" -WorkingDirectory (Split-Path $productJar) -PassThru -WindowStyle Hidden
Wait-ForPort -Port 8082 -ServiceName "Product Service (Inst 1)" -TimeoutSeconds 45 | Out-Null

# 4. Optional: Start Product Service Secondary Instance (Port 8092 for Load Balancing)
if ($IncludeSecondaryProductInstance) {
    Write-Host "`n[Step 4] Starting Product Service (Instance 2 :8092 for Load Balancing)..." -ForegroundColor Cyan
    $pProduct2 = Start-Process java -ArgumentList "-Dserver.port=8092", "-jar", "`"$productJar`"" -WorkingDirectory (Split-Path $productJar) -PassThru -WindowStyle Hidden
    Wait-ForPort -Port 8092 -ServiceName "Product Service (Inst 2)" -TimeoutSeconds 45 | Out-Null
}

# 5. Start Inventory Service (Port 8084)
$invJar = Join-Path $RootDir "inventory-service\target\inventory-service-1.0.0-SNAPSHOT.jar"
Write-Host "`n[Step 5] Starting Inventory Service (:8084)..." -ForegroundColor Cyan
$pInv = Start-Process java -ArgumentList "-jar", "`"$invJar`"" -WorkingDirectory (Split-Path $invJar) -PassThru -WindowStyle Hidden
Wait-ForPort -Port 8084 -ServiceName "Inventory Service" -TimeoutSeconds 45 | Out-Null

# 6. Start Order Service (Port 8083)
$orderJar = Join-Path $RootDir "order-service\target\order-service-1.0.0-SNAPSHOT.jar"
Write-Host "`n[Step 6] Starting Order Service (:8083)..." -ForegroundColor Cyan
$pOrder = Start-Process java -ArgumentList "-jar", "`"$orderJar`"" -WorkingDirectory (Split-Path $orderJar) -PassThru -WindowStyle Hidden
Wait-ForPort -Port 8083 -ServiceName "Order Service" -TimeoutSeconds 45 | Out-Null

# 7. Start API Gateway (Port 8080)
$gatewayJar = Join-Path $RootDir "api-gateway\target\api-gateway-1.0.0-SNAPSHOT.jar"
Write-Host "`n[Step 7] Starting API Gateway (:8080)..." -ForegroundColor Cyan
$pGateway = Start-Process java -ArgumentList "-jar", "`"$gatewayJar`"" -WorkingDirectory (Split-Path $gatewayJar) -PassThru -WindowStyle Hidden
Wait-ForPort -Port 8080 -ServiceName "API Gateway" -TimeoutSeconds 45 | Out-Null

Write-Host "`n======================================================================" -ForegroundColor Green
Write-Host "  QuickCart Logistics Microservices Cluster is Successfully Running!   " -ForegroundColor Green
Write-Host "======================================================================" -ForegroundColor Green
Write-Host "  Eureka Dashboard:   http://localhost:8761" -ForegroundColor Yellow
Write-Host "  API Gateway Hub:    http://localhost:8080" -ForegroundColor Yellow
Write-Host "  User Service:       http://localhost:8081" -ForegroundColor Gray
Write-Host "  Product Service:    http://localhost:8082 (Inst 1) and :8092 (Inst 2)" -ForegroundColor Gray
Write-Host "  Order Service:      http://localhost:8083" -ForegroundColor Gray
Write-Host "  Inventory Service:  http://localhost:8084" -ForegroundColor Gray
Write-Host "`nTo stop all services, run: .\scripts\stop-services.ps1" -ForegroundColor Cyan
