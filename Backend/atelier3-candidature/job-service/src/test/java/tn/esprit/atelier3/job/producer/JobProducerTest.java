package tn.esprit.atelier3.job.producer;

import org.junit.jupiter.api.Test;
import org.springframework.amqp.rabbit.core.RabbitTemplate;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

class JobProducerTest {

    @Test
    void publishesTextMessageToJobQueue() {
        RabbitTemplate rabbitTemplate = mock(RabbitTemplate.class);
        JobProducer producer = new JobProducer(rabbitTemplate);
        String message = "Nouvelle offre disponible : Développeur Java";

        producer.envoyerNotification(message);

        verify(rabbitTemplate).convertAndSend("jobQueue", message);
    }
}
