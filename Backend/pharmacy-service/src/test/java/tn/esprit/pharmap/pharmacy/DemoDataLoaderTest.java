package tn.esprit.pharmap.pharmacy;

import org.junit.jupiter.api.Test;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.DefaultApplicationArguments;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import tn.esprit.pharmap.pharmacy.config.DemoDataLoader;
import tn.esprit.pharmap.pharmacy.repository.PharmacyRepository;
import tn.esprit.pharmap.pharmacy.service.PharmacyService;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(properties = {
        "pharmap.seed.enabled=true",
        // own in-memory database: never shares data with the other test contexts
        "spring.datasource.url=jdbc:h2:mem:pharmacyseed;MODE=MySQL;DB_CLOSE_DELAY=-1"})
class DemoDataLoaderTest {

    @Autowired PharmacyRepository repository;
    @Autowired PharmacyService service;
    @Autowired DemoDataLoader loader;
    @MockitoBean RabbitTemplate rabbitTemplate;

    @Test
    void seedsEightPharmaciesWithSomeoneOnDutyToday() {
        assertThat(repository.count()).isEqualTo(8);
        assertThat(service.onDuty(null)).isNotEmpty();
        assertThat(service.get(2L).openingHours()).hasSize(7); // 24/7 pharmacy
        assertThat(service.get(1L).openingHours()).hasSize(6); // closed on Sunday
        assertThat(service.nearby(36.8065, 10.1815, 10)).isNotEmpty();
    }

    @Test
    void seedingTwiceDoesNotDuplicateData() {
        loader.run(new DefaultApplicationArguments());
        assertThat(repository.count()).isEqualTo(8);
    }
}
