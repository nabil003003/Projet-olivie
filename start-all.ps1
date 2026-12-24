# Lance toute la plateforme OLV-2 (Infra Docker + Worker IA ViT-Tiny + 6 Microservices Spring Boot + Frontend React)
$ErrorActionPreference = "Stop"
$root = Split-Path -Parent $MyInvocation.MyCommand.Path

Write-Host "[1/4] Démarrage de l'infrastructure Docker (PostgreSQL, RabbitMQ, MinIO, Keycloak)..." -ForegroundColor Cyan
Push-Location "$root\infra"
docker compose up -d
Pop-Location

Write-Host "[2/4] Démarrage du worker IA Python ViT-Tiny (port 8000)..." -ForegroundColor Cyan
Start-Process powershell -ArgumentList "-NoExit", "-Command", "Set-Location '$root\disease-inference-worker'; uvicorn app:app --host 0.0.0.0 --port 8000"

Write-Host "[3/4] Démarrage des microservices Spring Boot..." -ForegroundColor Cyan
$services = @(
    "eureka-server",
    "api-gateway",
    "plant-image-service",
    "disease-diagnosis-service",
    "agronomist-review-service",
    "plant-health-alert-service"
)
foreach ($svc in $services) {
    $jar = Get-ChildItem "$root\$svc\target\*.jar" | Where-Object { $_.Name -notlike "*original*" } | Select-Object -First 1
    if (-not $jar) {
        throw "JAR introuvable pour $svc. Lancez d'abord : mvn package -DskipTests"
    }
    Start-Process powershell -ArgumentList "-NoExit", "-Command", "java -jar '$($jar.FullName)'"
    if ($svc -eq "eureka-server") { Start-Sleep -Seconds 6 } else { Start-Sleep -Seconds 2 }
}

Write-Host "[4/4] Démarrage du Frontend React (port 5173)..." -ForegroundColor Cyan
Start-Process powershell -ArgumentList "-NoExit", "-Command", "Set-Location '$root\frontend'; npm run dev"

Write-Host "`nPlateforme OLV-2 lancée !" -ForegroundColor Green
Write-Host "  - Frontend React : http://localhost:5173 (comptes : admin/admin, agronome/agronome, agriculteur/agriculteur)"
Write-Host "  - API Gateway    : http://localhost:8080"
Write-Host "  - Eureka Server  : http://localhost:8761"
Write-Host "  - Worker IA Docs : http://localhost:8000/docs"
Write-Host "  - Keycloak Admin : http://localhost:8180 (admin/admin)"
Write-Host "  - RabbitMQ UI    : http://localhost:15672 (olv2/olv2_password)"
Write-Host "  - MinIO Console  : http://localhost:9001 (olv2admin/olv2password)"
