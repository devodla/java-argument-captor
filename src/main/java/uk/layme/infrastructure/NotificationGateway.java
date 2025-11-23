package uk.layme.infrastructure;

import uk.layme.domain.Order;

public interface NotificationGateway {
    void sendOrderConfirmation(Order order);
}
