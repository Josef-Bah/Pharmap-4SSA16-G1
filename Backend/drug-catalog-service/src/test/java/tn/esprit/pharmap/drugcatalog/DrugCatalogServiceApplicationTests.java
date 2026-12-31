package tn.esprit.pharmap.drugcatalog;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;
import tn.esprit.pharmap.drugcatalog.actuator.DrugCatalogHealthIndicator;
import tn.esprit.pharmap.drugcatalog.dto.CategoryRequest;
import tn.esprit.pharmap.drugcatalog.dto.CategoryResponse;
import tn.esprit.pharmap.drugcatalog.dto.DrugRequest;
import tn.esprit.pharmap.drugcatalog.dto.DrugResponse;
import tn.esprit.pharmap.drugcatalog.entity.DrugStatus;
import tn.esprit.pharmap.drugcatalog.repository.CategoryRepository;
import tn.esprit.pharmap.drugcatalog.repository.DrugRepository;
import tn.esprit.pharmap.drugcatalog.repository.EquivalenceRepository;
import tn.esprit.pharmap.drugcatalog.service.CategoryService;
import tn.esprit.pharmap.drugcatalog.service.DrugService;

import java.math.BigDecimal;
import java.util.List;
import java.util.NoSuchElementException;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@Transactional
class DrugCatalogServiceApplicationTests {

    @Autowired
    private CategoryService categoryService;

    @Autowired
    private DrugService drugService;

    @Autowired
    private CategoryRepository categoryRepository;

    @Autowired
    private DrugRepository drugRepository;

    @Autowired
    private EquivalenceRepository equivalenceRepository;

    @Autowired
    private DrugCatalogHealthIndicator healthIndicator;

    @BeforeEach
    void setUp() {
        equivalenceRepository.deleteAll();
        drugRepository.deleteAll();
        categoryRepository.deleteAll();
    }

    @Test
    @DisplayName("Context loads and health indicator is UP")
    void contextLoadsAndHealthUp() {
        var health = healthIndicator.health();
        assertEquals("UP", health.getStatus().getCode());
        assertTrue(health.getDetails().containsKey("service"));
    }

    @Test
    @DisplayName("CRUD Category: create, find, update, delete")
    void testCategoryCrud() {
        // Create
        CategoryResponse cat = categoryService.create(new CategoryRequest("Antalgiques"));
        assertNotNull(cat.id());
        assertEquals("Antalgiques", cat.name());

        // Find by ID
        CategoryResponse found = categoryService.findById(cat.id());
        assertEquals(cat.id(), found.id());

        // Update
        CategoryResponse updated = categoryService.update(cat.id(), new CategoryRequest("Antalgiques & Antipyrétiques"));
        assertEquals("Antalgiques & Antipyrétiques", updated.name());

        // Delete
        categoryService.delete(cat.id());
        assertThrows(NoSuchElementException.class, () -> categoryService.findById(cat.id()));
    }

    @Test
    @DisplayName("CRUD Drug: create, search, update, withdraw, delete")
    void testDrugCrudAndWithdrawal() {
        // 1. Create Category
        CategoryResponse cat = categoryService.create(new CategoryRequest("Antalgiques"));

        // 2. Create Drug
        DrugRequest dolipraneReq = new DrugRequest(
                "Doliprane",
                "Paracétamol",
                "Comprimé",
                "1000mg",
                "Sanofi",
                false,
                new BigDecimal("4.500"),
                cat.id()
        );
        DrugResponse doliprane = drugService.create(dolipraneReq);
        assertNotNull(doliprane.id());
        assertEquals("Doliprane", doliprane.brandName());
        assertEquals(DrugStatus.AVAILABLE, doliprane.status());

        // 3. Search by keyword
        List<DrugResponse> searchResults = drugService.search("Paracétamol", null);
        assertEquals(1, searchResults.size());
        assertEquals("Doliprane", searchResults.get(0).brandName());

        // 4. Update
        DrugRequest updateReq = new DrugRequest(
                "Doliprane",
                "Paracétamol",
                "Comprimé",
                "1000mg",
                "Sanofi",
                false,
                new BigDecimal("4.800"),
                cat.id()
        );
        DrugResponse updated = drugService.update(doliprane.id(), updateReq);
        assertEquals(new BigDecimal("4.800"), updated.price());

        // 5. Withdraw from market (Slide 13)
        DrugResponse withdrawn = drugService.withdraw(doliprane.id());
        assertEquals(DrugStatus.WITHDRAWN, withdrawn.status());

        // 6. Delete
        drugService.delete(doliprane.id());
        assertThrows(NoSuchElementException.class, () -> drugService.findById(doliprane.id()));
    }

    @Test
    @DisplayName("Equivalences: link generic and reference drug")
    void testDrugEquivalences() {
        CategoryResponse cat = categoryService.create(new CategoryRequest("Antibiotiques"));

        DrugResponse augmentin = drugService.create(new DrugRequest(
                "Augmentin", "Amoxicilline + Acide Clavulanique", "Poudre suspension", "1g", "GSK", true, new BigDecimal("12.000"), cat.id()
        ));

        DrugResponse amoclan = drugService.create(new DrugRequest(
                "Amoclan", "Amoxicilline + Acide Clavulanique", "Poudre suspension", "1g", "Hikma", true, new BigDecimal("9.500"), cat.id()
        ));

        // Add equivalence
        drugService.addEquivalence(augmentin.id(), amoclan.id());

        // Check bidirectional retrieval
        List<DrugResponse> equivalentsOfAugmentin = drugService.findEquivalents(augmentin.id());
        assertEquals(1, equivalentsOfAugmentin.size());
        assertEquals(amoclan.id(), equivalentsOfAugmentin.get(0).id());

        List<DrugResponse> equivalentsOfAmoclan = drugService.findEquivalents(amoclan.id());
        assertEquals(1, equivalentsOfAmoclan.size());
        assertEquals(augmentin.id(), equivalentsOfAmoclan.get(0).id());
    }
}
