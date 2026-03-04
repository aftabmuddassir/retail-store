package com.walmart.orderservice.event;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonIgnoreProperties(ignoreUnknown = true)
public class OrderFailedEvent {
    private String orderId;
    private String customerId;
    private String status;
    private String reason;
    private List<String> failedItems;
    private String timestamp;
}
