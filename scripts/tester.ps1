# Vérifie la sécurité de bout en bout : chaque ligne compare le code HTTP obtenu au code attendu.
. (Join-Path $PSScriptRoot "commun.ps1")
$script:ok = 0; $script:ko = 0

function Titre($t) { Write-Host ""; Write-Host "== $t" -ForegroundColor Cyan }
function Check($texte, $attendu, $obtenu) {
    if ("$attendu" -eq "$obtenu") { $script:ok++; $mot = "OK   "; $couleur = "Green" }
    else { $script:ko++; $mot = "ECHEC"; $couleur = "Red" }
    Write-Host ("  {0} {1,-68} attendu {2} / obtenu {3}" -f $mot, $texte, $attendu, $obtenu) -ForegroundColor $couleur
}

$patient = Get-Jeton "patient"; $pharmacien = Get-Jeton "pharmacien"; $admin = Get-Jeton "admin"

Titre "1. Contenu des jetons (claims)"
$c = Read-Jeton $patient
Check "claim iss du jeton patient" "http://localhost:8180/realms/pharmap" $c.iss
Check "rôle PATIENT dans realm_access.roles" $true ($c.realm_access.roles -contains "PATIENT")
Check "claim pharmacyId du pharmacien" 1 (Read-Jeton $pharmacien).pharmacyId

Titre "2. Sans jeton : 401 (sauf les lectures publiques)"
Check "GET  /api/pharmacies (public)" 200 (Invoke-Api GET "/api/pharmacies").Code
Check "GET  /api/drugs (public)" 200 (Invoke-Api GET "/api/drugs").Code
Check "GET  /api/prescriptions/me" 401 (Invoke-Api GET "/api/prescriptions/me").Code
Check "GET  /api/prescriptions/me avec X-Patient-Id inventé" 401 (Invoke-Api GET "/api/prescriptions/me" $null $null @{ "X-Patient-Id" = $c.sub }).Code
Check "GET  /api/prescriptions/me avec un jeton falsifié" 401 (Invoke-Api GET "/api/prescriptions/me" ($patient.Substring(0, $patient.Length - 12) + "AAAAAAAAAAAA")).Code

Titre "3. Jeton propagé dans les appels synchrones (dépôt : prescription -> pharmacy + drug-catalog)"
$drugs = @((Invoke-Api GET "/api/drugs").Corps | Where-Object { $_ })
if ($drugs.Count -eq 0) { Write-Host "  Aucun médicament : lancez d'abord 2-DONNEES.bat" -ForegroundColor Red; exit 1 }
$aujourdhui = Get-Date -Format "yyyy-MM-dd"
# expire demain : une réservation est imputée d'abord sur l'ordonnance la plus proche de son expiration (étape 6)
$expire = (Get-Date).AddDays(1).ToString("yyyy-MM-dd")
$corps = @{ pharmacyId = 1; doctorName = "Dr. Amira Ben Salah"; issueDate = $aujourdhui; expiryDate = $expire
            lines = @(@{ drugId = $drugs[0].id; quantity = 2; posology = "1 comprimé matin et soir" }) }
$depot = Invoke-Api POST "/api/prescriptions" $patient $corps
Check "POST /api/prescriptions (patient)" 201 $depot.Code
$id = $depot.Corps.id
Check "le patient enregistré est celui du jeton (claim sub)" $c.sub $depot.Corps.patientKeycloakId
Check "GET  /api/prescriptions/$id/quote (devis)" 200 (Invoke-Api GET "/api/prescriptions/$id/quote" $patient).Code
Check "GET  /api/prescriptions/$id/availability (3 services)" 200 (Invoke-Api GET "/api/prescriptions/$id/availability" $patient).Code

