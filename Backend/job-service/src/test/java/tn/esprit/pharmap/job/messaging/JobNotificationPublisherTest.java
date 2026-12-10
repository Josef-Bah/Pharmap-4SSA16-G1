package tn.esprit.pharmap.job.messaging;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.MessageDeliveryMode;
import org.springframework.amqp.rabbit.core.RabbitTemplate;

import java.nio.charset.StandardCharsets;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

class JobNotificationPublisherTest {

    @Test
    void publishesPersistentHumanReadableOfferNotificationToTheDurableQueue() {
        RabbitTemplate rabbit = mock(RabbitTemplate.class);
        JobNotificationPublisher publisher = new JobNotificationPublisher(rabbit);

        publisher.publishNewJob("Pharmacienne");

        ArgumentCaptor<Message> message = ArgumentCaptor.forClass(Message.class);
        verify(rabbit).send(eq(""), eq(JobRabbitConfig.JOB_QUEUE), message.capture());
        assertThat(new String(message.getValue().getBody(), StandardCharsets.UTF_8))
                .isEqualTo("Nouvelle offre disponible : Pharmacienne");
        assertThat(message.getValue().getMessageProperties().getDeliveryMode())
                .isEqualTo(MessageDeliveryMode.PERSISTENT);
    }
}
