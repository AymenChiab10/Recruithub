package tn.iit.recruithub.matching.grpc;

import io.grpc.Metadata;
import io.grpc.ServerCall;
import io.grpc.ServerCallHandler;
import io.micrometer.tracing.Span;
import io.micrometer.tracing.Tracer;
import io.micrometer.tracing.propagation.Propagator;
import org.junit.jupiter.api.Test;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class TraceGrpcServerInterceptorTest {
    @Test
    @SuppressWarnings({"rawtypes", "unchecked"})
    void extractsIncomingTraceAndCreatesAChildSpan() {
        var tracer = mock(Tracer.class);
        var propagator = mock(Propagator.class);
        var builder = mock(Span.Builder.class);
        var span = mock(Span.class);
        var scope = mock(Tracer.SpanInScope.class);
        var call = mock(ServerCall.class);
        var method = mock(io.grpc.MethodDescriptor.class);
        when(call.getMethodDescriptor()).thenReturn(method);
        when(method.getFullMethodName()).thenReturn("matching.Matching/CalculateScore");
        when(builder.name(anyString())).thenReturn(builder);
        when(builder.start()).thenReturn(span);
        when(tracer.withSpan(span)).thenReturn(scope);
        doReturn(builder).when(propagator).extract(any(Metadata.class), any(Propagator.Getter.class));
        ServerCallHandler handler = (ignoredCall, ignoredHeaders) -> new ServerCall.Listener() { };

        Metadata headers = new Metadata();
        headers.put(Metadata.Key.of("traceparent", Metadata.ASCII_STRING_MARSHALLER),
                "00-4bf92f3577b34da6a3ce929d0e0e4736-00f067aa0ba902b7-01");
        var listener = new TraceGrpcServerInterceptor(tracer, propagator)
                .interceptCall(call, headers, handler);
        listener.onComplete();

        verify(propagator).extract(any(Metadata.class), any(Propagator.Getter.class));
        verify(builder).start();
        verify(span).end();
    }
}
