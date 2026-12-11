package tn.esprit.atelier3.candidature.producer;

import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.stereotype.Component;

@Component
public class ApplicationEventProducer {

    private final RabbitTemplate rabbitTemplate;

    public ApplicationEventProducer(RabbitTemplate rabbitTemplate) {
        this.rabbitTemplate = rabbitTemplate;
    }

    public void candidatureRecue(String message) {
        rabbitTemplate.convertAndSend("applicationQueue", message);
        System.out.println("Notification de candidature envoyée à RabbitMQ : " + message);
    }

    public void decisionRendue(String message) {
        rabbitTemplate.convertAndSend("applicationDecisionQueue", message);
        System.out.println("Notification de décision envoyée à RabbitMQ : " + message);
    }
}
