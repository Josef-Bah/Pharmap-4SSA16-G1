# Fonctions partagées par les scripts de démonstration (PowerShell 5.1 de Windows ou plus récent).
$ErrorActionPreference = "Stop"
$ProgressPreference = "SilentlyContinue"
$RACINE = Split-Path $PSScriptRoot -Parent

# Ports choisis dans .env (sinon les valeurs par défaut du docker-compose.yml)
$ports = @{ GATEWAY_PORT = "8080"; RABBITMQ_CONSOLE_PORT = "15672"; EUREKA1_PORT = "8761"; EUREKA2_PORT = "8762" }
$envFile = Join-Path $RACINE ".env"
if (Test-Path $envFile) {
    foreach ($line in Get-Content $envFile) {
        if ($line -match "^\s*([A-Z0-9_]+)\s*=\s*(.*?)\s*$") { $ports[$Matches[1]] = $Matches[2] }
    }
}
$GATEWAY = "http://localhost:$($ports.GATEWAY_PORT)"
$RABBIT = "http://localhost:$($ports.RABBITMQ_CONSOLE_PORT)"
$KEYCLOAK = "http://localhost:8180"
$EUREKA = "http://localhost:$($ports.EUREKA1_PORT)"
$RABBIT_AUTH = @{ Authorization = "Basic " + [Convert]::ToBase64String([Text.Encoding]::ASCII.GetBytes("guest:guest")) }

# Demande un jeton à Keycloak. Comptes de démonstration : mot de passe = nom d'utilisateur.
function Get-Jeton($utilisateur) {
    $corps = @{ grant_type = "password"; client_id = "pharmap-web"; username = $utilisateur; password = $utilisateur }
    return (Invoke-RestMethod "$KEYCLOAK/realms/pharmap/protocol/openid-connect/token" -Method Post -Body $corps).access_token
}

# Décode la partie centrale (claims) d'un jeton JWT, sans vérifier sa signature : pour l'afficher seulement.
function Read-Jeton($jeton) {
    $p = $jeton.Split(".")[1].Replace("-", "+").Replace("_", "/")
    while ($p.Length % 4) { $p += "=" }
    return [Text.Encoding]::UTF8.GetString([Convert]::FromBase64String($p)) | ConvertFrom-Json
}

# Appelle la Gateway et renvoie { Code, Corps, Instance } même quand la réponse est une erreur.
function Invoke-Api($methode, $chemin, $jeton, $corps, $entetes = @{}) {
    $h = @{}
    foreach ($k in $entetes.Keys) { $h[$k] = $entetes[$k] }
    if ($jeton) { $h["Authorization"] = "Bearer $jeton" }
    $p = @{ Uri = "$GATEWAY$chemin"; Method = $methode; Headers = $h; UseBasicParsing = $true; TimeoutSec = 30 }
    if ($null -ne $corps) {
        $p.Body = [Text.Encoding]::UTF8.GetBytes(($corps | ConvertTo-Json -Depth 5))
        $p.ContentType = "application/json; charset=utf-8"
    }
    try {
        $r = Invoke-WebRequest @p
        $texte = $r.Content
        if ($r.RawContentStream) { $texte = [Text.Encoding]::UTF8.GetString($r.RawContentStream.ToArray()) }
        $json = $null
        if ($texte) { $json = $texte | ConvertFrom-Json }
        return [pscustomobject]@{ Code = [int]$r.StatusCode; Corps = $json; Instance = "$($r.Headers['X-Pharmap-Instance'])" }
    } catch {
        if (-not $_.Exception.Response) { throw "La Gateway ($GATEWAY) ne répond pas : lancez d'abord 1-DEMARRER.bat" }
        return [pscustomobject]@{ Code = [int]$_.Exception.Response.StatusCode; Corps = $null; Instance = "" }
    }
}
