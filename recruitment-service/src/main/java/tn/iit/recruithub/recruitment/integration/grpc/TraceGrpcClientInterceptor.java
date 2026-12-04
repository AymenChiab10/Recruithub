package tn.iit.recruithub.recruitment.integration.grpc;

import io.grpc.CallOptions;
import io.grpc.Channel;
import io.grpc.ClientCall;
import io.grpc.ClientInterceptor;
import io.grpc.ForwardingClientCall;
import io.grpc.Metadata;
import io.grpc.MethodDescriptor;
import io.micrometer.tracing.Tracer;
import io.micrometer.tracing.propagation.Propagator;

public class TraceGrpcClientInterceptor implements ClientInterceptor {
    private final Tracer tracer;
    private final Propagator propagator;

    public TraceGrpcClientInterceptor(Tracer tracer, Propagator propagator) {
        this.tracer = tracer;
        this.propagator = propagator;
    }

    @Override
    public <RequestT, ResponseT> ClientCall<RequestT, ResponseT> interceptCall(
            MethodDescriptor<RequestT, ResponseT> method, CallOptions callOptions, Channel next) {
        return new ForwardingClientCall.SimpleForwardingClientCall<>(next.newCall(method, callOptions)) {
            @Override
            public void start(Listener<ResponseT> responseListener, Metadata headers) {
                var span = tracer.currentSpan();
                if (span != null) {
                    propagator.inject(span.context(), headers,
                            (carrier, key, value) -> carrier.put(
                                    Metadata.Key.of(key, Metadata.ASCII_STRING_MARSHALLER), value));
                }
                super.start(responseListener, headers);
            }
        };
    }
}
