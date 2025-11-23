package uk.layme.application;

import org.junit.jupiter.api.extension.*;

import java.util.List;
import java.util.stream.Stream;

public class MultipleOrdersContextProvider implements TestTemplateInvocationContextProvider {

    @Override
    public boolean supportsTestTemplate(ExtensionContext context) {
        return true;
    }

    @Override
    public Stream<TestTemplateInvocationContext> provideTestTemplateInvocationContexts(ExtensionContext context) {
        return Stream.of(
                invocationContext(new OrderContext(List.of(
                        new OrderContext.OrderData("CUST-1", 100.0),
                        new OrderContext.OrderData("CUST-2", 200.0)
                ))),
                invocationContext(new OrderContext(List.of(
                        new OrderContext.OrderData("CUST-3", 300.0)
                )))
        );
    }

    private TestTemplateInvocationContext invocationContext(OrderContext orderContext) {
        return new TestTemplateInvocationContext() {
            @Override
            public String getDisplayName(int invocationIndex) {
                return "Orders: " + orderContext.orders().size();
            }

            @Override
            public List<Extension> getAdditionalExtensions() {
                return List.of(new ParameterResolver() {
                    @Override
                    public boolean supportsParameter(ParameterContext parameterContext, ExtensionContext extensionContext) {
                        return parameterContext.getParameter().getType() == OrderContext.class;
                    }

                    @Override
                    public Object resolveParameter(ParameterContext parameterContext, ExtensionContext extensionContext) {
                        return orderContext;
                    }
                });
            }
        };
    }
}
