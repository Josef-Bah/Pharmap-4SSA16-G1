package tn.esprit.pharmap.pharmacy.service;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tn.esprit.pharmap.pharmacy.dto.PharmacyRequest;
import tn.esprit.pharmap.pharmacy.dto.PharmacyResponse;
import tn.esprit.pharmap.pharmacy.entity.Pharmacy;
import tn.esprit.pharmap.pharmacy.repository.PharmacyRepository;

import java.util.List;
import java.util.NoSuchElementException;

@Service
@RequiredArgsConstructor
public class PharmacyDirectoryService {

    private final PharmacyRepository pharmacyRepository;

    @Transactional(readOnly = true)
    public List<PharmacyResponse> findActive(String city) {
        List<Pharmacy> pharmacies = city == null || city.isBlank()
                ? pharmacyRepository.findByActiveTrueOrderByNameAsc()
                : pharmacyRepository.findByCityIgnoreCaseAndActiveTrueOrderByNameAsc(city.trim());
        return pharmacies.stream().map(this::toResponse).toList();
    }

    @Transactional(readOnly = true)
    public PharmacyResponse findById(Long id) {
        return pharmacyRepository.findById(id)
                .map(this::toResponse)
                .orElseThrow(() -> new NoSuchElementException("Pharmacy not found with id: " + id));
    }

    @Transactional
    public PharmacyResponse create(PharmacyRequest request) {
        Pharmacy pharmacy = Pharmacy.builder()
                .name(request.name().trim())
                .city(request.city().trim())
                .address(request.address().trim())
                .phone(request.phone() == null ? null : request.phone().trim())
                .active(request.active() == null || request.active())
                .build();
        return toResponse(pharmacyRepository.save(pharmacy));
    }

    private PharmacyResponse toResponse(Pharmacy pharmacy) {
        return new PharmacyResponse(
                pharmacy.getId(),
                pharmacy.getName(),
                pharmacy.getCity(),
                pharmacy.getAddress(),
                pharmacy.getPhone(),
                pharmacy.isActive()
        );
    }
}
