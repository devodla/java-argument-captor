package uk.layme.application;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.ArgumentCaptor;
import org.mockito.Captor;
import org.mockito.InjectMocks;
import org.mockito.junit.jupiter.MockitoExtension;
import uk.layme.domain.Order;
import uk.layme.infrastructure.NotificationGateway;
import uk.layme.infrastructure.OrderRepository;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.inOrder;

@ExtendWith(MockitoExtension.class)
public class CreateOrderUseCaseTest {

    @Mock
    private OrderRepository orderRepository;

    @Mock
    private NotificationGateway notificationGateway;

    @InjectMocks
    private CreateOrderUseCase useCase;

    @Captor
    private ArgumentCaptor<Order> orderCaptor;

    @Test
    void shouldSaveOrderAndSendNotificationWithCorrectData() {
        // Act
        useCase.execute("CUST-123", 150.50);

        // Assert
        verify(orderRepository).save(orderCaptor.capture());
        Order savedOrder = orderCaptor.getValue();

        assertThat(savedOrder)
                .satisfies(order -> {
                    assertThat(order.customerId()).isEqualTo("CUST-123");
                    assertThat(order.totalAmount()).isEqualTo(150.50);
                    assertThat(order.orderId()).startsWith("ORD-");
                });

        verify(notificationGateway).sendOrderConfirmation(savedOrder);
    }

    @Test
    void shouldCaptureMultipleOrdersWhenCalledMultipleTimes() {
        // Act
        useCase.execute("CUST-1", 100.00);
        useCase.execute("CUST-2", 200.00);
        useCase.execute("CUST-3", 300.00);

        // Assert
        verify(orderRepository, times(3)).save(orderCaptor.capture());
        var capturedOrders = orderCaptor.getAllValues();

        assertThat(capturedOrders)
                .hasSize(3)
                .extracting(Order::customerId)
                .containsExactly("CUST-1", "CUST-2", "CUST-3");

        assertThat(capturedOrders)
                .extracting(Order::totalAmount)
                .containsExactly(100.00, 200.00, 300.00);
    }

    @Test
    void shouldVerifyNotificationIsCalledAfterRepositorySave() {
        // Arrange
        var inOrder = inOrder(orderRepository, notificationGateway);

        // Act
        useCase.execute("CUST-456", 250.00);

        // Assert
        inOrder.verify(orderRepository).save(orderCaptor.capture());
        inOrder.verify(notificationGateway).sendOrderConfirmation(orderCaptor.capture());

        assertThat(orderCaptor.getValue())
                .extracting(Order::customerId, Order::totalAmount)
                .containsExactly("CUST-456", 250.00);
    }

    @Test
    void shouldCaptureOrderUsingSpecificMatchers() {
        // Act
        useCase.execute("CUST-789", 999.99);

        // Assert
        verify(orderRepository).save(argThat(order ->
            order.customerId().equals("CUST-789") &&
                    order.totalAmount() > 500
        ));

        verify(orderRepository).save(orderCaptor.capture());
        assertThat(orderCaptor.getValue().orderId())
                .matches("ORD-\\d+");
    }
}
