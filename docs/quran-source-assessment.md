# Warsh Quran Dataset — Source Assessment

Status: **resolved — the King Fahd Glorious Quran Printing Complex (KFGQPC) permits free use of its
digital Mushaf in websites and software.** The platform now imports the free KFGQPC Uthmanic
Warsh v2.1 dataset at startup and serves free KFGQPC Warsh Mushaf page artwork.

## KFGQPC usage rights (confirmed)

KFGQPC publishes a complete free digital copy of Mus'haf al-Madinah (Illustrator files, PDFs,
high-quality images and a TrueType font). The published usage-rights statement says:

> "Mus'haf al-Madinah in these previous formats can be used for free in all personal, individual
> businesses, in works of governmental departments & agencies, in the publications of both
> private and national institutions, also suitable for Qur'an printing, digital publishing, &
> for media use, can be used also in websites, software, and other similar intermediates."

The Arabic text is authoritative. The only restriction is on printing and importing printed
Mushafs inside Saudi Arabia for commercial sale (Royal Decrees 136/8 of 1/2/1406 AH and
9/B/46356 of 28/9/1424 AH). Digital use in websites and software is explicitly free.

The statement is reproduced in Arabic and English in
[`quran-ws/quran-text`](https://github.com/quran-ws/quran-text/blob/main/LICENSE). The
unaltered KFGQPC files are archived with checksums in
[`quran-ws/kfgqpc-resources`](https://github.com/quran-ws/kfgqpc-resources).

## Integrated free sources

| Resource | Source | Checksum / version | Licence / terms |
|---|---|---|---|
| Warsh text and page layout (JSON) | `UthmanicWarsh_v2-1.zip` → `warshData_v2-1.json`, official URL `https://download.qurancomplex.gov.sa/resources_dev/UthmanicWarsh_v2-1.zip`, reachable mirror `https://cdn.quran.ws/KFGQPC/resources/quran-dev/uthmanic-warsh/UthmanicWarsh_v2-1.zip` | Archive SHA-256 `d847a7e7002dfbed5d28db6684fd1d9c3d50b8bb63ad64cb38a46b9dad788b47`; 2022-09-07 | KFGQPC free usage rights (websites and software); mirror attribution via quran.ws (CC BY 4.0 data notice) |
| Warsh Mushaf page artwork (SVG) | `https://cdn.quran.ws/svg/pages/v1.1.1/warsh-kfqc/{001..604}.svg` from [`quran-ws/quran-svg`](https://github.com/quran-ws/quran-svg) | Release `v1.1.1` | KFGQPC terms for artwork; CC BY 4.0 for metadata/polygon layer (attribution waived inside a product) |
| Uthmanic Warsh font (not bundled) | `UthmanicWarsh_v2-1.zip` → `font/uthmanic_warsh_v21.ttf` | Same archive SHA-256 | KFGQPC free usage rights |
| Text metadata, cross-riwaya data (optional) | [`quran-ws/quran-text`](https://github.com/quran-ws/quran-text) | `data/mushaf/warsh.json` (2,167,208 bytes, SHA-256 `4304dfe9…bccd7`) | CC BY 4.0 for the work; KFGQPC terms for the text |

The official `download.qurancomplex.gov.sa` host serves Saudi Arabia only. The quran.ws CDN
mirror serves the same bytes; the startup downloader verifies the archive SHA-256 above before
using it.

## Free Warsh audio (separate from KFGQPC text rights)

KFGQPC's usage rights cover the Mushaf text, images and font, not audio recitations. For audio
the platform uses the free **EveryAyah.com** Warsh sets (one CBR MP3 per ayah; directory
listings give file names and byte sizes):

| Reciter code | Reciter | EveryAyah folder | Files / bitrate | Seeding rule |
|---|---|---|---|---|
| `abdul-basit-warsh` | Sheikh Abdul Basit Abdus Samad | `warsh_Abdul_Basit_128kbps` | 6,214 MP3 / 128 kbps | Warsh-numbered folder: seed surahs whose file count matches the KFGQPC Warsh ayah count (112 surahs; skips 26 and 67) |
| `ibrahim-al-dosary-warsh` | Sheikh Ibrahim Al-Dosary | `warsh_ibrahim_aldosary_128kbps` | 6,236 MP3 / 128 kbps | Hafs-numbered folder: map Warsh ayahs 1:1 through the bundled ayah map and seed contiguous playable runs (6,019 ayahs across 113 surahs; 195 ayahs skipped) |
| `yassin-al-jazaery-warsh` | Sheikh Yassin Al-Jazaery | `warsh_yassin_al_jazaery_64kbps` | 6,237 MP3 / 64 kbps (includes an extra `001000.mp3` basmala file) | Hafs-numbered folder: same 1:1 mapping and 113-surah coverage (the extra basmala file is not used) |

Rights status applies to all three folders: EveryAyah publishes **no site-wide licence**.
Recorded terms (mirrored in [`Maqra RIGHTS.md`](https://github.com/Abdalla-Eldoumani/maqra/blob/main/RIGHTS.md)):
credit the reciter and EveryAyah.com, link back to `https://everyayah.com/`, use for
**non-commercial** purposes, do not alter the recordings. Copyright remains with the reciter and
publishers. Each asset stores reciter-specific attribution, e.g. “Recitation by Sheikh Ibrahim
Al-Dosary (Warsh 'an Nafi') via EveryAyah.com. Free for non-commercial use; credit the reciter
and link back to https://everyayah.com/. Do not alter the recordings.”

Because this is a free, non-commercial permission (not a commercial licence), set
`APP_QURAN_AUTO_IMPORT_WARSH_AUDIO=false` before using the platform commercially or replace the
source through the admin audio API. The audio player shows the attribution and link.

### Audio ayah numbering limitation

The EveryAyah Abdul Basit Warsh set has 6,214 files and follows Warsh ayah numbering for **112
surahs**. In two surahs the file numbering differs from the KFGQPC Warsh Mushaf used by the
reader:

- Surah 26 (Ash-Shu'ara'): 227 files vs 226 Warsh ayahs (a Hafs-style split/merge).
- Surah 67 (Al-Mulk): 30 files vs 31 Warsh ayahs (one Warsh ayah is split in Hafs).

The seeder compares the file count for every surah with the edition's ayah count and **skips
surahs 26 and 67** so audio is never attached to the wrong ayah. The playback plan reports
those ayahs as missing audio.

The other EveryAyah Warsh folders (Ibrahim Al-Dosary and Yassin Al-Jazaery) use Hafs numbering
in every surah. Matching file count alone is not sufficient because individual ayah boundaries
can be split, merged, shifted or unnumbered between Hafs and Warsh. The seeder therefore uses a
bundled 1:1 mapping (`quran-service/src/main/resources/audio/warsh-ayah-map.tsv`, 6,019
entries) derived from `quran-ws/quran-text`'s
`data/ayah-map.json` (format `quran-ayah-map` v1.0, generated 2026-09-08). Only entries whose
relation is `same` and where exactly one Hafs ayah maps to one Warsh ayah are kept; no Quran
text is included. The quran.ws data is licensed CC BY 4.0; its LICENSE waives the attribution
requirement inside a product, and the source is credited here and in the TSV header.

The mapping covers all **113 surahs** that have at least one aligned ayah and **6,019 of the
6,214 Warsh ayahs** (e.g. surah 1 maps Warsh ayahs 1–5 to Hafs files 2–6). The remaining 195
ayahs in 59 surahs are split, merged, shifted or unnumbered; surah 103 has no 1:1 ayah at all.
The seeder creates one verified audio asset per contiguous run of aligned ayahs (208 runs in
total), so a Warsh ayah is only attached to its exact Hafs-numbered recording. Split, merged,
shifted and unnumbered ayahs are left without audio rather than approximated; the playback plan
reports them in `missingAyahs`. Coverage includes the previously skipped surahs (for example
surah 1 and surah 2), while the 55 fully aligned surahs remain single whole-surah assets. The
mapping and rules live in `quran-service/.../audio/provider/WarshAyahMapping.java` and are
covered by unit tests.

Playback resolution treats missing audio as an incomplete plan, not an HTTP error: when a
requested range has no verified segments the API still returns `200` with `complete=false`,
the requested `missingAyahs`, and `segments=[]`; when some ayahs have audio, those segments
are returned alongside `missingAyahs`. The UI shows the missing ayah numbers and a localized
hint instead of a raw error message.

### Automatic audio seed

`seedFreeWarshAudioIfEnabled()` runs after the Warsh edition is published:

- Controlled by `app.quran.auto-import-free-warsh-audio`
  (`APP_QURAN_AUTO_IMPORT_WARSH_AUDIO`, default `true`). Tests set it to `false`.
- Reciters are configured as a list under `app.quran.free-warsh-audio.reciters`: code, Arabic and
  English name, description, EveryAyah folder URL, bitrate, `hafsNumbered` (map Hafs-numbered
  files through the bundled 1:1 Warsh ayah map), optional `skipSurahs` and attribution text.
  Common source, licence and notes are configured once alongside the list.
  `APP_QURAN_WARSH_AUDIO_BASE_URL` still overrides the Abdul Basit folder URL.
- For each reciter with unseeded eligible ayahs/surahs, reads its EveryAyah directory listing
  once, creates the reciter if missing, reuses or creates a verified audio attribution, and
  creates verified `AudioAsset` rows (one per eligible surah, or one per contiguous mapped run
  for `hafsNumbered` folders) with one segment per ayah. Each segment points to its per-ayah
  MP3 URL; duration is estimated from the listed byte size and the configured CBR bitrate
  (`bytes / (kbps / 8)` plus a safety margin) because no separate timing file is used.
- Idempotent per reciter and mapped run/surah: already covered ranges are skipped without
  creating duplicates, a fully covered reciter skips the listing download, and a failure for
  one reciter is logged without blocking the others.
- Streaming gives no modification of the recordings; playback speed/repeat controls are
  client-side only and nothing is re-published.

## Automatic startup import

`quran-service`'s `QuranStartupSeeder` runs `QuranSeedService.seedFreeWarshEditionIfEnabled()`
(isolated per step so one seeding failure does not block startup):

- Controlled by `app.quran.auto-import-free-warsh` (`APP_QURAN_AUTO_IMPORT_WARSH`, default
  `true`). Tests set it to `false` so they stay offline.
- `FreeWarshArchiveSource` downloads the archive (or reuses the cached copy in
  `APP_QURAN_WARSH_CACHE_DIR`, default `./data/quran-sources`), verifies the SHA-256, and
  extracts `UthmanicWarsh_v2-1 data/warshData_v2-1.json`.
- The JSON is imported through the normal admin import pipeline with checksum, source URL,
  licence and attribution metadata, validated (114 surahs, 6,214 ayahs, 604 pages, contiguous
  numbering, non-empty text), then published as edition `kfgqpc-warsh-v2-1`.
- Idempotent: if the edition code already exists, nothing is downloaded or imported. A download
  or validation failure is logged and does not stop application startup.
- Page regions remain **normalized 15-line approximations** (`coordinateSpace=NORMALIZED_LINES_15`,
  `normalized=true`) derived from KFGQPC line metadata; they are not glyph-precise polygons.
- The Warsh text embeds its numbered ayah marks as the KFGQPC font's private symbol range
  (`U+FC00..U+FD1D`). The frontend therefore bundles the matching
  `UthmanicWarsh_v2-1/font/uthmanic_warsh_v21.ttf` font (`frontend/public/fonts/`) from the
  same free archive; rendering the text with a generic Naskh font shows incorrect ayah marks.

## Reader APIs and page artwork

The existing reader APIs are unchanged:

- `POST /api/v1/admin/quran/imports` (platform admin, multipart) still supports manual imports
  with arbitrary provider metadata; `kfgqpc-warsh-json` parses the official JSON format.
- `GET /api/v1/quran/pages/{pageNumber}?editionId=` returns the page and its ayah regions. For
  the `kfgqpc-warsh-v2-1` edition, when no stored image object exists, `imageUrl` points to the
  free quran.ws CDN SVG page (`APP_QURAN_WARSH_PAGE_ARTWORK_BASE_URL`; set to empty to disable
  artwork). The frontend renders it in the existing Mushaf viewer and falls back to text flow
  when no image is returned.
- `SyntheticTestProvider` remains test-only and disabled by default
  (`app.quran.allow-synthetic-provider=false`).

## Verification checklist for operators

1. After first startup, confirm logs show `Seeded free KFGQPC Warsh edition kfgqpc-warsh-v2-1`
   and check `GET /api/v1/quran/editions` returns 6,214 ayahs, 114 surahs and 604 pages.
2. Verify the cached archive checksum matches
   `d847a7e7002dfbed5d28db6684fd1d9c3d50b8bb63ad64cb38a46b9dad788b47`.
3. Spot-check pages and ayahs against an authorised printed Warsh Mushaf before production use;
   the publisher is responsible for verifying published Quran text.
4. To pin a different release or mirror, override `APP_QURAN_WARSH_SOURCE_URL` and update the
   checksum in `application.yml` (or import a new edition code through the admin API so
   historical edition/ayah UUIDs remain stable).
