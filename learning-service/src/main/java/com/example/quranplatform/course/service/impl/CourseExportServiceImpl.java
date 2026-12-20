package com.example.quranplatform.course.service.impl;

import com.example.quranplatform.common.audit.AuditService;
import com.example.quranplatform.common.config.AppProperties;
import com.example.quranplatform.common.error.ApiException;
import com.example.quranplatform.common.error.ErrorCodes;
import com.example.quranplatform.common.security.CurrentUser;
import com.example.quranplatform.common.storage.ObjectStorage;
import com.example.quranplatform.course.dto.CreateExportRequest;
import com.example.quranplatform.course.dto.ExportDownloadDto;
import com.example.quranplatform.course.dto.ExportJobDto;
import com.example.quranplatform.course.entity.Course;
import com.example.quranplatform.course.entity.CourseExportJob;
import com.example.quranplatform.course.entity.CourseLesson;
import com.example.quranplatform.course.entity.CourseModule;
import com.example.quranplatform.course.entity.CourseStatus;
import com.example.quranplatform.course.entity.CourseVersion;
import com.example.quranplatform.course.entity.ExportFormat;
import com.example.quranplatform.course.entity.ExportJobStatus;
import com.example.quranplatform.course.repository.CourseExportJobRepository;
import com.example.quranplatform.course.repository.CourseLessonRepository;
import com.example.quranplatform.course.repository.CourseModuleRepository;
import com.example.quranplatform.course.repository.CourseRepository;
import com.example.quranplatform.course.repository.CourseVersionRepository;
import com.example.quranplatform.course.repository.LessonBlockRepository;
import com.example.quranplatform.course.service.CourseAccessService;
import com.example.quranplatform.course.service.CourseExportService;
import com.example.quranplatform.access.client.AccessInternalClient;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.lowagie.text.Document;
import com.lowagie.text.Element;
import com.lowagie.text.Font;
import com.lowagie.text.PageSize;
import com.lowagie.text.Paragraph;
import com.lowagie.text.pdf.BaseFont;
import com.lowagie.text.pdf.PdfWriter;
import lombok.RequiredArgsConstructor;
import org.apache.poi.xslf.usermodel.XMLSlideShow;
import org.apache.poi.xslf.usermodel.XSLFSlide;
import org.apache.poi.xslf.usermodel.XSLFTextBox;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.awt.Rectangle;
import java.io.ByteArrayOutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class CourseExportServiceImpl implements CourseExportService {
    private static final Logger log = LoggerFactory.getLogger(CourseExportServiceImpl.class);
    private final CourseAccessService access;
    private final CourseRepository courseRepository;
    private final CourseVersionRepository versionRepository;
    private final CourseModuleRepository moduleRepository;
    private final CourseLessonRepository lessonRepository;
    private final LessonBlockRepository blockRepository;
    private final CourseExportJobRepository jobRepository;
    private final AccessInternalClient groupAccess;
    private final ObjectStorage objectStorage;
    private final AuditService auditService;
    private final AppProperties properties;
    private final ObjectMapper objectMapper;

    @Transactional
    public ExportJobDto createExport(CurrentUser actor, UUID courseId, CreateExportRequest req) {
        Course course = access.requireCanEditCourse(actor, access.requireCourse(courseId));
        if (req.idempotencyKey() != null && !req.idempotencyKey().isBlank()) {
            var existing = jobRepository.findByRequestedByAndIdempotencyKey(actor.id(), req.idempotencyKey().trim());
            if (existing.isPresent()) return toDto(existing.get());
        }
        if (course.getStatus() == CourseStatus.ARCHIVED) throw new ApiException(HttpStatus.CONFLICT, ErrorCodes.INVALID_STATE, "Archived courses cannot be exported.");
        if (req.format() == null) throw ApiException.badRequest(ErrorCodes.VALIDATION_FAILED, "format is required (PDF or PPTX).");
        UUID versionId = req.versionId() != null ? req.versionId() : course.getCurrentVersionId();
        if (versionId == null) versionId = versionRepository.findFirstByCourseIdOrderByVersionNumberDesc(courseId).map(CourseVersion::getId).orElseThrow(() -> ApiException.notFound("Course version"));
        CourseVersion version = access.requireVersionOfCourse(course, versionId);
        CourseExportJob job = new CourseExportJob();
        job.setId(UUID.randomUUID());
        job.setCourseId(courseId);
        job.setCourseVersionId(version.getId());
        job.setFormat(req.format());
        job.setStatus(ExportJobStatus.PENDING);
        job.setRequestedBy(actor.id());
        job.setIdempotencyKey(req.idempotencyKey() == null || req.idempotencyKey().isBlank() ? null : req.idempotencyKey().trim());
        job = jobRepository.save(job);
        auditService.record(actor.id(), actor.keycloakSubject(), "COURSE_EXPORT_REQUESTED", "COURSE_EXPORT_JOB", job.getId().toString(), null,
                Map.of("courseId", courseId.toString(), "versionId", version.getId().toString(), "format", job.getFormat().name()), null);
        return toDto(job);
    }

    @Transactional(readOnly = true)
    public ExportJobDto getJob(CurrentUser actor, UUID jobId) {
        CourseExportJob job = requireAuthorizedJob(actor, jobId);
        return toDto(job);
    }

    @Transactional(readOnly = true)
    public ExportDownloadDto download(CurrentUser actor, UUID jobId) {
        CourseExportJob job = requireAuthorizedJob(actor, jobId);
        if (job.getStatus() != ExportJobStatus.COMPLETED || job.getOutputObjectKey() == null) {
            throw new ApiException(HttpStatus.CONFLICT, ErrorCodes.INVALID_STATE, "The export is not completed yet.");
        }
        long ttl = properties.getSecurity().getDownloadTokenTtlSeconds();
        String url = objectStorage.createDownloadUrl(job.getOutputObjectKey(), "course-export-" + job.getId() + (job.getFormat() == ExportFormat.PDF ? ".pdf" : ".pptx"), ttl);
        auditService.record(actor.id(), actor.keycloakSubject(), "COURSE_EXPORT_DOWNLOAD_LINK_ISSUED", "COURSE_EXPORT_JOB", jobId.toString(), null, null, null);
        return new ExportDownloadDto(jobId, url, ttl, job.getOutputContentType());
    }

    @Transactional(readOnly = true)
    public List<ExportJobDto> listJobs(CurrentUser actor, UUID courseId) {
        Course course = access.requireCourse(courseId);
        boolean coordinator = course.getGroupId() != null && groupAccess.canCoordinateGroup(actor, course.getGroupId());
        if (!(actor.platformAdmin() || access.canEditCourse(actor, course) || coordinator)) {
            throw new ApiException(HttpStatus.FORBIDDEN, ErrorCodes.GROUP_ACCESS_DENIED, "Only course editors or coordinators can view export jobs.");
        }
        return jobRepository.findByCourseIdOrderByCreatedAtDesc(courseId).stream().map(this::toDto).toList();
    }

    private CourseExportJob requireAuthorizedJob(CurrentUser actor, UUID jobId) {
        CourseExportJob job = jobRepository.findById(jobId).orElseThrow(() -> ApiException.notFound("Course export job"));
        Course course = access.requireCourse(job.getCourseId());
        boolean coordinator = course.getGroupId() != null && groupAccess.canCoordinateGroup(actor, course.getGroupId());
        if (!(actor.platformAdmin() || job.getRequestedBy().equals(actor.id()) || access.canEditCourse(actor, course) || coordinator)) {
            throw new ApiException(HttpStatus.FORBIDDEN, ErrorCodes.GROUP_ACCESS_DENIED, "You do not have access to this export job.");
        }
        return job;
    }

    /** Processes one export job. Always persists terminal status (COMPLETED/FAILED) instead of leaving jobs stuck. */
    @Transactional
    public void processJob(UUID jobId) {
        CourseExportJob job = jobRepository.findById(jobId).orElse(null);
        if (job == null || job.getStatus() != ExportJobStatus.PENDING) return;
        job.setStatus(ExportJobStatus.PROCESSING);
        job.setProgress(10);
        job.setStartedAt(Instant.now());
        job = jobRepository.save(job);
        try {
            Course course = courseRepository.findById(job.getCourseId()).orElseThrow(() -> ApiException.notFound("Course"));
            CourseVersion version = versionRepository.findById(job.getCourseVersionId()).orElseThrow(() -> ApiException.notFound("Course version"));
            ExportModel model = buildModel(course, version);
            byte[] bytes;
            String contentType;
            String ext;
            if (job.getFormat() == ExportFormat.PDF) {
                bytes = renderPdf(model);
                contentType = "application/pdf";
                ext = ".pdf";
            } else {
                bytes = renderPptx(model);
                contentType = "application/vnd.openxmlformats-officedocument.presentationml.presentation";
                ext = ".pptx";
            }
            String key = "exports/courses/" + course.getId() + "/" + job.getId() + "/export" + ext;
            objectStorage.put(key, bytes, contentType);
            job.setOutputObjectKey(key);
            job.setOutputContentType(contentType);
            job.setStatus(ExportJobStatus.COMPLETED);
            job.setProgress(100);
            job.setCompletedAt(Instant.now());
            jobRepository.save(job);
            auditService.record(job.getRequestedBy(), "system", "COURSE_EXPORT_COMPLETED", "COURSE_EXPORT_JOB", jobId.toString(), null,
                    Map.of("format", job.getFormat().name(), "bytes", bytes.length), null);
        } catch (ApiException e) {
            fail(job, e.getCode(), e.getMessage());
        } catch (Exception e) {
            log.error("Course export job {} failed", jobId, e);
            fail(job, "EXPORT_FAILED", "Export generation failed: " + e.getMessage());
        }
    }

    private void fail(CourseExportJob job, String code, String message) {
        job.setStatus(ExportJobStatus.FAILED);
        job.setErrorCode(code);
        job.setErrorMessage(message == null ? "Export failed" : message.length() > 1900 ? message.substring(0, 1900) : message);
        job.setCompletedAt(Instant.now());
        jobRepository.save(job);
        log.warn("Course export job {} failed with {}: {}", job.getId(), code, message);
    }

    private record LessonModel(String title, Integer durationMinutes, List<String> objectives, List<BlockModel> blocks) {}
    private record BlockModel(String type, Map<String, Object> content, Map<String, Object> settings) {}
    private record ModuleModel(String title, List<LessonModel> lessons) {}
    private record ExportModel(String title, String description, int versionNumber, List<ModuleModel> modules) {}

    private ExportModel buildModel(Course course, CourseVersion version) {
        List<ModuleModel> modules = new ArrayList<>();
        for (CourseModule m : moduleRepository.findByCourseVersionIdOrderByOrderIndexAsc(version.getId())) {
            List<LessonModel> lessons = new ArrayList<>();
            for (CourseLesson l : lessonRepository.findByCourseModuleIdOrderByOrderIndexAsc(m.getId())) {
                List<String> objectives = l.getObjectivesJson() == null ? List.of() : readStringList(l.getObjectivesJson());
                List<BlockModel> blocks = blockRepository.findByLessonIdOrderByOrderIndexAsc(l.getId()).stream()
                        .map(b -> new BlockModel(b.getType(), readMap(b.getContentJson()), b.getSettingsJson() == null ? null : readMap(b.getSettingsJson())))
                        .toList();
                lessons.add(new LessonModel(l.getTitle(), l.getDurationMinutes(), objectives, blocks));
            }
            modules.add(new ModuleModel(m.getTitle(), lessons));
        }
        return new ExportModel(course.getTitle(), course.getDescription(), version.getVersionNumber(), modules);
    }

    // ---- PDF (OpenPDF) ----
    private byte[] renderPdf(ExportModel model) throws Exception {
        BaseFont baseFont = resolvePdfFont();
        Font titleFont = new Font(baseFont, 20);
        Font h1 = new Font(baseFont, 15);
        Font h2 = new Font(baseFont, 12);
        Font body = new Font(baseFont, 10);
        Font small = new Font(baseFont, 8);
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        Document document = new Document(PageSize.A4, 42, 42, 48, 48);
        PdfWriter.getInstance(document, out);
        document.open();
        addPdf(document, model.title(), titleFont, Element.ALIGN_CENTER);
        if (model.description() != null && !model.description().isBlank()) addPdf(document, model.description(), body, Element.ALIGN_RIGHT);
        addPdf(document, "Version " + model.versionNumber() + " • Generated " + Instant.now(), small, Element.ALIGN_LEFT);
        for (ModuleModel module : model.modules()) {
            document.newPage();
            addPdf(document, module.title(), h1, Element.ALIGN_RIGHT);
            for (LessonModel lesson : module.lessons()) {
                String heading = lesson.title() + (lesson.durationMinutes() == null ? "" : "  (" + lesson.durationMinutes() + " min)");
                addPdf(document, heading, h2, Element.ALIGN_RIGHT);
                for (String objective : lesson.objectives()) addPdf(document, "• " + objective, body, Element.ALIGN_RIGHT);
                for (BlockModel block : lesson.blocks()) {
                    for (String line : renderBlockLines(block.type(), block.content())) addPdf(document, line, body, Element.ALIGN_RIGHT);
                }
            }
        }
        document.close();
        return out.toByteArray();
    }

    private void addPdf(Document document, String text, Font font, int alignment) throws Exception {
        if (text == null || text.isBlank()) return;
        Paragraph p = new Paragraph(text, font);
        p.setAlignment(alignment);
        p.setSpacingAfter(6f);
        document.add(p);
    }

    private BaseFont resolvePdfFont() {
        List<String> candidates = new ArrayList<>();
        if (properties.getExport().getPdfFontPath() != null && !properties.getExport().getPdfFontPath().isBlank()) {
            candidates.add(properties.getExport().getPdfFontPath());
        }
        candidates.add("/usr/share/fonts/truetype/noto/NotoNaskhArabic-Regular.ttf");
        candidates.add("/usr/share/fonts/truetype/dejavu/DejaVuSans.ttf");
        candidates.add("/usr/share/fonts/truetype/noto/NotoSansArabic-Regular.ttf");
        candidates.add("/Library/Fonts/Arial Unicode.ttf");
        for (String candidate : candidates) {
            if (Files.isRegularFile(Path.of(candidate))) {
                try { return BaseFont.createFont(candidate, BaseFont.IDENTITY_H, BaseFont.EMBEDDED); }
                catch (Exception e) { log.warn("Unable to load PDF font {}: {}", candidate, e.getMessage()); }
            }
        }
        throw new ApiException(HttpStatus.SERVICE_UNAVAILABLE, ErrorCodes.FEATURE_DISABLED,
                "No Unicode font supporting Arabic was found for PDF export. Configure app.export.pdf-font-path with a licensed Arabic font such as Noto Naskh Arabic.");
    }

    // ---- PPTX (Apache POI, editable text slides) ----
    private byte[] renderPptx(ExportModel model) throws Exception {
        try (XMLSlideShow ppt = new XMLSlideShow(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            XSLFSlide titleSlide = ppt.createSlide();
            addTextBox(titleSlide, model.title(), 40, 60, 640, 100, 32);
            addTextBox(titleSlide, (model.description() == null ? "" : model.description()) + "\nVersion " + model.versionNumber(), 40, 170, 640, 160, 18);
            for (ModuleModel module : model.modules()) {
                XSLFSlide moduleSlide = ppt.createSlide();
                addTextBox(moduleSlide, module.title(), 40, 40, 640, 80, 28);
                for (LessonModel lesson : module.lessons()) {
                    XSLFSlide lessonSlide = ppt.createSlide();
                    addTextBox(lessonSlide, lesson.title() + (lesson.durationMinutes() == null ? "" : " (" + lesson.durationMinutes() + " min)"), 40, 30, 640, 60, 24);
                    StringBuilder sb = new StringBuilder();
                    for (String objective : lesson.objectives()) sb.append("• ").append(objective).append("\n");
                    for (BlockModel block : lesson.blocks()) {
                        for (String line : renderBlockLines(block.type(), block.content())) sb.append(line).append("\n");
                    }
                    if (sb.length() > 3500) sb.setLength(3500);
                    addTextBox(lessonSlide, sb.toString(), 40, 100, 640, 400, 14);
                }
            }
            ppt.write(out);
            return out.toByteArray();
        }
    }

    private void addTextBox(XSLFSlide slide, String text, int x, int y, int w, int h, int fontSize) {
        XSLFTextBox box = slide.createTextBox();
        box.setAnchor(new Rectangle(x, y, w, h));
        box.setText(text == null ? "" : text);
        if (!box.getTextParagraphs().isEmpty() && !box.getTextParagraphs().get(0).getTextRuns().isEmpty()) {
            box.getTextParagraphs().get(0).getTextRuns().get(0).setFontSize((double) fontSize);
        }
    }

    // ---- Shared renderer specification: deterministic text lines for each block type ----
    @SuppressWarnings("unchecked")
    private List<String> renderBlockLines(String type, Map<String, Object> c) {
        List<String> lines = new ArrayList<>();
        switch (type) {
            case "TEXT" -> {
                if (c.get("heading") != null) lines.add("[" + c.get("heading") + "]");
                if (c.get("text") != null) lines.add(String.valueOf(c.get("text")));
            }
            case "QURAN_AYAH" -> lines.add("Quran ayah reference: surah " + c.get("surahNumber") + ", ayah " + c.get("ayahNumber")
                    + " (edition " + c.get("editionId") + "). Open the Quran reader in the platform for the canonical text." + (c.get("note") == null ? "" : " Note: " + c.get("note")));
            case "TAJWEED_RULE" -> lines.add("Tajweed rule reference: " + c.get("ruleId") + (c.get("note") == null ? "" : " — " + c.get("note")));
            case "IMAGE" -> lines.add("Image: " + (c.get("caption") == null ? (c.get("alt") == null ? "see platform" : c.get("alt")) : c.get("caption")) + " (media available in the platform)");
            case "FILE_ATTACHMENT" -> lines.add("Attachment: " + (c.get("label") == null ? "see platform" : c.get("label")) + " (available in the platform)");
            case "AUDIO" -> lines.add("Audio: " + (c.get("title") == null ? "see platform player" : c.get("title")));
            case "YOUTUBE_VIDEO", "EXTERNAL_VIDEO" -> lines.add((c.get("title") == null ? "Video" : c.get("title")) + ": " + c.get("url"));
            case "BLACKBOARD_REFERENCE" -> lines.add("Blackboard: " + (c.get("label") == null ? c.get("blackboardId") : c.get("label")) + " (open in the session workspace)");
            case "CALLOUT" -> lines.add((c.get("title") == null ? "[" + c.get("variant") + "]" : "[" + c.get("variant") + "] " + c.get("title")) + ": " + c.get("text"));
            case "TABS", "ACCORDION", "STEPPER" -> {
                List<Map<String, Object>> items = (List<Map<String, Object>>) c.getOrDefault(type.equals("TABS") ? "tabs" : type.equals("ACCORDION") ? "items" : "steps", List.of());
                int i = 1;
                for (Map<String, Object> it : items) { lines.add(i++ + ". " + it.get("title") + ": " + it.get("text")); }
            }
            case "FLASHCARD" -> {
                List<Map<String, Object>> cards = (List<Map<String, Object>>) c.getOrDefault("cards", List.of());
                int i = 1;
                for (Map<String, Object> card : cards) lines.add("Card " + (i++) + ": " + card.get("front") + " → " + card.get("back"));
            }
            case "DIAGRAM" -> {
                lines.add("Diagram" + (c.get("title") == null ? "" : ": " + c.get("title")) + " (interactive diagram available in the platform)");
                List<Map<String, Object>> nodes = (List<Map<String, Object>>) c.getOrDefault("nodes", List.of());
                StringBuilder sb = new StringBuilder("Nodes: ");
                for (Map<String, Object> n : nodes) sb.append(n.get("label")).append("  ");
                lines.add(sb.toString());
            }
            case "QUIZ" -> lines.add("Quiz: " + (c.get("title") == null ? "available in the platform" : c.get("title")) + " (complete it online)");
            case "REFLECTION" -> lines.add("Reflection: " + c.get("prompt"));
            case "ASSIGNMENT" -> lines.add("Assignment" + (c.get("title") == null ? "" : " (" + c.get("title") + ")") + ": " + c.get("instructions"));
            case "RELATED_LESSON" -> lines.add("Related lesson: " + (c.get("note") == null ? "see course outline" : c.get("note")));
            case "SLIDE_BREAK" -> { if (c.get("title") != null) lines.add("— " + c.get("title") + " —"); }
            default -> lines.add("[" + type + " block]");
        }
        return lines;
    }

    private ExportJobDto toDto(CourseExportJob j) {
        String url = null;
        if (j.getStatus() == ExportJobStatus.COMPLETED && j.getOutputObjectKey() != null) {
            url = "/api/v1/course-exports/" + j.getId() + "/download";
        }
        return new ExportJobDto(j.getId(), j.getCourseId(), j.getCourseVersionId(), j.getFormat().name(), j.getStatus().name(), j.getProgress(),
                j.getErrorCode(), j.getErrorMessage(), j.getRequestedBy(), j.getCreatedAt(), j.getStartedAt(), j.getCompletedAt(), url);
    }

    private Map<String, Object> readMap(String json) {
        if (json == null || json.isBlank()) return Map.of();
        try { return objectMapper.readValue(json, new TypeReference<Map<String, Object>>() {}); }
        catch (Exception e) { return Map.of(); }
    }
    private List<String> readStringList(String json) {
        try { return objectMapper.readValue(json, new TypeReference<List<String>>() {}); }
        catch (Exception e) { return List.of(); }
    }
}
