package uk.layme.application;

import java.util.List;

record OrderContext(List<OrderData> orders) {
    record OrderData(String customerId, double amount) {}
}
