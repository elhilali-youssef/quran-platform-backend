package com.example.quranplatform.bootstrap;

public interface QuranSeedService {
    void seedRiwayat();
    void seedSyntheticEditionIfEnabled();
    void seedFreeWarshEditionIfEnabled();
    void seedFreeWarshAudioIfEnabled();
}
