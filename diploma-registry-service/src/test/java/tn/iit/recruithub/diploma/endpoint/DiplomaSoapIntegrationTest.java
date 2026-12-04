package tn.iit.recruithub.diploma.endpoint;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalManagementPort;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.oxm.jaxb.Jaxb2Marshaller;
import org.springframework.ws.client.core.WebServiceTemplate;
import org.springframework.ws.soap.client.SoapFaultClientException;
import org.springframework.ws.transport.http.HttpUrlConnectionMessageSender;

import java.net.URI;
import java.time.Instant;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.when;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = "management.server.port=0")
class DiplomaSoapIntegrationTest {
    @LocalServerPort
    private int port;
    @LocalManagementPort
    private int managementPort;
    @MockBean
    private JwtDecoder jwtDecoder;

    private WebServiceTemplate webServiceTemplate;

    @BeforeEach
    void setUp() throws Exception {
        Instant now = Instant.now();
        Jwt jwt = Jwt.withTokenValue("service-test-token")
                .header("alg", "RS256")
                .subject("service-account")
                .issuedAt(now)
                .expiresAt(now.plusSeconds(300))
                .claim("azp", "recruithub-services")
                .build();
        when(jwtDecoder.decode("service-test-token")).thenReturn(jwt);

        Jaxb2Marshaller marshaller = new Jaxb2Marshaller();
        marshaller.setClassesToBeBound(VerifyDiplomaRequest.class, VerifyDiplomaResponse.class);
        marshaller.afterPropertiesSet();
        webServiceTemplate = new WebServiceTemplate(marshaller);
        HttpUrlConnectionMessageSender messageSender = new HttpUrlConnectionMessageSender() {
            @Override
            protected void prepareConnection(java.net.HttpURLConnection connection) throws java.io.IOException {
                super.prepareConnection(connection);
                connection.setRequestProperty("Authorization", "Bearer service-test-token");
            }
        };
        webServiceTemplate.setMessageSender(messageSender);
    }

    @Test
    void verifiesSeededDiplomaOverSoap() {
        Object result = webServiceTemplate.marshalSendAndReceive(endpoint(),
                new VerifyDiplomaRequest("Demo Candidate", "Computer Science", "IIT", 2024));

        assertTrue(((VerifyDiplomaResponse) result).isValid());
        assertEquals("VERIFIED", ((VerifyDiplomaResponse) result).getStatus());
    }

    @Test
    void publishesTheWSDLAndItsImportedSchema() throws Exception {
        HttpClient client = HttpClient.newHttpClient();
        HttpResponse<String> wsdl = client.send(HttpRequest.newBuilder(
                        URI.create("http://localhost:" + port + "/ws/diploma.wsdl"))
                        .header("Authorization", "Bearer service-test-token").GET().build(),
                HttpResponse.BodyHandlers.ofString());
        HttpResponse<String> schema = client.send(HttpRequest.newBuilder(
                        URI.create("http://localhost:" + port + "/ws/diplomaXsd.xsd"))
                        .header("Authorization", "Bearer service-test-token").GET().build(),
                HttpResponse.BodyHandlers.ofString());

        assertEquals(200, wsdl.statusCode());
        assertTrue(wsdl.body().contains("DiplomaNotFoundFault"));
        assertTrue(wsdl.body().contains("schemaLocation=\"diplomaXsd.xsd\""));
        assertEquals(200, schema.statusCode());
        assertTrue(schema.body().contains("VerifyDiplomaRequest"));
    }

    @Test
    void rejectsUnauthenticatedSoapAndContractRequestsButLimitsPublicHealth() throws Exception {
        HttpClient client = HttpClient.newHttpClient();
        HttpResponse<String> soap = client.send(HttpRequest.newBuilder(URI.create(endpoint()))
                        .header("Content-Type", "text/xml")
                        .POST(HttpRequest.BodyPublishers.ofString("<Envelope/>")).build(),
                HttpResponse.BodyHandlers.ofString());
        HttpResponse<String> wsdl = client.send(HttpRequest.newBuilder(
                        URI.create("http://localhost:" + port + "/ws/diploma.wsdl")).GET().build(),
                HttpResponse.BodyHandlers.ofString());
        HttpResponse<String> health = client.send(HttpRequest.newBuilder(
                        URI.create("http://localhost:" + managementPort + "/actuator/health")).GET().build(),
                HttpResponse.BodyHandlers.ofString());
        HttpResponse<String> actuatorInfo = client.send(HttpRequest.newBuilder(
                        URI.create("http://localhost:" + managementPort + "/actuator/info")).GET().build(),
                HttpResponse.BodyHandlers.ofString());

        assertEquals(401, soap.statusCode());
        assertEquals(401, wsdl.statusCode());
        assertEquals(200, health.statusCode());
        assertTrue(health.body().contains("\"status\":\"UP\""));
        assertEquals(401, actuatorInfo.statusCode());
    }

    @Test
    void returnsSoapFaultForUnknownDiploma() {
        assertThrows(SoapFaultClientException.class, () -> webServiceTemplate.marshalSendAndReceive(endpoint(),
                new VerifyDiplomaRequest("Unknown Candidate", "Computer Science", "IIT", 2024)));
    }

    private String endpoint() {
        return "http://localhost:" + port + "/ws";
    }
}
