package tn.esprit.atelier3.candidature.producer;

import org.junit.jupiter.api.Test;
import org.springframework.amqp.rabbit.core.RabbitTemplate;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

class ApplicationEventProducerTest {

    @Test
    void publishesReceivedApplicationToItsQueue() {
        RabbitTemplate rabbitTemplate = mock(RabbitTemplate.class);
        ApplicationEventProducer producer = new ApplicationEventProducer(rabbitTemplate);
        String message = "Nouvelle candidature #4 reçue pour l'offre Java (candidat #2).";

        producer.candidatureRecue(message);

        verify(rabbitTemplate).convertAndSend("applicationQueue", message);
    }

    @Test
    void publishesDecisionToItsQueue() {
        RabbitTemplate rabbitTemplate = mock(RabbitTemplate.class);
        ApplicationEventProducer producer = new ApplicationEventProducer(rabbitTemplate);
        String message = "Décision ACCEPTED pour la candidature #4 du candidat #2 (offre #1).";

        producer.decisionRendue(message);

        verify(rabbitTemplate).convertAndSend("applicationDecisionQueue", message);
    }
}
