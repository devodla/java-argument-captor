package uk.layme.domain;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThatThrownBy;

public class OrderValidationTest {

    @Test
    void shouldThrowExceptionWhenAmountIsNegative() {
        assertThatThrownBy(() -> new Order("ORD-1", "CUST-1", -10.0))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Total amount must be positive");
    }

    @Test
    void shouldThrowExceptionWhenAmountIsZero() {
        assertThatThrownBy(() -> new Order("ORD-1", "CUST-1", 0.0))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Total amount must be positive");
    }

    @Test
    void shouldThrowExceptionWhenCustomerIdIsNull() {
        assertThatThrownBy(() -> new Order("ORD-1", null, 100.0))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Customer ID cannot be empty");
    }

    @Test
    void shouldThrowExceptionWhenCustomerIdIsBlank() {
        assertThatThrownBy(() -> new Order("ORD-1", "   ", 100.0))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Customer ID cannot be empty");
    }
}
