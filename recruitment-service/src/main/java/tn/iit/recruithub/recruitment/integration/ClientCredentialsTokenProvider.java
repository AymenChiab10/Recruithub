package tn.iit.recruithub.recruitment.integration;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.time.Instant;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.RestClient;

@Component
public class ClientCredentialsTokenProvider {
    private final RestClient tokenClient;
    private final String clientId;
    private final String clientSecret;
    private String accessToken;
    private Instant expiresAt = Instant.EPOCH;

    public ClientCredentialsTokenProvider(RestClient.Builder builder,
            @Value("${recruithub.service-auth.token-uri}") String tokenUri,
            @Value("${recruithub.service-auth.client-id}") String clientId,
            @Value("${recruithub.service-auth.client-secret}") String clientSecret) {
        this.tokenClient = builder.build();
        this.clientId = clientId;
        this.clientSecret = clientSecret;
        this.tokenUri = tokenUri;
    }

    private final String tokenUri;

    public synchronized String accessToken() {
        if (accessToken != null && expiresAt.isAfter(Instant.now())) {
            return accessToken;
        }
        MultiValueMap<String, String> form = new LinkedMultiValueMap<>();
        form.add("grant_type", "client_credentials");
        form.add("client_id", clientId);
        form.add("client_secret", clientSecret);
        TokenResponse response = tokenClient.post().uri(tokenUri)
                .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                .body(form)
                .retrieve().body(TokenResponse.class);
        if (response == null || response.accessToken() == null || response.accessToken().isBlank()) {
            throw new IllegalStateException("Keycloak did not return an internal service access token");
        }
        accessToken = response.accessToken();
        expiresAt = Instant.now().plusSeconds(Math.max(1, response.expiresIn() - 30));
        return accessToken;
    }

    private record TokenResponse(
            @JsonProperty("access_token") String accessToken,
            @JsonProperty("expires_in") long expiresIn
    ) { }
}
