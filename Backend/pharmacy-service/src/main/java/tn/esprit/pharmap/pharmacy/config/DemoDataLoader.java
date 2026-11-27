package tn.esprit.pharmap.pharmacy.config;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import tn.esprit.pharmap.pharmacy.model.DutySchedule;
import tn.esprit.pharmap.pharmacy.model.OpeningHours;
import tn.esprit.pharmap.pharmacy.model.Pharmacy;
import tn.esprit.pharmap.pharmacy.repository.PharmacyRepository;

import java.time.Clock;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.temporal.TemporalAdjusters;
import java.util.ArrayList;
import java.util.List;

/**
 * Fills an EMPTY database with demonstration pharmacies (fictional names, real city coordinates)
 * so that the other services and the front-end have ids 1..8 to work with.
 * Disable with {@code SEED_DEMO_DATA=false}. Never touches a database that already has pharmacies.
 */
@Component
@ConditionalOnProperty(name = "pharmap.seed.enabled", havingValue = "true")
@RequiredArgsConstructor
@Slf4j
public class DemoDataLoader implements ApplicationRunner {

    private final PharmacyRepository repository;
    private final Clock clock;

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (repository.count() > 0) {
            return;
        }
        List<Pharmacy> pharmacies = List.of(
                pharmacy("Pharmacie Lafayette", "12 Avenue Habib Bourguiba", "Tunis", 36.7992, 10.1800, "71 340 001", "TN-PH-0001"),
                pharmacy("Pharmacie du Lac", "5 Rue du Lac Biwa, Les Berges du Lac", "Tunis", 36.8330, 10.2330, "71 960 002", "TN-PH-0002"),
                pharmacy("Pharmacie El Manar", "21 Rue Ibn Khaldoun", "Ariana", 36.8625, 10.1956, "71 710 003", "TN-PH-0003"),
                pharmacy("Pharmacie de la Marsa", "8 Avenue Habib Bourguiba", "La Marsa", 36.8782, 10.3247, "71 740 004", "TN-PH-0004"),
                pharmacy("Pharmacie Sfax Centre", "30 Rue Mongi Slim", "Sfax", 34.7406, 10.7603, "74 220 005", "TN-PH-0005"),
                pharmacy("Pharmacie Sousse Corniche", "14 Boulevard de la Corniche", "Sousse", 35.8256, 10.6084, "73 230 006", "TN-PH-0006"),
                pharmacy("Pharmacie Monastir", "3 Avenue de l'Environnement", "Monastir", 35.7643, 10.8113, "73 460 007", "TN-PH-0007"),
                pharmacy("Pharmacie Bizerte Port", "9 Rue Ibn Khaldoun", "Bizerte", 37.2744, 9.8739, "72 430 008", "TN-PH-0008"));

        for (int i = 0; i < pharmacies.size(); i++) {
            Pharmacy p = pharmacies.get(i);
            if (i == 1) { // pharmacy "du Lac" is open 24/7
                for (DayOfWeek day : DayOfWeek.values()) {
                    p.addOpeningHours(new OpeningHours(day, LocalTime.MIDNIGHT, LocalTime.of(23, 59)));
                }
            } else {
                for (DayOfWeek day : DayOfWeek.values()) {
                    if (day == DayOfWeek.SUNDAY) {
                        continue;
                    }
                    p.addOpeningHours(new OpeningHours(day, LocalTime.of(8, 30), LocalTime.of(19, 30)));
                }
            }
        }
        // Rotating weekly duty: two pharmacies per week, from this week on, so "on duty today" is never empty.
        LocalDate monday = LocalDate.now(clock).with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
        for (int week = 0; week < 6; week++) {
            for (int k = 0; k < 2; k++) {
                Pharmacy p = pharmacies.get((week * 2 + k) % pharmacies.size());
                p.addDutySchedule(new DutySchedule(monday.plusWeeks(week), monday.plusWeeks(week).plusDays(6)));
            }
        }
        repository.saveAll(new ArrayList<>(pharmacies));
        log.info("Demo data loaded: {} pharmacies", pharmacies.size());
    }

    private static Pharmacy pharmacy(String name, String address, String city, double lat, double lng,
                                     String phone, String license) {
        Pharmacy p = new Pharmacy();
        p.setName(name);
        p.setAddress(address);
        p.setCity(city);
        p.setLatitude(lat);
        p.setLongitude(lng);
        p.setPhone(phone);
        p.setLicenseNumber(license);
        return p;
    }
}
