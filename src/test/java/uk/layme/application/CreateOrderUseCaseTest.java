package uk.layme.application;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestTemplate;
import org.junit.jupiter.api.Timeout;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceAccessMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.mockito.Mock;
import org.mockito.ArgumentCaptor;
import org.mockito.Captor;
import org.mockito.InjectMocks;
import org.mockito.junit.jupiter.MockitoExtension;
import uk.layme.domain.Order;
import uk.layme.infrastructure.NotificationGateway;
import uk.layme.infrastructure.OrderRepository;

import java.util.concurrent.Executors;
import java.util.concurrent.StructuredTaskScope;
import java.util.concurrent.TimeUnit;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.AssertionsForClassTypes.assertThatThrownBy;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.inOrder;

@ExtendWith(MockitoExtension.class)
@Execution(ExecutionMode.CONCURRENT)
@ResourceLock(value = "database", mode = ResourceAccessMode.READ)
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

    @Test
    void shouldRunWithVirtualThread() throws Exception {
        try (var executor = Executors.newVirtualThreadPerTaskExecutor()) {
            var future = executor.submit(() -> {
                useCase.execute("CUST-123", 150.50);
                return "OK";
            });
            assertThat(future.get()).isEqualTo("OK");
        }
    }

    @Test
    void shouldMatchOrderPattern() {
        var result = useCase.execute("CUST-123", 150.50);

        var order = assertInstanceOf(Order.class, result);
        assertThat(order.customerId()).isEqualTo("CUST-123");
        assertThat(order.totalAmount()).isEqualTo(150.50);
    }

    @Test
    @Timeout(value = 100, unit = TimeUnit.MILLISECONDS)
    void shouldExecuteFast() {
        useCase.execute("CUST-FAST", 50.00);
    }

    // JUnit 6 - Structured Concurrency with --enable-preview in maven/surefire-plugin
    @Test
    @SuppressWarnings("preview")
    void shouldHandleMultipleOrdersConcurrently() throws Exception {
        try (var scope = new StructuredTaskScope.ShutdownOnFailure()) {
            var task1 = scope.fork(() -> useCase.execute("CUST-1", 100.0));
            var task2 = scope.fork(() -> useCase.execute("CUST-2", 200.0));

            scope.join();
            scope.throwIfFailed();

            assertThat(task1.get()).isNotNull();
            assertThat(task2.get()).isNotNull();
        }
    }

    // JUnit 6 - Record source para parametrizados
    record OrderTestCase(String customerId, double amount, boolean shouldFail) {}

    @ParameterizedTest
    @MethodSource("orderTestCases")
    void shouldValidateOrders(OrderTestCase testCase) {
        if (testCase.shouldFail()) {
            assertThatThrownBy(() -> useCase.execute(testCase.customerId(), testCase.amount()))
                    .isInstanceOf(IllegalArgumentException.class);
        } else {
            assertDoesNotThrow(() -> useCase.execute(testCase.customerId(), testCase.amount()));
        }
    }

    static Stream<OrderTestCase> orderTestCases() {
        return Stream.of(
                new OrderTestCase("CUST-1", 100.0, false),
                new OrderTestCase("CUST-2", -50.0, true)
        );
    }

    @TestTemplate
    @ExtendWith(MultipleOrdersContextProvider.class)
    void shouldProcessMultipleOrders(OrderContext context) {
        context.orders().forEach(order -> {
            useCase.execute(order.customerId(), order.amount());
            verify(orderRepository).save(argThat(o -> o.customerId().equals(order.customerId())));
        });
    }

    // JUnit 6 - Pattern matching en assertions
    @Test
    void shouldValidateOrderStatus() {
        var order = useCase.execute("CUST-123", 150.50);

        var status = switch (order) {
            case Order(var id, _, var amount) when amount > 100 -> "HIGH_VALUE";
            case Order(var id, _, var amount) when amount > 50 -> "MEDIUM_VALUE";
            default -> "LOW_VALUE";
        };

        assertThat(status).isEqualTo("HIGH_VALUE");
    }

    // JUnit 6 - Text blocks en nombres
    @Test
    @DisplayName("""
    Given: A customer with ID CUST-123
    When: Creating an order with amount 150.50
    Then: Should save order and send notification
    """)
    void shouldCreateOrderWithTextBlockDescription() {
        useCase.execute("CUST-123", 150.50);
        verify(orderRepository).save(any(Order.class));
    }
}
