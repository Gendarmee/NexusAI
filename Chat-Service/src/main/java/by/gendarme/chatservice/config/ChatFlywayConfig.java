package by.gendarme.chatservice.config;

import lombok.extern.slf4j.Slf4j;
import org.flywaydb.core.Flyway;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Chat-Service uses R2DBC for runtime queries and a small JDBC connection only
 * for Flyway. Initializing Flyway explicitly keeps schema creation independent
 * of which JDBC auto-configuration is present in a given Boot 4 line-up.
 */
@Slf4j
@Configuration
public class ChatFlywayConfig {

    @Bean(initMethod = "migrate")
    public Flyway chatFlyway(
            @Value("${spring.datasource.url}") String url,
            @Value("${spring.datasource.username}") String username,
            @Value("${spring.datasource.password}") String password,
            @Value("${spring.flyway.locations:classpath:db/migration}") String locations) {
        log.info("Configuring Chat-Service Flyway migrations for schema chat_service");
        return Flyway.configure()
                .dataSource(url, username, password)
                .schemas("chat_service")
                .defaultSchema("chat_service")
                .createSchemas(true)
                .locations(locations)
                .load();
    }
}
