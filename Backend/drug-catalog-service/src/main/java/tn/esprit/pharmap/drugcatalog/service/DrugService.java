package tn.esprit.pharmap.drugcatalog.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tn.esprit.pharmap.drugcatalog.dto.DrugRequest;
import tn.esprit.pharmap.drugcatalog.dto.DrugResponse;
import tn.esprit.pharmap.drugcatalog.entity.DrugStatus;
import tn.esprit.pharmap.drugcatalog.entity.Category;
import tn.esprit.pharmap.drugcatalog.entity.Drug;
import tn.esprit.pharmap.drugcatalog.entity.Equivalence;
import tn.esprit.pharmap.drugcatalog.event.DrugEventOutbox;
import tn.esprit.pharmap.drugcatalog.event.PharmapEvent;
import tn.esprit.pharmap.drugcatalog.repository.CategoryRepository;
import tn.esprit.pharmap.drugcatalog.repository.DrugRepository;
import tn.esprit.pharmap.drugcatalog.repository.EquivalenceRepository;

import java.util.*;

@Service
@RequiredArgsConstructor
@Slf4j
public class DrugService {

    private final DrugRepository drugRepository;
    private final CategoryRepository categoryRepository;
    private final EquivalenceRepository equivalenceRepository;
    private final DrugEventOutbox drugEventOutbox;

