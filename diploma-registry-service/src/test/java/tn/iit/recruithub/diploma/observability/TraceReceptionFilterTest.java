package tn.iit.recruithub.diploma.observability;

import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.mock.web.MockFilterChain;

import static org.junit.jupiter.api.Assertions.assertEquals;

class TraceReceptionFilterTest {
    @Test
    void recordsThatAnIncomingTraceContextReachedTheRegistry() throws Exception {
        var registry = new SimpleMeterRegistry();
        var filter = new TraceReceptionFilter(registry);
        var request = new MockHttpServletRequest();
        request.addHeader("traceparent", "00-4bf92f3577b34da6a3ce929d0e0e4736-00f067aa0ba902b7-01");

        filter.doFilter(request, new MockHttpServletResponse(), new MockFilterChain());

        assertEquals(1.0, registry.get("recruithub.trace.context.received").counter().count());
    }
}
