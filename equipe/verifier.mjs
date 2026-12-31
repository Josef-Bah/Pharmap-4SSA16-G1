// Vérifie toute l'application, à travers la Gateway :  node equipe/verifier.mjs
// Relançable à volonté. Annule ses réservations et efface ses notifications ; laisse deux médicaments et leur stock.
const GATEWAY = process.env.GATEWAY ?? 'http://localhost:8085';
const KEYCLOAK = process.env.KEYCLOAK ?? 'http://localhost:8180';
const EUREKA = process.env.EUREKA ?? 'http://localhost:8763';
let failures = 0;

function check(label, ok, detail = '') {
  if (!ok) failures++;
  console.log(`${ok ? 'OK    ' : 'ÉCHEC '} ${label}${detail === '' ? '' : `  [${detail}]`}`);
}

async function login(user) {
  const body = new URLSearchParams({ grant_type: 'password', client_id: 'pharmap-web', username: user, password: user });
  const response = await fetch(`${KEYCLOAK}/realms/pharmap/protocol/openid-connect/token`, { method: 'POST', body });
  return (await response.json()).access_token;
}

async function call(method, path, token, body) {
  const headers = { 'Content-Type': 'application/json', ...(token && { Authorization: `Bearer ${token}` }) };
  const response = await fetch(GATEWAY + path, { method, headers, body: body && JSON.stringify(body) });
  const text = await response.text();
  let json = null;
  try { json = JSON.parse(text); } catch { /* corps vide ou non JSON */ }
  return { status: response.status, json, headers: response.headers };
}

/** Appel dont on attend un statut précis. */
async function expect(label, status, ...request) {
  const result = await call(...request);
  check(label, result.status === status, result.status === status ? status : `${result.status} au lieu de ${status} : ${result.json?.message ?? ''}`);
  return result.json;
}

/** Identifiants déjà vus : une notification d'un essai précédent ne doit rien valider. */
const seen = new Set();

/** Les notifications arrivent par RabbitMQ : on les attend au plus 15 s. */
async function notified(label, token, text) {
  for (let i = 0; i < 30; i++) {
    const found = (await call('GET', '/api/notifications/me', token)).json
      ?.find((n) => !seen.has(n.id) && `${n.title} ${n.message}`.includes(text));
    if (found) {
      seen.add(found.id);
      return check(label, true, found.message);
    }
    await new Promise((resolve) => setTimeout(resolve, 500));
  }
  check(label, false, `« ${text} » jamais reçu`);
}

const day = (offset) => new Date(Date.now() + offset * 86400000).toISOString().slice(0, 10);
const [patient, pharmacist, admin] = await Promise.all(['patient', 'pharmacien', 'admin'].map(login));
for (const token of [patient, pharmacist]) {
  for (const n of (await call('GET', '/api/notifications/me', token)).json) seen.add(n.id);
}
const oldNotifications = new Set(seen);
const oldEvents = new Set((await call('GET', '/api/notifications/events', admin)).json.map((e) => e.id));

console.log('\n--- Eureka et Gateway');
const registry = await (await fetch(`${EUREKA}/eureka/apps`, { headers: { Accept: 'application/json' } })).json();
const apps = Object.fromEntries(registry.applications.application.map((a) => [a.name, a.instance.filter((i) => i.status === 'UP').length]));
for (const name of ['API-GATEWAY', 'CONFIG-SERVER', 'PHARMACY-SERVICE', 'DRUG-CATALOG-SERVICE', 'STOCK-SERVICE', 'PRESCRIPTION-SERVICE', 'RESERVATION-SERVICE', 'NOTIFICATION-SERVICE']) {
  check(`${name} inscrit`, apps[name] > 0, `${apps[name] ?? 0} instance(s)`);
}
const answered = [];
for (let i = 0; i < 12; i++) answered.push((await call('GET', '/api/stocks?drugId=1')).headers.get('x-stock-instance'));
check('Répartition entre les deux instances de stock-service', new Set(answered).size === 2, answered.map((x) => x?.split(':')[1]).join(' '));
for (const name of ['pharmacy', 'drug-catalog', 'stock', 'prescription', 'reservation', 'notification']) {
  const docs = (await call('GET', `/v3/api-docs/${name}-service`)).json;
  check(`Swagger de ${name}-service par la Gateway`, !!docs?.paths, `${Object.keys(docs?.paths ?? {}).length} chemins`);
}