    @Transactional(readOnly = true)
    public List<DrugResponse> search(String search, Long categoryId) {
        String query = (search != null && !search.isBlank()) ? search.trim() : null;
        return drugRepository.searchDrugs(query, categoryId)
                .stream()
                .map(this::toResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public DrugResponse findById(Long id) {
        return toResponse(findEntityById(id));
    }

    @Transactional(readOnly = true)
    public Drug findEntityById(Long id) {
        return drugRepository.findById(id)
                .orElseThrow(() -> new NoSuchElementException("Drug not found with id: " + id));
    }

    @Transactional(readOnly = true)
    public List<DrugResponse> findEquivalents(Long drugId) {
        // verify source drug exists
        findEntityById(drugId);

        List<Equivalence> equivalences = equivalenceRepository.findEquivalencesForDrug(drugId);
        Set<Long> targetIds = new HashSet<>();
        for (Equivalence eq : equivalences) {
            if (eq.getDrugId().equals(drugId)) {
                targetIds.add(eq.getEquivalentDrugId());
            } else {
                targetIds.add(eq.getDrugId());
            }
        }

        if (targetIds.isEmpty()) {
            return Collections.emptyList();
        }

        return drugRepository.findAllById(targetIds).stream()
                .map(this::toResponse)
                .toList();
    }

    @Transactional
    public DrugResponse create(DrugRequest req) {
        if (drugRepository.existsByBrandNameIgnoreCaseAndDosageIgnoreCase(req.brandName().trim(), req.dosage().trim())) {
            throw new IllegalArgumentException("A drug with brandName '" + req.brandName() + "' and dosage '" + req.dosage() + "' already exists");
        }

        Category category = null;
        if (req.categoryId() != null) {
            category = categoryRepository.findById(req.categoryId())
                    .orElseThrow(() -> new NoSuchElementException("Category not found with id: " + req.categoryId()));
        }

        Drug drug = Drug.builder()
                .brandName(req.brandName().trim())
                .dci(req.dci().trim())
                .form(req.form().trim())
                .dosage(req.dosage().trim())
                .laboratory(req.laboratory().trim())
                .requiresPrescription(req.requiresPrescription())
                .price(req.price())
                .status(DrugStatus.AVAILABLE)
                .category(category)
                .build();

        Drug saved = drugRepository.save(drug);
        log.info("Created drug: {} (id: {})", saved.getBrandName(), saved.getId());
        enqueueEvent("drug.created", saved, null);
        return toResponse(saved);
    }

    @Transactional
    public DrugResponse update(Long id, DrugRequest req) {
        Drug drug = findEntityById(id);
        var previousPrice = drug.getPrice();

        Category category = null;
        if (req.categoryId() != null) {
            category = categoryRepository.findById(req.categoryId())
                    .orElseThrow(() -> new NoSuchElementException("Category not found with id: " + req.categoryId()));
        }

        drug.setBrandName(req.brandName().trim());
        drug.setDci(req.dci().trim());
        drug.setForm(req.form().trim());
        drug.setDosage(req.dosage().trim());
        drug.setLaboratory(req.laboratory().trim());
        drug.setRequiresPrescription(req.requiresPrescription());
        drug.setPrice(req.price());
        drug.setCategory(category);

        Drug updated = drugRepository.save(drug);
        log.info("Updated drug id={}: {}", id, updated.getBrandName());
        if (previousPrice.compareTo(updated.getPrice()) != 0) {
            enqueueEvent("drug.price.changed", updated, previousPrice);
        }
        return toResponse(updated);
    }

    @Transactional
    public DrugResponse withdraw(Long id) {
        Drug drug = findEntityById(id);
        boolean wasAvailable = drug.getStatus() != DrugStatus.WITHDRAWN;
        drug.withdraw();
        Drug saved = drugRepository.save(drug);
        log.info("Drug id={} has been WITHDRAWN from market", id);

        if (wasAvailable) {
            enqueueEvent("drug.withdrawn", saved, null);
        }

        return toResponse(saved);
    }

    @Transactional
    public void delete(Long id) {
        Drug drug = findEntityById(id);
        drugRepository.delete(drug);
        log.info("Deleted drug id={}", id);
    }

    @Transactional
    public void addEquivalence(Long drugId, Long equivalentDrugId) {
        if (drugId.equals(equivalentDrugId)) {
            throw new IllegalArgumentException("A drug cannot be equivalent to itself");
        }
        // Verify both exist
        Drug drug = findEntityById(drugId);
        Drug equivalentDrug = findEntityById(equivalentDrugId);

        boolean exists = equivalenceRepository.existsByDrugIdAndEquivalentDrugId(drugId, equivalentDrugId)
                || equivalenceRepository.existsByDrugIdAndEquivalentDrugId(equivalentDrugId, drugId);

        if (exists) {
            throw new IllegalArgumentException("Equivalence already exists between drug " + drugId + " and " + equivalentDrugId);
        }

        Equivalence eq = Equivalence.builder()
                .drugId(drugId)
                .equivalentDrugId(equivalentDrugId)
                .build();
        equivalenceRepository.save(eq);
        log.info("Created equivalence between drug {} and {}", drugId, equivalentDrugId);
        PharmapEvent event = drugEventOutbox.newEvent(
                "drug.equivalence.declared",
                drug.getId(),
                drug.getBrandName(),
                drug.getDci(),
                null,
                null,
                equivalentDrug.getId(),
                equivalentDrug.getBrandName());
        drugEventOutbox.enqueue("drug.equivalence.declared", event);
    }

    private void enqueueEvent(String eventType, Drug drug, java.math.BigDecimal previousPrice) {
        PharmapEvent event = drugEventOutbox.newEvent(
                eventType,
                drug.getId(),
                drug.getBrandName(),
                drug.getDci(),
                previousPrice,
                drug.getPrice(),
                null,
                null);
        drugEventOutbox.enqueue(eventType, event);
    }

    private DrugResponse toResponse(Drug drug) {
        Long catId = drug.getCategory() != null ? drug.getCategory().getId() : null;
        String catName = drug.getCategory() != null ? drug.getCategory().getName() : null;

        return new DrugResponse(
                drug.getId(),
                drug.getBrandName(),
                drug.getDci(),
                drug.getForm(),
                drug.getDosage(),
                drug.getLaboratory(),
                drug.isRequiresPrescription(),
                drug.getPrice(),
                drug.getStatus(),
                catId,
                catName
        );
    }
}
