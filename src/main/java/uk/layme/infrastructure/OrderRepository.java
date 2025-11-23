package uk.layme.infrastructure;

import uk.layme.domain.Order;

public interface OrderRepository {
    void save(Order order);
}