console.log('\n--- Sécurité');
for (const path of ['/api/notifications/me', '/api/alerts/me', '/api/reservations/me', '/api/prescriptions/me']) {
  await expect(`${path} sans jeton`, 401, 'GET', path);
}
await expect('Créer une pharmacie en patient', 403, 'POST', '/api/pharmacies', patient, {});
await expect('Garde d\'une autre pharmacie en pharmacien', 403, 'DELETE', '/api/pharmacies/2/duties/0', pharmacist);
await expect('Créer un médicament en patient', 403, 'POST', '/api/drugs', patient, {});
await expect('Modifier un stock en patient', 403, 'PUT', '/api/stocks/1/1', patient, { quantity: 1 });
await expect('Alertes en pharmacien', 403, 'GET', '/api/alerts/me', pharmacist);
await expect('Journal des événements en patient', 403, 'GET', '/api/notifications/events', patient);

console.log('\n--- Scénario : alerte, retour en stock, réservation');
const catalogue = (await call('GET', '/api/drugs', admin)).json ?? [];
async function drug(brandName, dci, requiresPrescription) {
  return catalogue.find((d) => d.brandName === brandName && d.requiresPrescription === requiresPrescription)
    ?? expect(`Ajout de ${brandName} au catalogue`, 201, 'POST', '/api/drugs', admin,
      { brandName, dci, form: 'Comprimé', dosage: '500 mg', laboratory: 'Démo', requiresPrescription, price: 4.5 });
}
const free = await drug('Panadol', 'Paracétamol', false);
const strict = await drug('Augmentin', 'Amoxicilline', true);
// Réservations encore ouvertes d'un essai précédent
for (const old of (await call('GET', '/api/reservations/me', patient)).json.filter((r) => ['PENDING', 'ACCEPTED'].includes(r.status) && [free.id, strict.id].includes(r.drugId))) {
  await call('PATCH', `/api/reservations/${old.id}/cancel`, patient);
}
await expect('Stock mis à 0', 200, 'PUT', `/api/stocks/1/${free.id}`, pharmacist, { quantity: 0 });
for (const old of (await call('GET', '/api/alerts/me', patient)).json.filter((a) => a.drugId === free.id)) {
  await call('DELETE', `/api/alerts/${old.id}`, patient);
}
const alert = await expect('Le patient crée une alerte', 201, 'POST', '/api/alerts', patient, { drugId: free.id, city: 'Tunis' });
check('Nom du médicament obtenu du catalogue (OpenFeign)', alert.drugName === free.brandName, alert.drugName);
await expect('Alerte en double refusée', 409, 'POST', '/api/alerts', patient, { drugId: free.id, city: 'Tunis' });
await expect('Le pharmacien remet du stock', 200, 'PUT', `/api/stocks/1/${free.id}`, pharmacist, { quantity: 10 });
await notified('Le patient est prévenu', patient, `${free.brandName} est disponible`);

