package com.walmart.notificationservice.kafka;

import com.walmart.notificationservice.event.OrderConfirmedEvent;
import com.walmart.notificationservice.event.OrderFailedEvent;
import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

@Slf4j
@Component
public class NotificationConsumer {

    @KafkaListener(
            topics = "${kafka.topics.order-confirmed}",
            groupId = "${spring.kafka.consumer.group-id}",
            containerFactory = "confirmedKafkaListenerContainerFactory"
    )
    public void handleOrderConfirmed(OrderConfirmedEvent event) {
        log.info("✅ ORDER CONFIRMED | OrderId: {} | Customer: {} | Your order is on its way!",
                event.getOrderId(), event.getCustomerId());
    }

    @KafkaListener(
            topics = "${kafka.topics.order-failed}",
            groupId = "${spring.kafka.consumer.group-id}",
            containerFactory = "failedKafkaListenerContainerFactory"
    )
    public void handleOrderFailed(OrderFailedEvent event) {
        log.info("❌ ORDER FAILED | OrderId: {} | Customer: {} | Sorry, the following items are out of stock: {}. " +
                        "A full refund will be processed within 3-5 business days.",
                event.getOrderId(), event.getCustomerId(), event.getFailedItems());
    }
}
