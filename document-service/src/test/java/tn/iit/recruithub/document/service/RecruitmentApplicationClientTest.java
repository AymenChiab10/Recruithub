package tn.iit.recruithub.document.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.web.client.RestClient;
import org.springframework.web.server.ResponseStatusException;

class RecruitmentApplicationClientTest {
    private HttpServer server;
    private ExecutorService executor;
    private RecruitmentApplicationClient client;
    private final AtomicInteger status = new AtomicInteger(200);
    private final AtomicInteger requestCount = new AtomicInteger();
    private final AtomicBoolean delayResponse = new AtomicBoolean();

    @BeforeEach
    void startServer() throws IOException {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        executor = Executors.newCachedThreadPool();
        server.setExecutor(executor);
        server.createContext("/", exchange -> {
            requestCount.incrementAndGet();
            if (delayResponse.get()) {
                try {
                    Thread.sleep(1500);
                } catch (InterruptedException exception) {
                    Thread.currentThread().interrupt();
                }
            }
            byte[] body = new byte[0];
            exchange.sendResponseHeaders(status.get(), body.length);
            exchange.close();
        });
        server.start();
        client = new RecruitmentApplicationClient(RestClient.builder(),
                "http://127.0.0.1:" + server.getAddress().getPort());
    }

    @AfterEach
    void stopServer() {
        server.stop(0);
        executor.shutdownNow();
    }

    @Test
    void retriesServerErrorsAndReturnsServiceUnavailable() {
        status.set(503);

        ResponseStatusException exception = assertThrows(ResponseStatusException.class,
                () -> client.verifyApplicationAccess(42L, "Bearer token"));

        assertEquals(HttpStatus.SERVICE_UNAVAILABLE, exception.getStatusCode());
        assertEquals(2, requestCount.get());
    }

    @Test
    void readTimeoutReturnsServiceUnavailable() {
        delayResponse.set(true);

        ResponseStatusException exception = assertThrows(ResponseStatusException.class,
                () -> client.verifyApplicationAccess(42L, "Bearer token"));

        assertEquals(HttpStatus.SERVICE_UNAVAILABLE, exception.getStatusCode());
        org.junit.jupiter.api.Assertions.assertTrue(requestCount.get() >= 1);
    }

    @Test
    void repeatedServerFailuresOpenCircuit() {
        status.set(503);
        for (int attempt = 0; attempt < 5; attempt++) {
            assertThrows(ResponseStatusException.class,
                    () -> client.verifyApplicationAccess(42L, "Bearer token"));
        }
        int requestsWhenOpen = requestCount.get();

        ResponseStatusException exception = assertThrows(ResponseStatusException.class,
                () -> client.verifyApplicationAccess(42L, "Bearer token"));

        assertEquals(HttpStatus.SERVICE_UNAVAILABLE, exception.getStatusCode());
        assertEquals(requestsWhenOpen, requestCount.get());
    }

    @Test
    void notFoundDoesNotOpenCircuit() {
        status.set(404);
        for (int attempt = 0; attempt < 6; attempt++) {
            ResponseStatusException exception = assertThrows(ResponseStatusException.class,
                    () -> client.verifyApplicationAccess(42L, "Bearer token"));
            assertEquals(HttpStatus.NOT_FOUND, exception.getStatusCode());
        }
        status.set(200);

        client.verifyApplicationAccess(42L, "Bearer token");

        assertEquals(7, requestCount.get());
    }
}
