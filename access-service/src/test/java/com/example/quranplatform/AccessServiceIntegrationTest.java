package com.example.quranplatform;

import com.example.quranplatform.group.entity.Group;
import com.example.quranplatform.group.entity.GroupMembership;
import com.example.quranplatform.group.entity.MembershipRole;
import com.example.quranplatform.group.entity.MembershipStatus;
import com.example.quranplatform.group.repository.GroupMembershipRepository;
import com.example.quranplatform.group.repository.GroupRepository;
import com.example.quranplatform.identity.entity.AppUser;
import com.example.quranplatform.identity.repository.UserRepository;
import com.example.quranplatform.support.TestDatabase;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(classes = AccessServiceApplication.class, properties = {
        "spring.jpa.hibernate.ddl-auto=validate",
        "spring.liquibase.enabled=true",
        "app.jobs.enabled=false",
        "app.quran.auto-import-free-warsh=false",
        "app.quran.auto-import-free-warsh-audio=false",
        "app.security.issuer-uri=http://localhost:1/realms/test",
        "app.storage.local-path=/tmp/opencode/test-storage",
        "app.security.token-secret=test-secret"
})
@AutoConfigureMockMvc
@Transactional
class AccessServiceIntegrationTest {
    private static final AtomicInteger SEQ = new AtomicInteger();
    private static final String INTERNAL_KEY = "dev-internal-api-key-change-me";

    @DynamicPropertySource
    static void props(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", TestDatabase::jdbcUrl);
        registry.add("spring.datasource.username", () -> "postgres");
        registry.add("spring.datasource.password", () -> "postgres");
        registry.add("spring.security.oauth2.resourceserver.jwt.issuer-uri", () -> "http://localhost:1/realms/test");
    }

    @Autowired MockMvc mockMvc;
    @Autowired UserRepository userRepository;
    @Autowired GroupRepository groupRepository;
    @Autowired GroupMembershipRepository membershipRepository;

    private AppUser createUser(String label) {
        int n = SEQ.incrementAndGet();
        AppUser u = new AppUser();
        u.setKeycloakSubject("sub-" + label + "-" + n + "-" + UUID.randomUUID());
        u.setEmail(label + "-" + n + "-" + UUID.randomUUID() + "@test.local");
        u.setPhone("+2126000" + (10000 + n));
        u.setFullName(label + " " + n);
        u.setPreferredLanguage("ar");
        u.setTimezone("Africa/Casablanca");
        return userRepository.save(u);
    }

    private Group createGroup(String name) {
        Group g = new Group();
        g.setName(name + " " + UUID.randomUUID().toString().substring(0, 8));
        g.setCode("GRP-" + UUID.randomUUID().toString().substring(0, 8));
        g.setTimezone("Africa/Casablanca");
        return groupRepository.save(g);
    }

    private GroupMembership addActiveMembership(Group group, AppUser user, MembershipRole role) {
        GroupMembership m = new GroupMembership();
        m.setGroupId(group.getId());
        m.setUserId(user.getId());
        m.setRole(role);
        m.setStatus(MembershipStatus.ACTIVE);
        m.setValidFrom(LocalDate.now().minusDays(45));
        return membershipRepository.save(m);
    }

    private SecurityMockMvcRequestPostProcessors.JwtRequestPostProcessor jwtFor(AppUser user) {
        return jwt().jwt(j -> j.subject(user.getKeycloakSubject()).claim("email", user.getEmail()).claim("name", user.getFullName()));
    }

    private SecurityMockMvcRequestPostProcessors.JwtRequestPostProcessor jwtFor(AppUser user, boolean platformAdmin) {
        var request = jwtFor(user);
        return platformAdmin ? request.authorities(new SimpleGrantedAuthority("ROLE_PLATFORM_ADMIN")) : request;
    }

    @Test
    void liquibaseSchemaValidatesAndInternalApisEnforceSharedKey() throws Exception {
        mockMvc.perform(get("/internal/v1/stats/users"))
                .andExpect(status().isUnauthorized())
                .andExpect(content().contentTypeCompatibleWith("application/problem+json"))
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"));

        mockMvc.perform(get("/internal/v1/stats/users").header("X-Internal-Api-Key", "wrong-key"))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(get("/internal/v1/stats/users").header("X-Internal-Api-Key", INTERNAL_KEY))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.total").isNumber())
                .andExpect(jsonPath("$.active").isNumber());

        mockMvc.perform(get("/internal/v1/stats/groups").header("X-Internal-Api-Key", INTERNAL_KEY))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.total").isNumber());
    }

    @Test
    void internalResolveEndpointProvisionsIdentityForOtherServices() throws Exception {
        String subject = "sub-internal-" + UUID.randomUUID();
        String email = "internal-" + UUID.randomUUID() + "@test.local";
        String body = "{\"subject\":\"" + subject + "\",\"email\":\"" + email
                + "\",\"fullName\":\"Internal Caller\",\"authorities\":[\"ROLE_STUDENT\"]}";
        String json = mockMvc.perform(post("/internal/v1/users/resolve")
                        .header("X-Internal-Api-Key", INTERNAL_KEY)
                        .contentType("application/json").content(body))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.subject").value(subject))
                .andExpect(jsonPath("$.email").value(email))
                .andExpect(jsonPath("$.platformAdmin").value(false))
                .andReturn().getResponse().getContentAsString();
        String id = new com.fasterxml.jackson.databind.ObjectMapper().readTree(json).path("id").asText();

        mockMvc.perform(get("/internal/v1/users/{id}/exists", id).header("X-Internal-Api-Key", INTERNAL_KEY))
                .andExpect(status().isOk())
                .andExpect(content().string("true"));
    }

