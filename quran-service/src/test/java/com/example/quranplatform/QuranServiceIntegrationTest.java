package com.example.quranplatform;

import com.example.quranplatform.common.config.AppProperties;
import com.example.quranplatform.common.error.ApiException;
import com.example.quranplatform.common.error.ErrorCodes;
import com.example.quranplatform.common.security.CurrentUser;
import com.example.quranplatform.bootstrap.QuranSeedService;
import com.example.quranplatform.bootstrap.QuranStartupSeeder;
import com.example.quranplatform.quran.dto.AyahDetailDto;
import com.example.quranplatform.quran.dto.AyahDto;
import com.example.quranplatform.quran.dto.DatasetDto;
import com.example.quranplatform.quran.dto.EditionDto;
import com.example.quranplatform.quran.dto.ImportCommand;
import com.example.quranplatform.quran.dto.ImportResult;
import com.example.quranplatform.quran.dto.QuranPageDto;
import com.example.quranplatform.quran.dto.ReadingPositionDto;
import com.example.quranplatform.quran.dto.ReadingPositionRequest;
import com.example.quranplatform.quran.dto.SurahDto;
import com.example.quranplatform.quran.entity.QuranEdition;
import com.example.quranplatform.quran.entity.QuranEditionStatus;
import com.example.quranplatform.quran.repository.QuranEditionRepository;
import com.example.quranplatform.quran.repository.QuranRiwayahRepository;
import com.example.quranplatform.quran.service.QuranImportService;
import com.example.quranplatform.quran.service.QuranService;
import com.example.quranplatform.support.TestDatabase;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.domain.PageRequest;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(classes = QuranServiceApplication.class, properties = {
        "spring.jpa.hibernate.ddl-auto=validate",
        "spring.liquibase.enabled=true",
        "app.jobs.enabled=false",
        "app.quran.allow-synthetic-provider=true",
        "app.quran.auto-import-free-warsh=false",
        "app.quran.auto-import-free-warsh-audio=false",
        "app.security.issuer-uri=http://localhost:1/realms/test",
        "app.storage.local-path=/tmp/opencode/test-storage",
        "app.security.token-secret=test-secret"
})
@AutoConfigureMockMvc
@Transactional
class QuranServiceIntegrationTest {
    private static final String INTERNAL_KEY = "dev-internal-api-key-change-me";

    @DynamicPropertySource
    static void props(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", TestDatabase::jdbcUrl);
        registry.add("spring.datasource.username", () -> "postgres");
        registry.add("spring.datasource.password", () -> "postgres");
        registry.add("spring.security.oauth2.resourceserver.jwt.issuer-uri", () -> "http://localhost:1/realms/test");
    }

    @Autowired MockMvc mockMvc;
    @Autowired QuranService quranService;
    @Autowired QuranImportService importService;
    @Autowired QuranSeedService seedService;
    @Autowired QuranStartupSeeder startupSeeder;
    @Autowired QuranEditionRepository editionRepository;
    @Autowired QuranRiwayahRepository riwayahRepository;
    @Autowired AppProperties appProperties;

    private CurrentUser user(boolean admin) {
        return new CurrentUser(UUID.randomUUID(), "sub-" + UUID.randomUUID(), "reader@test.local", "Reader",
                admin ? Set.of("ROLE_PLATFORM_ADMIN") : Set.of(), admin);
    }

    @Test
    void freeWarshAudioSeedConfigurationListsAllEveryAyahReciters() {
        var reciters = appProperties.getQuran().getFreeWarshAudio().getReciters();
        assertThat(reciters).extracting(AppProperties.Quran.FreeWarshAudio.ReciterSource::getCode)
                .containsExactly("abdul-basit-warsh", "ibrahim-al-dosary-warsh", "yassin-al-jazaery-warsh");
        assertThat(reciters).extracting(AppProperties.Quran.FreeWarshAudio.ReciterSource::getBitrateKbps)
                .containsExactly(128, 128, 64);
        assertThat(reciters).extracting(AppProperties.Quran.FreeWarshAudio.ReciterSource::isHafsNumbered)
                .containsExactly(false, true, true);
        assertThat(reciters.get(0).getSkipSurahs()).containsExactly(26, 67);
        assertThat(reciters.get(1).getSkipSurahs()).isEmpty();
        assertThat(reciters.get(2).getSkipSurahs()).isEmpty();
    }

