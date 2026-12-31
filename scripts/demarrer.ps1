# Construit les images si besoin et lance toute l'application avec docker compose.
. (Join-Path $PSScriptRoot "commun.ps1")
$ErrorActionPreference = "Continue"   # docker écrit sa progression sur la sortie d'erreur
Set-Location $RACINE

docker info *> $null
if ($LASTEXITCODE -ne 0) {
    Write-Host "Docker Desktop n'est pas lancé : ouvrez-le, attendez « Engine running », puis relancez ce script." -ForegroundColor Red
    exit 1
}
Write-Host "Construction des images et démarrage (10 à 20 minutes la première fois, 2 à 4 ensuite)..." -ForegroundColor Cyan
docker compose up -d --build frontend
if ($LASTEXITCODE -ne 0) {
    Write-Host ""
    Write-Host "Le démarrage a échoué. Causes fréquentes :" -ForegroundColor Red
    Write-Host "  - 'port is already allocated' : changez ce port dans le fichier .env, puis relancez."
    Write-Host "  - un conteneur 'unhealthy' : regardez pourquoi avec  docker compose logs <service>"
    exit 1
}
docker compose ps --format "table {{.Name}}\t{{.Status}}"
Write-Host ""
Write-Host "Site           http://localhost:4200          (patient / patient, pharmacien / pharmacien, admin / admin)" -ForegroundColor Green
Write-Host "Gateway        $GATEWAY/swagger-ui.html"
Write-Host "Eureka         $EUREKA"
Write-Host "Keycloak       $KEYCLOAK           (admin / admin)"
Write-Host "RabbitMQ       $RABBIT          (guest / guest)"
Write-Host "La première fois, lancez ensuite 2-DONNEES.bat puis 3-TESTER.bat" -ForegroundColor Yellow
