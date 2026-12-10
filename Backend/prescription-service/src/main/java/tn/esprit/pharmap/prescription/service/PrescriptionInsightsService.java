package tn.esprit.pharmap.prescription.service;

import org.springframework.stereotype.Service;
import tn.esprit.pharmap.prescription.domain.Prescription;
import tn.esprit.pharmap.prescription.domain.PrescriptionLine;
import tn.esprit.pharmap.prescription.integration.DrugCatalogClient;
import tn.esprit.pharmap.prescription.integration.PharmacyClient;
import tn.esprit.pharmap.prescription.integration.RemoteCalls;
import tn.esprit.pharmap.prescription.integration.RemoteDtos;
import tn.esprit.pharmap.prescription.integration.StockClient;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Fonctionnalités synchrones (OpenFeign) qui enrichissent une ordonnance avec les données des autres services.
 * <ul>
 *     <li>{@link #quote} : devis de l'ordonnance — 1 service (drug-catalog) ;</li>
 *     <li>{@link #cheaperGenerics} : génériques équivalents moins chers — 1 service (drug-catalog) ;</li>
 *     <li>{@link #availability} : où se procurer l'ordonnance — 3 services (stock, pharmacy, drug-catalog).</li>
 * </ul>
 * Le dépôt d'une ordonnance (2 services : pharmacy + drug-catalog) est dans {@link PrescriptionService#deposit}.
 */
@Service
public class PrescriptionInsightsService {

    static final String DRUG_CATALOG = "drug-catalog-service";
    static final String PHARMACY = "pharmacy-service";
    static final String STOCK = "stock-service";

    private final PrescriptionService prescriptions;
    private final DrugCatalogClient drugs;
    private final PharmacyClient pharmacies;
    private final StockClient stocks;
    private final RemoteCalls remote;

    public PrescriptionInsightsService(PrescriptionService prescriptions, DrugCatalogClient drugs,
                                       PharmacyClient pharmacies, StockClient stocks, RemoteCalls remote) {
        this.prescriptions = prescriptions;
        this.drugs = drugs;
        this.pharmacies = pharmacies;
        this.stocks = stocks;
        this.remote = remote;
    }

    // ================================================================ 1) Devis (drug-catalog)

    public record QuoteLine(long drugId, String drugName, int quantity, BigDecimal unitPrice, BigDecimal lineTotal,
                            boolean withdrawn, boolean requiresPrescription) {
    }

    public record Quote(long prescriptionId, long pharmacyId, List<QuoteLine> lines, BigDecimal total,
                        int pricedLines, int withdrawnLines, List<String> warnings) {
    }

    /**
     * Prix actuel de chaque médicament × quantité prescrite, total de l'ordonnance, et alertes :
     * médicament retiré du marché, prix inconnu, médicament qui n'exige pas d'ordonnance.
     */
    public Quote quote(long prescriptionId, String patientKeycloakId) {
        Prescription p = prescriptions.getFor(prescriptionId, patientKeycloakId);
        List<QuoteLine> lines = new ArrayList<>();
        List<String> warnings = new ArrayList<>();
        BigDecimal total = BigDecimal.ZERO;
        int priced = 0;
        int withdrawn = 0;
        for (PrescriptionLine line : p.getLines()) {
            Optional<RemoteDtos.Drug> found = remote.find(DRUG_CATALOG, () -> drugs.getDrug(line.getDrugId()));
            if (found.isEmpty()) {
                warnings.add("Médicament " + line.getDrugId() + " absent du catalogue");
                lines.add(new QuoteLine(line.getDrugId(), line.getDrugName(), line.getQuantity(), null, null, false, true));
                continue;
            }
            RemoteDtos.Drug drug = found.get();
            BigDecimal lineTotal = null;
            if (drug.price() != null) {
                lineTotal = drug.price().multiply(BigDecimal.valueOf(line.getQuantity())).setScale(3, RoundingMode.HALF_UP);
                total = total.add(lineTotal);
                priced++;
            } else {
                warnings.add(drug.label() + " : prix non renseigné dans le catalogue");
            }
            if (drug.isWithdrawn()) {
                withdrawn++;
                warnings.add(drug.label() + " est retiré du marché : demandez un générique (GET /generics)");
            }
            if (!drug.requiresPrescription()) {
                warnings.add(drug.label() + " est en vente libre : l'ordonnance n'est pas nécessaire pour ce médicament");
            }
            lines.add(new QuoteLine(line.getDrugId(), drug.label(), line.getQuantity(), drug.price(), lineTotal,
                    drug.isWithdrawn(), drug.requiresPrescription()));
        }
        return new Quote(p.getId(), p.getPharmacyId(), lines, total.setScale(3, RoundingMode.HALF_UP), priced, withdrawn, warnings);
    }

    // ================================================================ 2) Génériques moins chers (drug-catalog)

    public record GenericOption(long drugId, String drugName, BigDecimal unitPrice, BigDecimal savingPerUnit,
                                BigDecimal totalSaving) {
    }

    public record GenericSuggestion(long prescribedDrugId, String prescribedDrugName, int quantity,
                                    BigDecimal prescribedUnitPrice, boolean prescribedWithdrawn,
                                    List<GenericOption> options) {
    }

    public record GenericsReport(long prescriptionId, List<GenericSuggestion> suggestions, BigDecimal maxTotalSaving) {
    }

    /**
     * Pour chaque ligne, les équivalents (génériques) encore commercialisés : moins chers que le médicament prescrit,
     * ou n'importe quel équivalent disponible si le médicament prescrit est retiré du marché.
     * Les options sont triées par économie décroissante ; {@code maxTotalSaving} = économie maximale sur l'ordonnance.
     */
    public GenericsReport cheaperGenerics(long prescriptionId, String patientKeycloakId) {
        Prescription p = prescriptions.getFor(prescriptionId, patientKeycloakId);
        List<GenericSuggestion> suggestions = new ArrayList<>();
        BigDecimal maxSaving = BigDecimal.ZERO;
        for (PrescriptionLine line : p.getLines()) {
            Optional<RemoteDtos.Drug> prescribed = remote.find(DRUG_CATALOG, () -> drugs.getDrug(line.getDrugId()));
            if (prescribed.isEmpty()) {
                continue;
            }
            RemoteDtos.Drug drug = prescribed.get();
            List<RemoteDtos.Drug> equivalents = remote.find(DRUG_CATALOG, () -> drugs.getEquivalents(line.getDrugId()))
                    .orElse(List.of());
            List<GenericOption> options = equivalents.stream()
                    .filter(e -> !e.isWithdrawn())
                    .filter(e -> drug.isWithdrawn() || isCheaper(e, drug))
                    .map(e -> option(e, drug, line.getQuantity()))
                    .sorted(Comparator.comparing(GenericOption::totalSaving, Comparator.nullsLast(Comparator.reverseOrder())))
                    .toList();
            if (options.isEmpty()) {
                continue;
            }
            BigDecimal best = options.get(0).totalSaving();
            if (best != null && best.signum() > 0) {
                maxSaving = maxSaving.add(best);
            }
            suggestions.add(new GenericSuggestion(line.getDrugId(), drug.label(), line.getQuantity(), drug.price(),
                    drug.isWithdrawn(), options));
        }
        return new GenericsReport(p.getId(), suggestions, maxSaving.setScale(3, RoundingMode.HALF_UP));
    }

    private static boolean isCheaper(RemoteDtos.Drug candidate, RemoteDtos.Drug prescribed) {
        return candidate.price() != null && prescribed.price() != null && candidate.price().compareTo(prescribed.price()) < 0;
    }

    private static GenericOption option(RemoteDtos.Drug e, RemoteDtos.Drug prescribed, int quantity) {
        BigDecimal perUnit = e.price() != null && prescribed.price() != null ? prescribed.price().subtract(e.price()) : null;
        BigDecimal total = perUnit == null ? null : perUnit.multiply(BigDecimal.valueOf(quantity)).setScale(3, RoundingMode.HALF_UP);
        return new GenericOption(e.id(), e.label(), e.price(), perUnit, total);
    }

    // ================================================================ 3) Disponibilité (stock + pharmacy + drug-catalog)

    public record AlternativePharmacy(long pharmacyId, String name, String city, String phone, int available) {
    }

    public record LineAvailability(long drugId, String drugName, int remainingToServe, int availableAtTarget,
                                   boolean servedByTarget, List<AlternativePharmacy> alternatives) {
    }

    public record Availability(long prescriptionId, long targetPharmacyId, String targetPharmacyName,
                               boolean fullyAvailableAtTarget, int linesAvailable, int linesTotal,
                               List<LineAvailability> lines, String advice) {
    }

    /**
     * Où le patient peut-il se procurer son ordonnance ?
     * <ol>
     *     <li>stock-service : stock de la pharmacie destinataire (une seule requête) ;</li>
     *     <li>pour chaque ligne non servie : stock-service donne les pharmacies qui ont assez d'unités ;</li>
     *     <li>pharmacy-service : nom, ville et téléphone de ces pharmacies (et de la pharmacie destinataire) ;</li>
     *     <li>drug-catalog-service : nom à jour du médicament.</li>
     * </ol>
     * Seules les quantités encore à servir (non réservées) sont recherchées.
     */
    public Availability availability(long prescriptionId, String patientKeycloakId) {
        Prescription p = prescriptions.getFor(prescriptionId, patientKeycloakId);
        long target = p.getPharmacyId();

        Map<Long, RemoteDtos.StockItem> targetStock = remote.get(STOCK, () -> stocks.stockOfPharmacy(target)).stream()
                .collect(Collectors.toMap(RemoteDtos.StockItem::drugId, Function.identity(), (a, b) -> a));
        Map<Long, Optional<RemoteDtos.Pharmacy>> pharmacyCache = new HashMap<>();
        String targetName = pharmacy(target, pharmacyCache).map(RemoteDtos.Pharmacy::name).orElse("Pharmacie " + target);

        List<LineAvailability> lines = new ArrayList<>();
        int served = 0;
        for (PrescriptionLine line : p.getLines()) {
            int needed = line.remaining();
            String name = remote.find(DRUG_CATALOG, () -> drugs.getDrug(line.getDrugId()))
                    .map(RemoteDtos.Drug::label).orElse(line.getDrugName());
            int atTarget = Optional.ofNullable(targetStock.get(line.getDrugId())).map(RemoteDtos.StockItem::available).orElse(0);
            boolean ok = needed == 0 || atTarget >= needed;
            List<AlternativePharmacy> alternatives = List.of();
            if (ok) {
                served++;
            } else {
                alternatives = remote.get(STOCK, () -> stocks.pharmaciesHaving(line.getDrugId(), needed)).stream()
                        .filter(s -> s.pharmacyId() != null && s.pharmacyId() != target)
                        .sorted(Comparator.comparingInt(RemoteDtos.StockItem::available).reversed())
                        .limit(5)
                        .map(s -> {
                            Optional<RemoteDtos.Pharmacy> ph = pharmacy(s.pharmacyId(), pharmacyCache);
                            return new AlternativePharmacy(s.pharmacyId(),
                                    ph.map(RemoteDtos.Pharmacy::name).orElse("Pharmacie " + s.pharmacyId()),
                                    ph.map(RemoteDtos.Pharmacy::city).orElse(null),
                                    ph.map(RemoteDtos.Pharmacy::phone).orElse(null),
                                    s.available());
                        })
                        .toList();
            }
            lines.add(new LineAvailability(line.getDrugId(), name, needed, atTarget, ok, alternatives));
        }
        boolean full = served == lines.size();
        return new Availability(p.getId(), target, targetName, full, served, lines.size(), lines, advice(full, lines));
    }

    private Optional<RemoteDtos.Pharmacy> pharmacy(long id, Map<Long, Optional<RemoteDtos.Pharmacy>> cache) {
        return cache.computeIfAbsent(id, k -> remote.find(PHARMACY, () -> pharmacies.getPharmacy(k)));
    }

    private static String advice(boolean full, List<LineAvailability> lines) {
        if (full) {
            return "Toute l'ordonnance est disponible dans votre pharmacie : vous pouvez réserver.";
        }
        Map<Long, Integer> coverage = new LinkedHashMap<>();
        long missing = lines.stream().filter(l -> !l.servedByTarget()).count();
        lines.stream().filter(l -> !l.servedByTarget())
                .flatMap(l -> l.alternatives().stream())
                .forEach(a -> coverage.merge(a.pharmacyId(), 1, Integer::sum));
        Optional<Map.Entry<Long, Integer>> best = coverage.entrySet().stream().max(Map.Entry.comparingByValue());
        if (best.isEmpty()) {
            return missing + " médicament(s) introuvable(s) en quantité suffisante : créez une alerte de retour en stock.";
        }
        String bestName = lines.stream().flatMap(l -> l.alternatives().stream())
                .filter(a -> a.pharmacyId() == best.get().getKey()).map(AlternativePharmacy::name).findFirst().orElse("");
        return best.get().getValue() == missing
                ? "Les médicaments manquants sont tous disponibles chez " + bestName + "."
                : missing + " médicament(s) manquant(s) : " + bestName + " en couvre " + best.get().getValue() + ".";
    }
}
