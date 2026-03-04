package com.walmart.orderservice.kafka;

import com.walmart.orderservice.event.OrderConfirmedEvent;
import com.walmart.orderservice.event.OrderFailedEvent;
import com.walmart.orderservice.model.OrderStatus;
import com.walmart.orderservice.service.OrderService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@RequiredArgsConstructor
public class OrderEventConsumer {

    private final OrderService orderService;

    @KafkaListener(
            topics = "${kafka.topics.order-confirmed}",
            groupId = "${spring.kafka.consumer.group-id}",
            containerFactory = "confirmedKafkaListenerContainerFactory"
    )
    public void handleOrderConfirmed(OrderConfirmedEvent event) {
        log.info("Received OrderConfirmedEvent for orderId: {}", event.getOrderId());
        orderService.updateOrderStatus(event.getOrderId(), OrderStatus.CONFIRMED);
    }

    @KafkaListener(
            topics = "${kafka.topics.order-failed}",
            groupId = "${spring.kafka.consumer.group-id}",
            containerFactory = "failedKafkaListenerContainerFactory"
    )
    public void handleOrderFailed(OrderFailedEvent event) {
        log.info("Received OrderFailedEvent for orderId: {}", event.getOrderId());
        orderService.updateOrderStatus(event.getOrderId(), OrderStatus.FAILED);
    }
}
