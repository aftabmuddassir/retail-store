package com.walmart.orderservice.dto;

import com.walmart.orderservice.model.OrderItem;
import lombok.Data;

import java.util.List;

@Data
public class PlaceOrderRequest {
    private String customerId;
    private List<OrderItem> items;
}
