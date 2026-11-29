package com.example.shoppingcart.notifications;

import java.util.UUID;

public record NotificationDelivery(
    UUID id, String eventType, String aggregateType, UUID aggregateId) {}