Titre "4. Droits de chaque rôle : 403 si le rôle ou la pharmacie ne convient pas"
Check "POST /api/prescriptions (pharmacien)" 403 (Invoke-Api POST "/api/prescriptions" $pharmacien $corps).Code
Check "PATCH /api/prescriptions/$id/validate (patient)" 403 (Invoke-Api PATCH "/api/prescriptions/$id/validate" $patient @{}).Code
Check "GET  /api/prescriptions/pharmacy/1 (patient)" 403 (Invoke-Api GET "/api/prescriptions/pharmacy/1" $patient).Code
Check "GET  /api/prescriptions/pharmacy/1 (pharmacien, la sienne)" 200 (Invoke-Api GET "/api/prescriptions/pharmacy/1" $pharmacien).Code
Check "GET  /api/prescriptions/pharmacy/2 (pharmacien, pas la sienne)" 403 (Invoke-Api GET "/api/prescriptions/pharmacy/2" $pharmacien).Code
Check "GET  /api/prescriptions/pharmacy/2 (admin)" 200 (Invoke-Api GET "/api/prescriptions/pharmacy/2" $admin).Code
Check "POST /api/drugs (patient)" 403 (Invoke-Api POST "/api/drugs" $patient @{ brandName = "X" }).Code

Titre "5. Jeton propagé dans les messages asynchrones (RabbitMQ)"
$file = "demo.jeton-prescription"
Invoke-RestMethod -Method PUT "$RABBIT/api/queues/%2F/$file" -Headers $RABBIT_AUTH -ContentType "application/json" -Body '{"durable":true}' | Out-Null
Invoke-RestMethod -Method POST "$RABBIT/api/bindings/%2F/e/pharmap.events/q/$file" -Headers $RABBIT_AUTH -ContentType "application/json" -Body '{"routing_key":"prescription.#"}' | Out-Null
Invoke-RestMethod -Method DELETE "$RABBIT/api/queues/%2F/$file/contents" -Headers $RABBIT_AUTH | Out-Null
Check "PATCH /api/prescriptions/$id/validate (pharmacien)" 200 (Invoke-Api PATCH "/api/prescriptions/$id/validate" $pharmacien @{}).Code
Start-Sleep -Seconds 2
$lecture = '{"count":1,"ackmode":"ack_requeue_true","encoding":"auto"}'
$message = @(Invoke-RestMethod -Method POST "$RABBIT/api/queues/%2F/$file/get" -Headers $RABBIT_AUTH -ContentType "application/json" -Body $lecture)[0]
Check "clé de routage du message" "prescription.validated" $message.routing_key
$enTete = "$($message.properties.headers.Authorization)"
Check "le message porte un en-tête Authorization: Bearer ..." $true $enTete.StartsWith("Bearer ")
if ($enTete) { Check "jeton du message = celui du pharmacien" "pharmacien" (Read-Jeton $enTete.Substring(7)).preferred_username }

Titre "6. Jeton contrôlé à la réception d'un message (reservation.accepted, comme reservation-service)"
function Send-Reservation($jeton, $quantite) {
    $evenement = @{ reservationId = Get-Random -Minimum 100000 -Maximum 99999999; patientKeycloakId = $c.sub; pharmacyId = 1; drugId = $drugs[0].id; quantity = $quantite }
    $envoi = @{ routing_key = "reservation.accepted"; payload_encoding = "string"; payload = ($evenement | ConvertTo-Json -Compress)
                properties = @{ content_type = "application/json"; headers = @{ Authorization = "Bearer $jeton" } } }
    Invoke-RestMethod -Method POST "$RABBIT/api/exchanges/%2F/pharmap.events/publish" -Headers $RABBIT_AUTH -ContentType "application/json" -Body ($envoi | ConvertTo-Json -Depth 5) | Out-Null
    Start-Sleep -Seconds 2
    return (Invoke-Api GET "/api/prescriptions/$id" $patient).Corps
}
$faux = $pharmacien.Substring(0, $pharmacien.Length - 12) + "AAAAAAAAAAAA"
Check "jeton falsifié : message refusé, quantité réservée inchangée" 0 (Send-Reservation $faux 2).lines[0].reservedQuantity
Check "jeton valide : message traité, l'ordonnance devient USED" "USED" (Send-Reservation $pharmacien 2).status

Titre "7. Deux instances de prescription-service (load balancing par utilisateur)"
$instances = 1..4 | ForEach-Object { (Invoke-Api GET "/api/prescriptions/me" $patient).Instance } | Select-Object -Unique
Check "4 appels du même patient -> toujours la même instance ($instances)" 1 @($instances).Count

Write-Host ""
if ($script:ko -eq 0) { Write-Host "Résultat : $script:ok vérifications réussies, 0 échec." -ForegroundColor Green }
else { Write-Host "Résultat : $script:ok réussies, $script:ko ÉCHEC(S)." -ForegroundColor Red; exit 1 }