    @Test
    void liquibaseSchemaValidatesAndInternalApisEnforceSharedKey() throws Exception {
        mockMvc.perform(get("/internal/v1/quran/editions/stats").header("X-Internal-Api-Key", INTERNAL_KEY))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.editionsTotal").isNumber());

        mockMvc.perform(get("/internal/v1/quran/editions/stats"))
                .andExpect(status().isUnauthorized())
                .andExpect(content().contentTypeCompatibleWith("application/problem+json"))
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"));
    }

    @Test
    void missingReadingPositionInternalLookupReturns404Not500() throws Exception {
        mockMvc.perform(get("/internal/v1/quran/reading-positions/latest")
                        .param("userId", UUID.randomUUID().toString())
                        .header("X-Internal-Api-Key", INTERNAL_KEY))
                .andExpect(status().isNotFound())
                .andExpect(content().contentTypeCompatibleWith("application/problem+json"))
                .andExpect(jsonPath("$.code").value("NOT_FOUND"));
    }

    @Test
    void adminReciterListEndpointIsExposedAsGet() throws Exception {
        String yaml = mockMvc.perform(get("/v3/api-docs.yaml"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(java.nio.charset.StandardCharsets.UTF_8);
        org.assertj.core.api.Assertions.assertThat(yaml).contains("/api/v1/admin/quran/reciters:");
        mockMvc.perform(get("/api/v1/admin/quran/reciters"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void startupSeedingIsIdempotentAndSyntheticEditionIsClearlyMarked() {
        assertThat(riwayahRepository.findByCodeIgnoreCase("WARSH")).isPresent();
        long editionsBefore = editionRepository.count();
        long riwayahBefore = riwayahRepository.count();
        startupSeeder.run(null);
        seedService.seedSyntheticEditionIfEnabled();
        assertThat(editionRepository.count()).isEqualTo(editionsBefore);
        assertThat(riwayahRepository.count()).isEqualTo(riwayahBefore);

        QuranEdition edition = editionRepository.findByCodeIgnoreCase("synthetic-test-v1").orElseThrow();
        assertThat(edition.getStatus()).isEqualTo(QuranEditionStatus.PUBLISHED);
        CurrentUser reader = user(false);

        List<EditionDto> editions = quranService.listEditions(reader);
        EditionDto dto = editions.stream().filter(e -> e.id().equals(edition.getId())).findFirst().orElseThrow();
        assertThat(dto.synthetic()).isTrue();
        assertThat(dto.riwayahCode()).isEqualTo("WARSH");
        assertThat(dto.licenseName()).containsIgnoringCase("synthetic");
        assertThat(dto.totalAyahs()).isEqualTo(3);
        assertThat(dto.surahCount()).isEqualTo(2);
        assertThat(dto.pageCount()).isEqualTo(2);

        List<SurahDto> surahs = quranService.listSurahs(reader, edition.getId());
        assertThat(surahs).hasSize(2);
        assertThat(quranService.listSurahAyahs(reader, edition.getId(), 1)).hasSize(2);

        AyahDetailDto resolved = quranService.resolve(reader, edition.getId(), 1, 1);
        assertThat(resolved.ayah().text()).contains("NOT QURAN TEXT");
        assertThat(resolved.regions()).hasSize(1);
        assertThat(resolved.regions().get(0).normalized()).isTrue();

        QuranPageDto page = quranService.getPage(reader, edition.getId(), 1);
        assertThat(page.coordinateSpace()).isEqualTo("NORMALIZED_LINES_15");
        assertThat(page.ayahs()).hasSize(2);
        assertThat(page.ayahs().get(0).regions()).isNotEmpty();

        var search = quranService.search(reader, edition.getId(), "SYNTHETIC", PageRequest.of(0, 10));
        assertThat(search.content()).isNotEmpty();

        ReadingPositionDto pos = quranService.saveReadingPosition(reader, new ReadingPositionRequest(edition.getId(), 2, 1, 2));
        assertThat(pos.pageNumber()).isEqualTo(2);
        ReadingPositionDto latest = quranService.getReadingPosition(reader, edition.getId());
        assertThat(latest.surahNumber()).isEqualTo(2);
        assertThat(latest.ayahNumber()).isEqualTo(1);
    }

    @Test
    void syntheticImportIsGatedByConfigurationAndEditionCodesAreImmutable() {
        CurrentUser admin = user(true);
        byte[] fixture = "{\"synthetic\":true}".getBytes(StandardCharsets.UTF_8);
        String code = "synthetic-test-v2-" + UUID.randomUUID().toString().substring(0, 8);
        ImportCommand cmd = new ImportCommand(
                "synthetic-test", code, "نسخة اختبارية ٢", "WARSH", "synthetic-2",
                "Synthetic test fixture", "2", null, "CC0-1.0 (synthetic test fixture)", null,
                "Synthetic fixture - NOT Quran text", "3");
        ImportResult result = importService.importDataset(admin, fixture, cmd);
        assertThat(result.passed()).isTrue();
        assertThat(result.dataset().synthetic()).isTrue();
        assertThat(result.dataset().status()).isEqualTo("VALIDATED");
        assertThat(result.dataset().editionStatus()).isEqualTo("DRAFT");

        CurrentUser teacher = user(false);
        assertThatThrownBy(() -> importService.importDataset(teacher, fixture, cmd))
                .isInstanceOf(ApiException.class).extracting("code").isEqualTo("FORBIDDEN");

        assertThatThrownBy(() -> importService.importDataset(admin, fixture, new ImportCommand(
                "synthetic-test", code, "نسخة", "WARSH", "v3", "src", "1", null,
                "CC0-1.0", null, "attr", "3")))
                .isInstanceOf(ApiException.class).extracting("code").isEqualTo(ErrorCodes.CONFLICT);

        DatasetDto published = importService.publish(admin, result.dataset().id());
        assertThat(published.editionStatus()).isEqualTo("PUBLISHED");
        CurrentUser reader = user(false);
        assertThat(quranService.listEditions(reader).stream().anyMatch(e -> e.code().equals(code))).isTrue();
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
                "/api/v1/users/me/quran/reading-position",
                "/api/v1/quran/editions",
                "/api/v1/quran/editions/{editionId}",
                "/api/v1/quran/surahs",
                "/api/v1/quran/surahs/{surahNumber}/ayahs",
                "/api/v1/quran/ayahs/{ayahId}",
                "/api/v1/quran/pages/{pageNumber}",
                "/api/v1/quran/resolve",
                "/api/v1/quran/search",
                "/api/v1/quran/reciters",
                "/api/v1/quran/audio/resolve",
                "/api/v1/admin/quran/imports",
                "/api/v1/admin/quran/datasets",
                "/api/v1/admin/quran/datasets/{datasetId}",
                "/api/v1/admin/quran/datasets/{datasetId}/publish",
                "/api/v1/admin/quran/reciters",
                "/api/v1/admin/quran/reciters/{reciterId}/active",
                "/api/v1/admin/quran/audio-attributions",
                "/api/v1/admin/quran/audio-attributions/{attributionId}/verify",
                "/api/v1/admin/quran/audio-assets",
                "/api/v1/admin/quran/audio-assets/{assetId}/verify"
        )) {
            org.assertj.core.api.Assertions.assertThat(yaml).as("OpenAPI path " + path).contains(path + ":");
        }
    }

}
