package com.example.quranplatform;

import com.example.quranplatform.support.TestDatabase;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

@SpringBootTest(classes = NotificationServiceApplication.class, properties = {
        "spring.jpa.hibernate.ddl-auto=validate",
        "spring.liquibase.enabled=true",
        "app.jobs.enabled=false",
        "app.quran.auto-import-free-warsh=false",
        "app.quran.auto-import-free-warsh-audio=false",
        "app.security.issuer-uri=http://localhost:1/realms/test",
        "app.storage.local-path=/tmp/opencode/test-storage"
})
class ContextSmokeTest {
    @DynamicPropertySource
    static void props(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", TestDatabase::jdbcUrl);
        registry.add("spring.datasource.username", () -> "postgres");
        registry.add("spring.datasource.password", () -> "postgres");
        registry.add("spring.security.oauth2.resourceserver.jwt.issuer-uri", () -> "http://localhost:1/realms/test");
    }

    @Test
    void contextLoadsAndLiquibaseSchemaMatchesEntities() {
    }
}
