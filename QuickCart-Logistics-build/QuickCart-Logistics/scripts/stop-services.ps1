# ==============================================================================
# QuickCart Logistics -- Automated Microservices Shutdown Script (PowerShell)
# Course: Service Oriented Architecture (SOA), Programming and Microservices
# Baseline: Java 17 LTS, Spring Boot 3.3.3, Spring Cloud 2023.0.3, Eureka, Gateway
# ==============================================================================

$ports = @(8761, 8080, 8081, 8082, 8083, 8084, 8092)

Write-Host "======================================================================" -ForegroundColor Cyan
Write-Host "     QuickCart Logistics -- Microservices Cluster Shutdown Script     " -ForegroundColor Cyan
Write-Host "======================================================================" -ForegroundColor Cyan

$killedAny = $false

foreach ($port in $ports) {
    try {
        $connections = Get-NetTCPConnection -LocalPort $port -State Listen -ErrorAction SilentlyContinue
        if ($connections) {
            foreach ($conn in $connections) {
                $pidToKill = $conn.OwningProcess
                if ($pidToKill -gt 0) {
                    Write-Host "Stopping service on port $port (PID: $pidToKill)..." -ForegroundColor Yellow
                    Stop-Process -Id $pidToKill -Force -ErrorAction SilentlyContinue
                    $killedAny = $true
                }
            }
        }
    } catch {}
}

# Fallback check using netstat and taskkill
foreach ($port in $ports) {
    $lines = netstat -ano | findstr ":$port" | findstr "LISTENING"
    if ($lines) {
        foreach ($line in $lines) {
            $parts = $line.Trim() -split "\s+"
            $pidToKill = $parts[-1]
            if ($pidToKill -match "^\d+$" -and [int]$pidToKill -gt 0) {
                Write-Host "Force killing listener on port $port (PID: $pidToKill)..." -ForegroundColor Yellow
                taskkill /F /T /PID $pidToKill 2>$null | Out-Null
                $killedAny = $true
            }
        }
    }
}

if ($killedAny) {
    Write-Host "`nAll QuickCart Logistics microservices have been stopped." -ForegroundColor Green
} else {
    Write-Host "`nNo running QuickCart Logistics microservices were found on designated ports." -ForegroundColor Gray
}
