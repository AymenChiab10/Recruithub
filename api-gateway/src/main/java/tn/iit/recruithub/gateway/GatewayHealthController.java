package tn.iit.recruithub.gateway;

import java.util.Map;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/** Public, minimal health signal for the SPA; the full Actuator server stays on the private port. */
@RestController
public class GatewayHealthController {
    @GetMapping("/actuator/health")
    public Map<String, String> health() {
        return Map.of("status", "UP");
    }
}
