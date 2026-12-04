package tn.iit.recruithub.matching.grpc;

import io.grpc.ForwardingServerCallListener;
import io.grpc.Metadata;
import io.grpc.ServerCall;
import io.grpc.ServerCallHandler;
import io.grpc.ServerInterceptor;
import io.grpc.ServerCall.Listener;
import io.micrometer.tracing.Span;
import io.micrometer.tracing.Tracer;
import io.micrometer.tracing.propagation.Propagator;
import org.springframework.stereotype.Component;

@Component
public class TraceGrpcServerInterceptor implements ServerInterceptor {
    private final Tracer tracer;
    private final Propagator propagator;

    public TraceGrpcServerInterceptor(Tracer tracer, Propagator propagator) {
        this.tracer = tracer;
        this.propagator = propagator;
    }

    @Override
    public <RequestT, ResponseT> Listener<RequestT> interceptCall(
            ServerCall<RequestT, ResponseT> call, Metadata headers,
            ServerCallHandler<RequestT, ResponseT> next) {
        Span span = propagator.extract(headers,
                (carrier, key) -> carrier.get(Metadata.Key.of(key, Metadata.ASCII_STRING_MARSHALLER)))
                .name(call.getMethodDescriptor().getFullMethodName()).start();
        Listener<RequestT> delegate;
        try (Tracer.SpanInScope ignored = tracer.withSpan(span)) {
            delegate = next.startCall(call, headers);
        }
        return new ForwardingServerCallListener.SimpleForwardingServerCallListener<>(delegate) {
            private void inSpan(Runnable action) {
                try (Tracer.SpanInScope ignored = tracer.withSpan(span)) { action.run(); }
            }
            @Override public void onMessage(RequestT message) { inSpan(() -> super.onMessage(message)); }
            @Override public void onHalfClose() { inSpan(super::onHalfClose); }
            @Override public void onReady() { inSpan(super::onReady); }
            @Override public void onCancel() { try { inSpan(super::onCancel); } finally { span.end(); } }
            @Override public void onComplete() { try { inSpan(super::onComplete); } finally { span.end(); } }
        };
    }
}