const available = async (id) => (await call('GET', `/api/stocks?drugId=${id}`)).json?.find((s) => s.pharmacyId === 1)?.available ?? 0;
const booking = await expect('Le patient réserve 2 boîtes', 201, 'POST', '/api/reservations', patient, { pharmacyId: 1, drugId: free.id, quantity: 2 });
check('Stock bloqué', (await available(free.id)) === 8, `${await available(free.id)} disponibles`);
await notified('La pharmacie est prévenue', pharmacist, `réservation n°${booking?.id} `);
await expect('Le pharmacien accepte', 200, 'PATCH', `/api/reservations/${booking?.id}/accept`, pharmacist);
await notified('Le patient sait qu\'elle est acceptée', patient, `réservation n°${booking?.id} (2 × ${free.brandName}) vous attend`);
await expect('Le pharmacien confirme le retrait', 200, 'PATCH', `/api/reservations/${booking?.id}/pickup`, pharmacist);
const [item] = (await call('GET', '/api/stocks/pharmacy/1', pharmacist)).json.filter((s) => s.drugId === free.id);
check('Boîtes sorties du stock', item.quantity === 8 && item.reservedQuantity === 0, `${item.quantity} en stock, ${item.reservedQuantity} bloquée(s)`);
await expect('Réserver plus que le stock', 409, 'POST', '/api/reservations', patient, { pharmacyId: 1, drugId: free.id, quantity: 500 });
await expect('Réserver un médicament inconnu', 404, 'POST', '/api/reservations', patient, { pharmacyId: 1, drugId: 999999, quantity: 1 });
const refusals = [];
for (let i = 0; i < 8; i++) refusals.push((await call('POST', '/api/reservations', patient, { pharmacyId: 1, drugId: 999999, quantity: 1 })).status);
check('Des refus répétés ne bloquent pas le service', refusals.every((s) => s === 404), refusals.join(' '));
const before = await available(free.id);
const second = await expect('Deuxième réservation', 201, 'POST', '/api/reservations', patient, { pharmacyId: 1, drugId: free.id, quantity: 1 });
await expect('Le patient annule', 200, 'PATCH', `/api/reservations/${second?.id}/cancel`, patient);
check('Stock libéré', (await available(free.id)) === before, `${before} disponibles`);

console.log('\n--- Scénario : ordonnance');
await expect('Stock du médicament sur ordonnance', 200, 'PUT', `/api/stocks/1/${strict.id}`, pharmacist, { quantity: 10 });
await expect('Réserver sans ordonnance', 400, 'POST', '/api/reservations', patient, { pharmacyId: 1, drugId: strict.id, quantity: 1 });
const prescription = await expect('Le patient dépose une ordonnance', 201, 'POST', '/api/prescriptions', patient,
  { pharmacyId: 1, doctorName: 'Dr. Démo', issueDate: day(-1), expiryDate: day(30), lines: [{ drugId: strict.id, quantity: 2, posology: '1 par jour' }] });
await notified('La pharmacie est prévenue', pharmacist, `ordonnance n°${prescription?.id} `);
await expect('Le pharmacien la valide', 200, 'PATCH', `/api/prescriptions/${prescription?.id}/validate`, pharmacist);
await notified('Le patient est prévenu', patient, `ordonnance n°${prescription?.id} a été validée`);
const third = await expect('Réserver avec l\'ordonnance', 201, 'POST', '/api/reservations', patient, { pharmacyId: 1, drugId: strict.id, quantity: 1, prescriptionId: prescription?.id });

console.log('\n--- pharmacy-service : garde publiée dans RabbitMQ');
const duty = await expect('Le pharmacien ajoute une garde', 201, 'POST', '/api/pharmacies/1/duties', pharmacist, { startDate: day(400), endDate: day(401) });
await notified('Le patient de la ville est prévenu', patient, 'est de garde');
await expect('Garde retirée', 204, 'DELETE', `/api/pharmacies/1/duties/${duty?.id}`, pharmacist);
const events = await expect('L\'ADMIN lit le journal des événements', 200, 'GET', '/api/notifications/events', admin);
const recent = events.filter((e) => !oldEvents.has(e.id));
check('Jeton transmis et vérifié dans les messages', recent.length > 0 && recent.every((e) => ['patient', 'pharmacien', 'admin'].includes(e.author)),
  [...new Set(recent.map((e) => `${e.eventType} par ${e.author}`))].join(', '));

// Remise en état : la démonstration repart sans alerte, réservation ni notification de cet essai
await call('PATCH', `/api/reservations/${third?.id}/cancel`, patient);
await call('DELETE', `/api/alerts/${alert?.id}`, patient);
await new Promise((resolve) => setTimeout(resolve, 2000));
for (const token of [patient, pharmacist]) {
  for (const n of (await call('GET', '/api/notifications/me', token)).json.filter((x) => !oldNotifications.has(x.id))) {
    await call('DELETE', `/api/notifications/${encodeURIComponent(n.id)}`, token);
  }
}

console.log(failures ? `\n${failures} ÉCHEC(S)` : '\nTout est conforme.');
process.exitCode = failures ? 1 : 0;
