package by.gendarme.gateway.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;

import java.util.ArrayList;
import java.util.List;

@Data
@ConfigurationProperties(prefix = "nexus.gateway")
public class GatewayProperties {

    private String userServiceUrl = "http://localhost:8082";
    private long apiKeyCacheTtlSeconds = 60;
    private List<String> publicEndpoints = new ArrayList<>();
}
