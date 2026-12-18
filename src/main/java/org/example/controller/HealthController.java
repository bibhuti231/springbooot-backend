package org.example.controller;

import org.example.dto.response.HealthResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/health")
public class HealthController {

    private static final String SERVICE_NAME = "Spring Boot Postgres DataHub";

    private final int serverPort;

    public HealthController(@Value("${server.port}") int serverPort) {
        this.serverPort = serverPort;
    }

    @GetMapping
    public HealthResponse health() {
        return new HealthResponse("UP", SERVICE_NAME, serverPort);
    }
}
