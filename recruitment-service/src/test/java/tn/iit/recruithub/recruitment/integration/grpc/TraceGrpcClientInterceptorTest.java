package tn.iit.recruithub.recruitment.integration.grpc;

import io.grpc.CallOptions;
import io.grpc.Channel;
import io.grpc.ClientCall;
import io.grpc.Metadata;
import io.grpc.MethodDescriptor;
import io.micrometer.tracing.Span;
import io.micrometer.tracing.TraceContext;
import io.micrometer.tracing.Tracer;
import io.micrometer.tracing.propagation.Propagator;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.mockito.ArgumentMatchers.eq;

class TraceGrpcClientInterceptorTest {
    @Test
    @SuppressWarnings({"rawtypes", "unchecked"})
    void injectsTheCurrentTraceIntoGrpcMetadata() {
        var tracer = mock(Tracer.class);
        var span = mock(Span.class);
        TraceContext context = mock(TraceContext.class);
        var propagator = mock(Propagator.class);
        var channel = mock(Channel.class);
        var call = mock(ClientCall.class);
        var method = mock(MethodDescriptor.class);
        when(tracer.currentSpan()).thenReturn(span);
        when(span.context()).thenReturn(context);
        when(channel.newCall(method, CallOptions.DEFAULT)).thenReturn(call);
        doAnswer(invocation -> {
            Propagator.Setter<Metadata> setter = invocation.getArgument(2);
            Metadata metadata = invocation.getArgument(1);
            setter.set(metadata, "traceparent", "00-4bf92f3577b34da6a3ce929d0e0e4736-00f067aa0ba902b7-01");
            return null;
        }).when(propagator).inject(eq(context), org.mockito.ArgumentMatchers.any(Metadata.class),
                org.mockito.ArgumentMatchers.<Propagator.Setter<Metadata>>any());

        ClientCall intercepted = new TraceGrpcClientInterceptor(tracer, propagator)
                .interceptCall(method, CallOptions.DEFAULT, channel);
        Metadata headers = new Metadata();
        intercepted.start(new ClientCall.Listener() { }, headers);

        assertEquals("00-4bf92f3577b34da6a3ce929d0e0e4736-00f067aa0ba902b7-01",
                headers.get(Metadata.Key.of("traceparent", Metadata.ASCII_STRING_MARSHALLER)));
    }
}
