package com.walmart.inventoryservice.service;

import com.walmart.inventoryservice.event.*;
import com.walmart.inventoryservice.model.Inventory;
import com.walmart.inventoryservice.repository.InventoryRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

@Slf4j
@Service
@RequiredArgsConstructor
public class InventoryService {

    private final InventoryRepository inventoryRepository;
    private final KafkaTemplate<String, Object> kafkaTemplate;

    @Value("${kafka.topics.order-confirmed}")
    private String orderConfirmedTopic;

    @Value("${kafka.topics.order-failed}")
    private String orderFailedTopic;

    @Transactional
    public void processOrder(OrderPlacedEvent event) {
        log.info("Processing inventory for orderId: {}", event.getOrderId());

        List<String> failedItems = new ArrayList<>();

        // Check all items first (no-partial-deduction saga logic)
        for (OrderItem item : event.getItems()) {
            Optional<Inventory> inventoryOpt = inventoryRepository.findById(item.getProductId());
            if (inventoryOpt.isEmpty()) {
                log.warn("Product {} not found in inventory", item.getProductId());
                failedItems.add(item.getProductId());
            } else {
                Inventory inventory = inventoryOpt.get();
                if (inventory.getAvailableQuantity() < item.getQuantity()) {
                    log.warn("Insufficient stock for product {}. Required: {}, Available: {}",
                            item.getProductId(), item.getQuantity(), inventory.getAvailableQuantity());
                    failedItems.add(item.getProductId());
                }
            }
        }

        if (!failedItems.isEmpty()) {
            // Saga compensating action: publish failure, do NOT decrement anything
            publishOrderFailed(event, failedItems);
        } else {
            // All items available — decrement quantities atomically
            for (OrderItem item : event.getItems()) {
                Inventory inventory = inventoryRepository.findById(item.getProductId()).get();
                inventory.setAvailableQuantity(inventory.getAvailableQuantity() - item.getQuantity());
                inventoryRepository.save(inventory);
                log.info("Reserved {} units of product {}", item.getQuantity(), item.getProductId());
            }
            publishOrderConfirmed(event);
        }
    }

    private void publishOrderConfirmed(OrderPlacedEvent event) {
        OrderConfirmedEvent confirmedEvent = OrderConfirmedEvent.builder()
                .orderId(event.getOrderId())
                .customerId(event.getCustomerId())
                .status("CONFIRMED")
                .timestamp(Instant.now().toString())
                .build();

        kafkaTemplate.send(orderConfirmedTopic, event.getOrderId(), confirmedEvent);
        log.info("OrderConfirmedEvent published for orderId: {}", event.getOrderId());
    }

    private void publishOrderFailed(OrderPlacedEvent event, List<String> failedItems) {
        OrderFailedEvent failedEvent = OrderFailedEvent.builder()
                .orderId(event.getOrderId())
                .customerId(event.getCustomerId())
                .status("FAILED")
                .reason("OUT_OF_STOCK")
                .failedItems(failedItems)
                .timestamp(Instant.now().toString())
                .build();

        kafkaTemplate.send(orderFailedTopic, event.getOrderId(), failedEvent);
        log.info("OrderFailedEvent published for orderId: {} with failed items: {}", event.getOrderId(), failedItems);
    }
}
