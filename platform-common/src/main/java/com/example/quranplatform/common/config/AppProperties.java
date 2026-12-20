package com.example.quranplatform.common.config;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;

import java.util.ArrayList;
import java.util.List;

@Getter
@Setter
@ConfigurationProperties(prefix = "app")
public class AppProperties {
    private Security security = new Security();
    private Storage storage = new Storage();
    private Quran quran = new Quran();
    private Jobs jobs = new Jobs();
    private Policy policy = new Policy();
    private Export export = new Export();
    private Keycloak keycloak = new Keycloak();
    private Integrations integrations = new Integrations();
    private Clients clients = new Clients();

    @Getter @Setter
    public static class Security {
        private String issuerUri = "http://localhost:8081/realms/quran-platform";
        private String audience = "quran-platform-api";
        private boolean autoProvision = true;
        private List<String> corsAllowedOrigins = new ArrayList<>(List.of("http://localhost:4200"));
        /** HMAC secret used for short-lived local download/upload tokens. Override in production. */
        private String tokenSecret = "change-me-in-production-local-dev-secret";
        private long downloadTokenTtlSeconds = 300;
        private long uploadTokenTtlSeconds = 900;
        /** Confidential Keycloak client used by the backend-for-frontend auth flow. */
        private String bffClientId = "quran-platform-bff";
        private String bffClientSecret = "dev-only-change-me-bff-secret";
        /** Set true when the app is served over HTTPS so session cookies carry the Secure flag. */
        private boolean cookieSecure = false;
    }

    @Getter @Setter
    public static class Storage {
        private String type = "local";
        private String localPath = "./local-storage";
        private String bucket = "quran-platform-private";
        private String region = "us-east-1";
        private String endpoint = "";
        private String accessKey = "";
        private String secretKey = "";
        private long maxUploadBytes = 50L * 1024 * 1024;
    }

    @Getter @Setter
    public static class Quran {
        private int expectedWarshAyahs = 6214;
        private int expectedMushafPages = 604;
        private long maxImportBytes = 100L * 1024 * 1024;
        private boolean allowSyntheticProvider = false;
        /** Import and publish the free KFGQPC Warsh dataset at startup when no edition exists yet. */
        private boolean autoImportFreeWarsh = true;
        private FreeWarsh freeWarsh = new FreeWarsh();
        /** Seed the free EveryAyah.com Warsh recitation audio (non-commercial; attribution required). */
        private boolean autoImportFreeWarshAudio = true;
        private FreeWarshAudio freeWarshAudio = new FreeWarshAudio();

        @Getter @Setter
        public static class FreeWarsh {
            private String editionCode = "kfgqpc-warsh-v2-1";
            /** quran.ws mirror of the official KFGQPC download (geo-restricted outside Saudi Arabia). */
            private String sourceUrl = "https://cdn.quran.ws/KFGQPC/resources/quran-dev/uthmanic-warsh/UthmanicWarsh_v2-1.zip";
            private String sourceSha256 = "d847a7e7002dfbed5d28db6684fd1d9c3d50b8bb63ad64cb38a46b9dad788b47";
            private String archiveMember = "UthmanicWarsh_v2-1 data/warshData_v2-1.json";
            private String cacheDir = "./data/quran-sources";
            /** Base URL of the free KFGQPC Warsh SVG page artwork on the quran.ws CDN; blank disables artwork. */
            private String pageArtworkBaseUrl = "https://cdn.quran.ws/svg/pages/v1.1.1/warsh-kfqc/";
        }

        @Getter @Setter
        public static class FreeWarshAudio {
            private String sourceName = "EveryAyah.com";
            private String sourceUrl = "https://everyayah.com/";
            private String licenseName = "EveryAyah.com free non-commercial use (credit reciter, link back, no alteration)";
            private String licenseUrl = "https://github.com/Abdalla-Eldoumani/maqra/blob/main/RIGHTS.md";
            private String notes = "Auto-seeded free Warsh audio metadata. EveryAyah.com publishes no site-wide license; terms follow Maqra RIGHTS.md: credit the reciter and EveryAyah.com, link back, non-commercial use, do not alter recordings.";
            /** Reciters to seed from EveryAyah Warsh folders; each folder is read independently. */
            private List<ReciterSource> reciters = new ArrayList<>();

