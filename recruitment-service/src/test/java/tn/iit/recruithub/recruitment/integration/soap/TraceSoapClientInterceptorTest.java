package tn.iit.recruithub.recruitment.integration.soap;

import io.micrometer.tracing.Span;
import io.micrometer.tracing.TraceContext;
import io.micrometer.tracing.Tracer;
import io.micrometer.tracing.propagation.Propagator;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.ws.context.MessageContext;
import org.springframework.ws.transport.HeadersAwareSenderWebServiceConnection;
import org.springframework.ws.transport.context.TransportContext;
import org.springframework.ws.transport.context.TransportContextHolder;

import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.any;

class TraceSoapClientInterceptorTest {
    @AfterEach
    void clearTransport() { TransportContextHolder.setTransportContext(null); }

    @Test
    void injectsTheCurrentTraceIntoTheSoapHttpRequest() throws Exception {
        Tracer tracer = mock(Tracer.class);
        Span span = mock(Span.class);
        TraceContext traceContext = mock(TraceContext.class);
        Propagator propagator = mock(Propagator.class);
        TransportContext transport = mock(TransportContext.class);
        HeadersAwareSenderWebServiceConnection connection = mock(HeadersAwareSenderWebServiceConnection.class);
        when(tracer.currentSpan()).thenReturn(span);
        when(span.context()).thenReturn(traceContext);
        when(transport.getConnection()).thenReturn(connection);
        TransportContextHolder.setTransportContext(transport);
        doAnswer(invocation -> {
            Propagator.Setter<HeadersAwareSenderWebServiceConnection> setter = invocation.getArgument(2);
            setter.set(connection, "traceparent", "00-4bf92f3577b34da6a3ce929d0e0e4736-00f067aa0ba902b7-01");
            return null;
        }).when(propagator).inject(eq(traceContext), eq(connection), any());

        TraceSoapClientInterceptor interceptor = new TraceSoapClientInterceptor(tracer, propagator);
        assertTrue(interceptor.handleRequest(mock(MessageContext.class)));
        org.mockito.Mockito.verify(connection).addRequestHeader("traceparent",
                "00-4bf92f3577b34da6a3ce929d0e0e4736-00f067aa0ba902b7-01");
    }
}
