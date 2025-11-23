package uk.layme.application;

import uk.layme.domain.Order;
import uk.layme.infrastructure.NotificationGateway;
import uk.layme.infrastructure.OrderRepository;

public class CreateOrderUseCase {
    private final OrderRepository orderRepository;
    private final NotificationGateway notificationGateway;

    public CreateOrderUseCase(OrderRepository orderRepository,
                              NotificationGateway notificationGateway) {
        this.orderRepository = orderRepository;
        this.notificationGateway = notificationGateway;
    }

    public Order execute(String customerId, double amount) {
        Order order = new Order(
                generateOrderId(),
                customerId,
                amount
        );

        orderRepository.save(order);
        notificationGateway.sendOrderConfirmation(order);
        return order;
    }

    private String generateOrderId() {
        return "ORD-" + System.currentTimeMillis();
    }
}