    @Test
    void missingOrMalformedTokensReturnRfc9457Unauthorized() throws Exception {
        mockMvc.perform(get("/api/v1/groups"))
                .andExpect(status().isUnauthorized())
                .andExpect(content().contentTypeCompatibleWith("application/problem+json"))
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"))
                .andExpect(jsonPath("$.status").value(401));

        mockMvc.perform(get("/api/v1/groups").header("Authorization", "Bearer not-a-jwt"))
                .andExpect(status().isUnauthorized())
                .andExpect(content().contentTypeCompatibleWith("application/problem+json"))
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"));
    }

    @Test
    void groupScopedRequestsAreDeniedAcrossBoundariesAndAdminAuthorityCanCreateGroups() throws Exception {
        Group groupA = createGroup("Boundary A");
        Group groupB = createGroup("Boundary B");
        AppUser teacherA = createUser("teacherA");
        AppUser teacherB = createUser("teacherB");
        AppUser studentA = createUser("studentA");
        addActiveMembership(groupA, teacherA, MembershipRole.TEACHER);
        addActiveMembership(groupB, teacherB, MembershipRole.TEACHER);
        addActiveMembership(groupA, studentA, MembershipRole.STUDENT);

        mockMvc.perform(get("/api/v1/groups/{id}", groupA.getId()).with(jwtFor(teacherA)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(groupA.getId().toString()));

        mockMvc.perform(get("/api/v1/groups/{id}", groupA.getId()).with(jwtFor(teacherB)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("GROUP_ACCESS_DENIED"));

        mockMvc.perform(post("/api/v1/groups").with(jwtFor(studentA))
                        .contentType("application/json")
                        .content("{\"name\":\"Unauthorized group\",\"timezone\":\"Africa/Casablanca\"}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FORBIDDEN"));

        mockMvc.perform(post("/api/v1/groups").with(jwt().jwt(j -> j.subject("sub-admin-" + UUID.randomUUID())
                        .claim("email", "admin-" + UUID.randomUUID() + "@test.local").claim("name", "Admin"))
                        .authorities(new SimpleGrantedAuthority("ROLE_PLATFORM_ADMIN")))
                        .contentType("application/json")
                        .content("{\"name\":\"Admin group\",\"timezone\":\"Africa/Casablanca\"}"))
                .andExpect(status().isCreated());
    }

    @Test
    void adminUserListSupportsSearchAndUsersMeResolvesDomainUser() throws Exception {
        AppUser admin = createUser("list-admin");
        AppUser target = createUser("searchable");

        mockMvc.perform(get("/api/v1/admin/users").with(jwtFor(admin, true)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content").isArray());

        mockMvc.perform(get("/api/v1/admin/users").param("q", target.getEmail()).with(jwtFor(admin, true)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].email").value(target.getEmail()));

        mockMvc.perform(get("/api/v1/admin/users").param("q", "no-such-user-zzz").with(jwtFor(admin, true)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content").isEmpty());

        mockMvc.perform(get("/api/v1/users/me").with(jwtFor(target, false)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value(target.getEmail()));
    }

    @Test
    void memberCandidateLookupIsLimitedToGroupManagersAndFindsUsersByEmail() throws Exception {
        Group group = createGroup("Candidates");
        AppUser admin = createUser("candidate-admin");
        AppUser responsible = createUser("candidate-responsible");
        AppUser teacher = createUser("candidate-teacher");
        AppUser target = createUser("candidate-target");
        addActiveMembership(group, responsible, MembershipRole.RESPONSIBLE);
        addActiveMembership(group, teacher, MembershipRole.TEACHER);

        mockMvc.perform(get("/api/v1/groups/{id}/member-candidates", group.getId()).param("q", target.getEmail()).with(jwtFor(admin, true)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(target.getId().toString()))
                .andExpect(jsonPath("$[0].email").value(target.getEmail()));

        mockMvc.perform(get("/api/v1/groups/{id}/member-candidates", group.getId()).param("q", target.getFullName()).with(jwtFor(responsible, false)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(target.getId().toString()));

        mockMvc.perform(get("/api/v1/groups/{id}/member-candidates", group.getId()).param("q", target.getEmail()).with(jwtFor(teacher, false)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("GROUP_ACCESS_DENIED"));

        mockMvc.perform(get("/api/v1/groups/{id}/member-candidates", group.getId()).param("q", target.getEmail()).with(jwtFor(target, false)))
                .andExpect(status().isForbidden());
    }
    @Test
    void exposesOwnOpenApiSliceForAggregatedContract() throws Exception {
        String yaml = mockMvc.perform(get("/v3/api-docs.yaml"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(java.nio.charset.StandardCharsets.UTF_8);
        java.nio.file.Path target = java.nio.file.Path.of("target", "openapi.yaml");
        java.nio.file.Files.createDirectories(target.getParent());
        java.nio.file.Files.writeString(target, yaml, java.nio.charset.StandardCharsets.UTF_8);
        org.assertj.core.api.Assertions.assertThat(yaml)
                .as("OpenAPI contract")
                .contains("openapi: 3.")
                .contains("bearerAuth")
                .doesNotContain("/internal/v1");
        for (String path : java.util.List.of(
                "/api/v1/auth/login",
                "/api/v1/auth/register",
                "/api/v1/auth/logout",
                "/api/v1/auth/session",
                "/api/v1/users/me",
                "/api/v1/groups",
                "/api/v1/groups/{groupId}/members",
                "/api/v1/groups/{groupId}/member-candidates",
                "/api/v1/admin/users",
                "/api/v1/admin/users/{userId}/status",
                "/api/v1/admin/users/{userId}/platform-admin"
        )) {
            org.assertj.core.api.Assertions.assertThat(yaml).as("OpenAPI path " + path).contains(path + ":");
        }
    }

}
