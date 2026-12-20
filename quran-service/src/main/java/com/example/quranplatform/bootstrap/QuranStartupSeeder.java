package com.example.quranplatform.bootstrap;

import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

/** Idempotent quran-service startup seeding; a failure in one step does not prevent startup. */
@Component
@RequiredArgsConstructor
public class QuranStartupSeeder implements ApplicationRunner {
    private static final Logger log = LoggerFactory.getLogger(QuranStartupSeeder.class);
    private final QuranSeedService seedService;

    @Override
    public void run(ApplicationArguments args) {
        runStep("riwayat", seedService::seedRiwayat);
        runStep("free-warsh-edition", seedService::seedFreeWarshEditionIfEnabled);
        runStep("free-warsh-audio", seedService::seedFreeWarshAudioIfEnabled);
        runStep("synthetic-edition", seedService::seedSyntheticEditionIfEnabled);
    }

    private void runStep(String name, Runnable step) {
        try { step.run(); } catch (Exception ex) { log.error("Startup seed step '{}' failed and was skipped", name, ex); }
    }
}
