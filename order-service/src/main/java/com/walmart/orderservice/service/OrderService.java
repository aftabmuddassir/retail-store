package com.walmart.orderservice.service;

import com.walmart.orderservice.dto.OrderResponse;
import com.walmart.orderservice.dto.PlaceOrderRequest;
import com.walmart.orderservice.dto.PlaceOrderResponse;
import com.walmart.orderservice.event.OrderPlacedEvent;
import com.walmart.orderservice.model.Order;
import com.walmart.orderservice.model.OrderStatus;
import com.walmart.orderservice.repository.OrderRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
public class OrderService {

    private final OrderRepository orderRepository;
    private final KafkaTemplate<String, Object> kafkaTemplate;

    @Value("${kafka.topics.order-placed}")
    private String orderPlacedTopic;

    public PlaceOrderResponse placeOrder(PlaceOrderRequest request) {
        String orderId = UUID.randomUUID().toString();

        Order order = Order.builder()
                .orderId(orderId)
                .customerId(request.getCustomerId())
                .status(OrderStatus.PLACED)
                .items(request.getItems())
                .createdAt(LocalDateTime.now())
                .updatedAt(LocalDateTime.now())
                .build();

        orderRepository.save(order);
        log.info("Order saved with id: {} for customer: {}", orderId, request.getCustomerId());

        OrderPlacedEvent event = OrderPlacedEvent.builder()
                .orderId(orderId)
                .customerId(request.getCustomerId())
                .items(request.getItems())
                .timestamp(Instant.now().toString())
                .build();

        kafkaTemplate.send(orderPlacedTopic, orderId, event);
        log.info("OrderPlacedEvent published for orderId: {}", orderId);

        return PlaceOrderResponse.builder()
                .orderId(orderId)
                .status("PLACED")
                .message("Order received. You will be notified once confirmed.")
                .build();
    }

    public OrderResponse getOrder(String orderId) {
        Order order = orderRepository.findById(orderId)
                .orElseThrow(() -> new RuntimeException("Order not found: " + orderId));

        List<OrderResponse.Item> items = order.getItems().stream()
                .map(i -> new OrderResponse.Item(i.getProductId(), i.getProductName(), i.getQuantity()))
                .toList();

        return OrderResponse.builder()
                .orderId(order.getOrderId())
                .customerId(order.getCustomerId())
                .status(order.getStatus().name())
                .items(items)
                .createdAt(order.getCreatedAt().toString())
                .updatedAt(order.getUpdatedAt().toString())
                .build();
    }

    public void updateOrderStatus(String orderId, OrderStatus status) {
        orderRepository.findById(orderId).ifPresentOrElse(order -> {
            order.setStatus(status);
            order.setUpdatedAt(LocalDateTime.now());
            orderRepository.save(order);
            log.info("Order {} status updated to {}", orderId, status);
        }, () -> log.warn("Order {} not found for status update", orderId));
    }
}
