package uk.layme.domain;

public record Order(
        String orderId,
        String customerId,
        double totalAmount
) {
    public Order {
        if (totalAmount <= 0) {
            throw new IllegalArgumentException("Total amount must be positive");
        }
        if (customerId == null || customerId.isBlank()) {
            throw new IllegalArgumentException("Customer ID cannot be empty");
        }
    }
}
