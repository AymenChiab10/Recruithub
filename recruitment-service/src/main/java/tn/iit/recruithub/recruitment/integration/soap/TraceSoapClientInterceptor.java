package tn.iit.recruithub.recruitment.integration.soap;

import io.micrometer.tracing.Tracer;
import io.micrometer.tracing.propagation.Propagator;
import java.io.IOException;
import java.io.UncheckedIOException;
import org.springframework.stereotype.Component;
import org.springframework.ws.client.support.interceptor.ClientInterceptor;
import org.springframework.ws.context.MessageContext;
import org.springframework.ws.transport.HeadersAwareSenderWebServiceConnection;
import org.springframework.ws.transport.context.TransportContextHolder;

@Component
public class TraceSoapClientInterceptor implements ClientInterceptor {
    private final Tracer tracer;
    private final Propagator propagator;

    public TraceSoapClientInterceptor(Tracer tracer, Propagator propagator) {
        this.tracer = tracer;
        this.propagator = propagator;
    }

    @Override
    public boolean handleRequest(MessageContext messageContext) {
        var span = tracer.currentSpan();
        var transport = TransportContextHolder.getTransportContext();
        if (span != null && transport != null
                && transport.getConnection() instanceof HeadersAwareSenderWebServiceConnection connection) {
            propagator.inject(span.context(), connection,
                    (carrier, key, value) -> {
                        try {
                            carrier.addRequestHeader(key, value);
                        } catch (IOException exception) {
                            throw new UncheckedIOException(exception);
                        }
                    });
        }
        return true;
    }

    @Override public boolean handleResponse(MessageContext messageContext) { return true; }
    @Override public boolean handleFault(MessageContext messageContext) { return true; }
    @Override public void afterCompletion(MessageContext messageContext, Exception ex) { }
}
