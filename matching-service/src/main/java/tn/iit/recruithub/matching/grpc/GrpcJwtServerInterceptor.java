package tn.iit.recruithub.matching.grpc;

import io.grpc.Metadata;
import io.grpc.ServerCall;
import io.grpc.ServerCallHandler;
import io.grpc.ServerInterceptor;
import io.grpc.Status;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.stereotype.Component;

@Component
public class GrpcJwtServerInterceptor implements ServerInterceptor {
    private static final Metadata.Key<String> AUTHORIZATION =
            Metadata.Key.of("Authorization", Metadata.ASCII_STRING_MARSHALLER);
    private static final String SERVICE_CLIENT_ID = "recruithub-services";
    private final JwtDecoder jwtDecoder;

    public GrpcJwtServerInterceptor(JwtDecoder jwtDecoder) {
        this.jwtDecoder = jwtDecoder;
    }

    @Override
    public <RequestT, ResponseT> ServerCall.Listener<RequestT> interceptCall(
            ServerCall<RequestT, ResponseT> call,
            Metadata headers,
            ServerCallHandler<RequestT, ResponseT> next) {
        String authorization = headers.get(AUTHORIZATION);
        if (authorization == null || !authorization.startsWith("Bearer ")) {
            call.close(Status.UNAUTHENTICATED.withDescription("Bearer token required"), new Metadata());
            return new ServerCall.Listener<>() { };
        }
        try {
            Jwt jwt = jwtDecoder.decode(authorization.substring("Bearer ".length()));
            if (!SERVICE_CLIENT_ID.equals(jwt.getClaimAsString("azp"))) {
                call.close(Status.PERMISSION_DENIED.withDescription("Internal service token required"), new Metadata());
                return new ServerCall.Listener<>() { };
            }
        } catch (RuntimeException exception) {
            call.close(Status.UNAUTHENTICATED.withDescription("Invalid bearer token"), new Metadata());
            return new ServerCall.Listener<>() { };
        }
        return next.startCall(call, headers);
    }
}