            @Getter @Setter
            public static class ReciterSource {
                private String code;
                private String nameAr;
                private String nameEn;
                private String description;
                /** EveryAyah folder URL containing one MP3 per ayah in the folder's numbering. */
                private String sourceBaseUrl;
                /** Folder MP3 bitrate used to estimate segment durations from the listed file size. */
                private int bitrateKbps = 128;
                /**
                 * When true, the EveryAyah folder uses Hafs ayah numbering. Each Warsh ayah is
                 * mapped to its Hafs source file through the bundled 1:1 ayah map; split, merged,
                 * shifted or unnumbered ayahs are skipped. Leave false for folders already
                 * numbered in Warsh order.
                 */
                private boolean hafsNumbered = false;
                /** Surahs intentionally skipped for this folder (for example known Warsh-numbering mismatches). */
                private List<Integer> skipSurahs = new ArrayList<>();
                private String attributionText;
            }
        }
    }

    @Getter @Setter
    public static class Jobs {
        private boolean enabled = true;
        private int scheduleGenerationHorizonWeeks = 10;
        private long outboxIntervalMs = 2000;
        private long reminderIntervalMs = 60000;
        private int reminderLeadMinutes = 1440;
        private long scanIntervalMs = 5000;
        private long exportIntervalMs = 3000;
        private String sessionGenerationCron = "0 0 1 * * *";
        private String absenceDetectionCron = "0 30 2 * * *";
    }

    @Getter @Setter
    public static class Policy {
        private int consecutiveAbsenceThreshold = 3;
        private int rollingAbsenceWindowDays = 30;
        private int rollingAbsenceThreshold = 5;
        private boolean countExcusedAbsences = false;
        private boolean allowPartialAttendance = false;
        private boolean teacherCanMarkAttendance = true;
        private boolean teacherCanManageMemberships = false;
        private boolean responsibleCanViewCorrections = false;
        private boolean responsibleCanReviewVerseActivity = false;
        private boolean attendanceImageAllowAbsentNames = true;
        private boolean studentAudioSubmissionsEnabled = true;
        private int defaultVerseActivityDeadlineHours = 24;
    }

    @Getter @Setter
    public static class Export {
        /** Optional path to a licensed Unicode font supporting Arabic (e.g. Noto Naskh Arabic). */
        private String pdfFontPath = "";
    }

    @Getter @Setter
    public static class Keycloak {
        private boolean adminEnabled = true;
        private String serverUrl = "http://localhost:8081";
        private String realm = "quran-platform";
        private String clientId = "quran-platform-admin";
        private String clientSecret = "dev-only-change-me-admin-secret";
        private String defaultRedirectUri = "http://localhost:4200/*";
    }


    @Getter @Setter
    public static class Clients {
        private String accessUrl = "http://localhost:8101";
        private String quranUrl = "http://localhost:8102";
        private String classroomUrl = "http://localhost:8103";
        private String learningUrl = "http://localhost:8104";
        private String notificationUrl = "http://localhost:8105";
        private String reportingUrl = "http://localhost:8106";
        private String adminUrl = "http://localhost:8107";
        /** Shared secret used only for service-to-service /internal calls. Replace in production or use mTLS. */
        private String internalApiKey = "dev-internal-api-key-change-me";
        private int connectTimeoutMs = 2000;
        private int readTimeoutMs = 10000;
        private int maxRetries = 1;
        private int circuitFailureThreshold = 5;
        private long circuitOpenMs = 30000;
        /** Relay domain events from each service outbox to notification-service over HTTP. Disabled in notification-service itself. */
        private boolean eventsRelayEnabled = true;
    }

    @Getter @Setter
    public static class Integrations {
        private boolean emailEnabled = false;
        private String fromEmail = "no-reply@example.invalid";
        private boolean whatsappEnabled = false;
        private String whatsappApiUrl = "";
        private String whatsappToken = "";
        private String whatsappPhoneNumberId = "";
    }
}
