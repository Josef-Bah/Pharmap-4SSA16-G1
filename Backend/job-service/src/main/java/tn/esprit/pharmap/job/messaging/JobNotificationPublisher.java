package tn.esprit.pharmap.job.messaging;

import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.MessageDeliveryMode;
import org.springframework.amqp.core.MessageProperties;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;

@Component
public class JobNotificationPublisher {

    private final RabbitTemplate rabbit;

    public JobNotificationPublisher(RabbitTemplate rabbit) {
        this.rabbit = rabbit;
    }

    public void publishNewJob(String jobName) {
        String body = "Nouvelle offre disponible : " + jobName;
        MessageProperties properties = new MessageProperties();
        properties.setContentType(MessageProperties.CONTENT_TYPE_TEXT_PLAIN);
        properties.setContentEncoding(StandardCharsets.UTF_8.name());
        properties.setDeliveryMode(MessageDeliveryMode.PERSISTENT);
        rabbit.send("", JobRabbitConfig.JOB_QUEUE,
                new Message(body.getBytes(StandardCharsets.UTF_8), properties));
    }
}
