package tn.iit.recruithub.diploma.observability;

import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

@Component
public class TraceReceptionFilter extends OncePerRequestFilter {
    private final Counter receivedTraceContexts;

    public TraceReceptionFilter(MeterRegistry registry) {
        receivedTraceContexts = Counter.builder("recruithub.trace.context.received")
                .description("Traceparent headers received by Diploma Registry")
                .register(registry);
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
                                    FilterChain filterChain) throws ServletException, IOException {
        if (request.getHeader("traceparent") != null) receivedTraceContexts.increment();
        filterChain.doFilter(request, response);
    }
}
