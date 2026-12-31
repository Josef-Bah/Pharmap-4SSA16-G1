package tn.esprit.pharmap.pharmacy.service;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import tn.esprit.pharmap.pharmacy.dto.PharmacyRequest;
import tn.esprit.pharmap.pharmacy.entity.Pharmacy;
import tn.esprit.pharmap.pharmacy.repository.PharmacyRepository;

import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PharmacyDirectoryServiceTest {

    @Mock
    private PharmacyRepository pharmacyRepository;

    @InjectMocks
    private PharmacyDirectoryService pharmacyDirectoryService;

    @Test
    void newlyRegisteredPharmacyIsActiveUnlessExplicitlyDisabled() {
        when(pharmacyRepository.save(any(Pharmacy.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        var result = pharmacyDirectoryService.create(
                new PharmacyRequest("Pharmacy", "Tunis", "Address", null, null));

        assertTrue(result.active());
    }
}
