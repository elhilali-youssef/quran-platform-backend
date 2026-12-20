package com.example.quranplatform.bootstrap;

import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

/** Idempotent learning-service startup seeding. */
@Component
@RequiredArgsConstructor
public class LearningStartupSeeder implements ApplicationRunner {
    private static final Logger log = LoggerFactory.getLogger(LearningStartupSeeder.class);
    private final LearningSeedService seedService;

    @Override
    public void run(ApplicationArguments args) {
        try { seedService.seedTajweedRules(); }
        catch (Exception ex) { log.error("Startup seed step 'tajweed-rules' failed and was skipped", ex); }
        try { seedService.seedCourseTemplates(); }
        catch (Exception ex) { log.error("Startup seed step 'course-templates' failed and was skipped", ex); }
    }
}
