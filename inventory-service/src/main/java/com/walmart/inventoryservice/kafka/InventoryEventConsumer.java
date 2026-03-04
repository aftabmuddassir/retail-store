package com.walmart.inventoryservice.kafka;

import com.walmart.inventoryservice.event.OrderPlacedEvent;
import com.walmart.inventoryservice.service.InventoryService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

@Slf4j
@Component
@RequiredArgsConstructor
public class InventoryEventConsumer {

    private final InventoryService inventoryService;

    // Idempotency guard: prevent double-deduction on Kafka redeliveries
    private final Set<String> processedOrders = ConcurrentHashMap.newKeySet();

    @KafkaListener(
            topics = "${kafka.topics.order-placed}",
            groupId = "${spring.kafka.consumer.group-id}",
            containerFactory = "orderPlacedKafkaListenerContainerFactory"
    )
    public void handleOrderPlaced(OrderPlacedEvent event) {
        String orderId = event.getOrderId();

        if (processedOrders.contains(orderId)) {
            log.warn("Duplicate event detected, skipping orderId: {}", orderId);
            return;
        }

        log.info("Received OrderPlacedEvent for orderId: {}", orderId);
        processedOrders.add(orderId);

        try {
            inventoryService.processOrder(event);
        } catch (Exception e) {
            // Remove from processed set so it can be retried after DLT recovery if needed
            processedOrders.remove(orderId);
            log.error("Error processing order {}: {}", orderId, e.getMessage(), e);
            throw e;
        }
    }
}
