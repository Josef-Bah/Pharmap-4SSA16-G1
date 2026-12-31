# Données de démonstration, créées par la Gateway avec le jeton du compte admin. À lancer une seule fois.
. (Join-Path $PSScriptRoot "commun.ps1")
$admin = Get-Jeton "admin"

function Send($methode, $chemin, $corps) {
    $r = Invoke-Api $methode $chemin $admin $corps
    if ($r.Code -ge 300) { throw "$methode $chemin a répondu $($r.Code)" }
    return $r.Corps
}

$existants = @((Invoke-Api GET "/api/drugs" $null $null).Corps | Where-Object { $_ })
if ($existants.Count -gt 0) {
    Write-Host "Le catalogue contient déjà $($existants.Count) médicaments : rien à faire." -ForegroundColor Yellow
    exit 0
}
Write-Host "Catégories et médicaments (drug-catalog-service)..."
$anti = Send POST "/api/categories" @{ name = "Antibiotiques" }
$antal = Send POST "/api/categories" @{ name = "Antalgiques" }
$d1 = Send POST "/api/drugs" @{ brandName = "Augmentin"; dci = "Amoxicilline + acide clavulanique"; form = "Comprimé"; dosage = "1 g"; laboratory = "GSK"; requiresPrescription = $true; price = 12.5; categoryId = $anti.id }
$d2 = Send POST "/api/drugs" @{ brandName = "Amoxiclav"; dci = "Amoxicilline + acide clavulanique"; form = "Comprimé"; dosage = "1 g"; laboratory = "Saiph"; requiresPrescription = $true; price = 9.0; categoryId = $anti.id }
$d3 = Send POST "/api/drugs" @{ brandName = "Doliprane"; dci = "Paracétamol"; form = "Comprimé"; dosage = "1000 mg"; laboratory = "Sanofi"; requiresPrescription = $false; price = 2.3; categoryId = $antal.id }
Send POST "/api/drugs/$($d1.id)/equivalents" @{ equivalentDrugId = $d2.id } | Out-Null

Write-Host "Stocks (stock-service)..."
Send PUT "/api/stocks/1/$($d1.id)" @{ quantity = 10 } | Out-Null
Send PUT "/api/stocks/1/$($d3.id)" @{ quantity = 1 } | Out-Null
Send PUT "/api/stocks/2/$($d3.id)" @{ quantity = 20 } | Out-Null
Write-Host "Données prêtes : 3 médicaments, 3 stocks (les pharmacies sont créées par pharmacy-service)." -ForegroundColor Green
