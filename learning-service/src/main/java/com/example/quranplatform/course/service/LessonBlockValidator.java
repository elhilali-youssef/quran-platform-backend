package com.example.quranplatform.course.service;

import com.example.quranplatform.blackboard.entity.Blackboard;
import com.example.quranplatform.blackboard.entity.BlackboardPage;
import com.example.quranplatform.blackboard.repository.BlackboardPageRepository;
import com.example.quranplatform.blackboard.repository.BlackboardRepository;
import com.example.quranplatform.common.error.ApiException;
import com.example.quranplatform.common.error.ErrorCodes;
import com.example.quranplatform.common.security.CurrentUser;
import com.example.quranplatform.course.dto.BlockInput;
import com.example.quranplatform.course.entity.Course;
import com.example.quranplatform.course.entity.CourseLesson;
import com.example.quranplatform.course.entity.LessonBlock;
import com.example.quranplatform.course.entity.Quiz;
import com.example.quranplatform.course.repository.CourseLessonRepository;
import com.example.quranplatform.course.repository.CourseRepository;
import com.example.quranplatform.course.repository.QuizRepository;
import com.example.quranplatform.quran.dto.AyahInfo;
import com.example.quranplatform.quran.client.QuranInternalClient;
import com.example.quranplatform.recitation.entity.TajweedRule;
import com.example.quranplatform.recitation.repository.TajweedRuleRepository;
import com.example.quranplatform.resource.entity.Resource;
import com.example.quranplatform.resource.entity.ResourceStatus;
import com.example.quranplatform.resource.repository.ResourceRepository;
import com.example.quranplatform.resource.service.ResourceService;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.jsoup.Jsoup;
import org.springframework.stereotype.Component;

import java.net.URI;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Registry and server-side validator for versioned lesson blocks.
 * Every block is validated on write and re-validated on publish. Content is stored as JSONB only
 * after normalization; executable HTML/JS, raw iframes and copied Quran text are rejected.
 */
@Component
@RequiredArgsConstructor
public class LessonBlockValidator {
    public static final int BLOCK_SCHEMA_VERSION = 1;
    private static final int MAX_BLOCKS_PER_LESSON = 200;
    private static final int MAX_STRING_LENGTH = 20000;
    private static final Pattern YOUTUBE_ID = Pattern.compile("[A-Za-z0-9_-]{11}");
    private static final Pattern PUBLIC_HOST = Pattern.compile("^[a-z0-9]([a-z0-9-]*[a-z0-9])?(\\.[a-z0-9]([a-z0-9-]*[a-z0-9])?)+$");
    private static final Set<String> ACTIVE_TOKENS = Set.of("javascript:", "vbscript:", "data:text/html", "data:image/svg");

    private final ObjectMapper objectMapper;
    private final QuranInternalClient quranService;
    private final TajweedRuleRepository tajweedRuleRepository;
    private final ResourceRepository resourceRepository;
    private final ResourceService resourceService;
    private final BlackboardRepository blackboardRepository;
    private final BlackboardPageRepository blackboardPageRepository;
    private final QuizRepository quizRepository;
    private final CourseLessonRepository lessonRepository;
    private final CourseRepository courseRepository;

    public record BlockSpec(String type, int schemaVersion, int maxBytes, boolean exportable, String renderer, String description) {}
    public static final Map<String, BlockSpec> REGISTRY = buildRegistry();

    private static Map<String, BlockSpec> buildRegistry() {
        Map<String, BlockSpec> r = new LinkedHashMap<>();
        r.put("TEXT", new BlockSpec("TEXT", 1, 32_000, true, "rich-text", "Plain text with optional heading. HTML is rejected."));
        r.put("QURAN_AYAH", new BlockSpec("QURAN_AYAH", 1, 8_000, true, "quran-ayah", "Reference to canonical edition/surah/ayah identifiers. Text is never copied into the block."));
        r.put("TAJWEED_RULE", new BlockSpec("TAJWEED_RULE", 1, 8_000, true, "tajweed-rule", "Reference to a canonical Tajweed taxonomy rule."));
        r.put("IMAGE", new BlockSpec("IMAGE", 1, 8_000, true, "image", "Reference to an available private image resource."));
        r.put("DIAGRAM", new BlockSpec("DIAGRAM", 1, 32_000, true, "diagram", "Simple node/edge diagram."));
        r.put("YOUTUBE_VIDEO", new BlockSpec("YOUTUBE_VIDEO", 1, 8_000, true, "youtube", "Validated YouTube video id; rendered as safe link/embed by clients."));
        r.put("EXTERNAL_VIDEO", new BlockSpec("EXTERNAL_VIDEO", 1, 8_000, true, "external-video", "Safe https external video link."));
        r.put("AUDIO", new BlockSpec("AUDIO", 1, 8_000, true, "audio", "Private audio resource or https audio link."));
        r.put("BLACKBOARD_REFERENCE", new BlockSpec("BLACKBOARD_REFERENCE", 1, 8_000, true, "blackboard-ref", "Reference to a blackboard and optional page."));
        r.put("CALLOUT", new BlockSpec("CALLOUT", 1, 12_000, true, "callout", "Highlighted note (INFO, TIP, WARNING, SUCCESS)."));
        r.put("TABS", new BlockSpec("TABS", 1, 40_000, true, "tabs", "One to ten text tabs."));
        r.put("ACCORDION", new BlockSpec("ACCORDION", 1, 40_000, true, "accordion", "One to twenty collapsible text sections."));
        r.put("STEPPER", new BlockSpec("STEPPER", 1, 40_000, true, "stepper", "One to twenty ordered steps."));
        r.put("FLASHCARD", new BlockSpec("FLASHCARD", 1, 48_000, true, "flashcards", "One to one hundred front/back cards."));
        r.put("QUIZ", new BlockSpec("QUIZ", 1, 8_000, true, "quiz", "Reference to the quiz authored for this lesson."));
        r.put("REFLECTION", new BlockSpec("REFLECTION", 1, 8_000, true, "reflection", "Reflection prompt for the student."));
        r.put("ASSIGNMENT", new BlockSpec("ASSIGNMENT", 1, 12_000, true, "assignment", "Assignment instructions shown in the lesson."));
        r.put("FILE_ATTACHMENT", new BlockSpec("FILE_ATTACHMENT", 1, 8_000, true, "file-attachment", "Reference to an available private file resource."));
        r.put("RELATED_LESSON", new BlockSpec("RELATED_LESSON", 1, 8_000, true, "related-lesson", "Reference to another lesson in the same course."));
        r.put("SLIDE_BREAK", new BlockSpec("SLIDE_BREAK", 1, 2_000, true, "slide-break", "Explicit slide/page break for exports."));
        return Collections.unmodifiableMap(r);
    }

    public List<BlockSpec> registry() { return List.copyOf(REGISTRY.values()); }

    public record ValidatedBlock(UUID id, String type, int schemaVersion, int orderIndex, String contentJson, String settingsJson) {}

    public List<ValidatedBlock> validateAll(CurrentUser actor, UUID courseId, UUID lessonId, List<BlockInput> blocks) {
        if (blocks == null) throw ApiException.badRequest(ErrorCodes.VALIDATION_FAILED, "blocks must be provided (an empty list clears the lesson).");
        if (blocks.size() > MAX_BLOCKS_PER_LESSON) throw ApiException.badRequest(ErrorCodes.VALIDATION_FAILED, "A lesson may contain at most " + MAX_BLOCKS_PER_LESSON + " blocks.");
        List<ValidatedBlock> result = new ArrayList<>();
        Set<UUID> seenIds = new HashSet<>();
        for (int i = 0; i < blocks.size(); i++) {
            BlockInput in = blocks.get(i);
            if (in == null) throw ApiException.badRequest(ErrorCodes.VALIDATION_FAILED, "Block at index " + i + " is null.");
            if (in.id() != null && !seenIds.add(in.id())) throw ApiException.badRequest(ErrorCodes.VALIDATION_FAILED, "Duplicate block id in payload.");
            String type = in.type() == null ? "" : in.type().trim().toUpperCase(Locale.ROOT);
            BlockSpec spec = REGISTRY.get(type);
            if (spec == null) throw ApiException.badRequest(ErrorCodes.VALIDATION_FAILED, "Unsupported block type at index " + i + ": " + in.type());
            if (in.schemaVersion() != null && in.schemaVersion() != spec.schemaVersion()) {
                throw ApiException.badRequest(ErrorCodes.VALIDATION_FAILED, "Unsupported schemaVersion for block type " + type + ".");
            }
            Map<String, Object> content = in.content() == null ? new LinkedHashMap<>() : new LinkedHashMap<>(in.content());
            sanitizeValue(content, "content", 0);
            Map<String, Object> normalized = normalize(actor, courseId, lessonId, type, content, i);
            Map<String, Object> settings = normalizeSettings(in.settings(), i);
            String contentJson = toJson(normalized);
            String settingsJson = settings == null ? null : toJson(settings);
            if (contentJson.getBytes(java.nio.charset.StandardCharsets.UTF_8).length > spec.maxBytes()) {
                throw ApiException.badRequest(ErrorCodes.VALIDATION_FAILED, "Block at index " + i + " (" + type + ") exceeds maximum payload size of " + spec.maxBytes + " bytes.");
            }
            result.add(new ValidatedBlock(in.id(), type, spec.schemaVersion(), i, contentJson, settingsJson));
        }
        // Cross-block limits.
        long quizBlocks = result.stream().filter(b -> b.type().equals("QUIZ")).count();
        if (quizBlocks > 1) throw ApiException.badRequest(ErrorCodes.VALIDATION_FAILED, "A lesson may reference at most one quiz.");
        return result;
    }

    /** Re-validates stored blocks on publish. Throws when content is no longer valid. */
    public void validateStoredForPublish(UUID courseId, UUID lessonId, List<LessonBlock> blocks) {
        Set<UUID> seen = new HashSet<>();
        for (int i = 0; i < blocks.size(); i++) {
            LessonBlock b = blocks.get(i);
            BlockSpec spec = REGISTRY.get(b.getType());
            if (spec == null) throw ApiException.badRequest(ErrorCodes.VALIDATION_FAILED, "Lesson block " + b.getId() + " has unsupported type " + b.getType() + ".");
            if (!seen.add(b.getId())) throw ApiException.badRequest(ErrorCodes.VALIDATION_FAILED, "Duplicate block id " + b.getId() + ".");
            Map<String, Object> content = fromJsonMap(b.getContentJson());
            sanitizeValue(content, "content", 0);
            normalize(null, courseId, lessonId, b.getType(), new LinkedHashMap<>(content), i, true);
        }
    }

    private Map<String, Object> normalize(CurrentUser actor, UUID courseId, UUID lessonId, String type, Map<String, Object> c, int index) {
        return normalize(actor, courseId, lessonId, type, c, index, false);
    }

    private Map<String, Object> normalize(CurrentUser actor, UUID courseId, UUID lessonId, String type, Map<String, Object> c, int index, boolean storedRevalidation) {
        String where = "Block #" + (index + 1) + " (" + type + ")";
        switch (type) {
            case "TEXT" -> {
                allowOnly(c, where, Set.of("heading", "text"));
                String text = requireText(c, "text", where, 20000);
                Map<String, Object> out = new LinkedHashMap<>();
                putIfPresent(out, "heading", optionalText(c, "heading", where, 300));
                out.put("text", text);
                return out;
            }
            case "QURAN_AYAH" -> {
                if (c.containsKey("text") || c.containsKey("aya_text") || c.containsKey("arabicText")) {
                    throw ApiException.badRequest(ErrorCodes.VALIDATION_FAILED, where + ": Quran blocks must reference canonical ayah identifiers and must not embed copied Quran text.");
                }
                allowOnly(c, where, Set.of("editionId", "ayahId", "surahNumber", "ayahNumber", "note", "showNote"));
                UUID editionId = requireUuid(c, "editionId", where);
                int surah;
                int ayah;
                if (c.get("surahNumber") != null && c.get("ayahNumber") != null) {
                    surah = requireInt(c, "surahNumber", where, 1, 114);
                    ayah = requireInt(c, "ayahNumber", where, 1, 300);
                } else if (c.get("ayahId") != null) {
                    UUID ayahId = requireUuid(c, "ayahId", where);
                    AyahInfo info;
                    try { info = quranService.requireAyahById(ayahId); }
                    catch (ApiException e) { throw ApiException.badRequest(ErrorCodes.VALIDATION_FAILED, where + ": ayahId does not exist."); }
                    if (!info.editionId().equals(editionId)) throw ApiException.badRequest(ErrorCodes.VALIDATION_FAILED, where + ": ayahId does not belong to the selected edition.");
                    surah = info.surahNumber(); ayah = info.ayahNumber();
                } else {
                    throw ApiException.badRequest(ErrorCodes.VALIDATION_FAILED, where + ": provide editionId with surahNumber/ayahNumber or ayahId.");
                }
                AyahInfo info;
                try { info = quranService.requireAyah(editionId, surah, ayah); }
                catch (ApiException e) { throw ApiException.badRequest(ErrorCodes.VALIDATION_FAILED, where + ": Quran reference does not resolve in the selected edition."); }
                Map<String, Object> out = new LinkedHashMap<>();
                out.put("editionId", info.editionId().toString());
                out.put("ayahId", info.id().toString());
                out.put("surahNumber", info.surahNumber());
                out.put("ayahNumber", info.ayahNumber());
                putIfPresent(out, "note", optionalText(c, "note", where, 500));
                return out;
            }
            case "TAJWEED_RULE" -> {
                allowOnly(c, where, Set.of("ruleId", "note"));
                UUID ruleId = requireUuid(c, "ruleId", where);
                TajweedRule rule = tajweedRuleRepository.findById(ruleId).orElseThrow(() ->
                        ApiException.badRequest(ErrorCodes.VALIDATION_FAILED, where + ": Tajweed rule does not exist."));
                if (!rule.isActive()) throw ApiException.badRequest(ErrorCodes.VALIDATION_FAILED, where + ": Tajweed rule is inactive.");
                Map<String, Object> out = new LinkedHashMap<>();
                out.put("ruleId", rule.getId().toString());
                putIfPresent(out, "note", optionalText(c, "note", where, 1000));
                return out;
            }
            case "IMAGE", "FILE_ATTACHMENT" -> {
                Set<String> allowed = type.equals("IMAGE") ? Set.of("resourceId", "alt", "caption") : Set.of("resourceId", "label");
                allowOnly(c, where, allowed);
                UUID resourceId = requireUuid(c, "resourceId", where);
                Resource r = storedRevalidation ? resourceRepository.findById(resourceId).orElse(null) : resourceService.requireReadable(actor, resourceId);
                if (r == null) throw ApiException.badRequest(ErrorCodes.VALIDATION_FAILED, where + ": resource no longer exists.");
                if (r.getStatus() != ResourceStatus.AVAILABLE) throw ApiException.badRequest(ErrorCodes.VALIDATION_FAILED, where + ": resource is not available.");
                if (type.equals("IMAGE") && !r.getContentType().startsWith("image/")) {
                    throw ApiException.badRequest(ErrorCodes.VALIDATION_FAILED, where + ": resource must be an image.");
                }
                if (courseId != null) {
                    Course course = courseRepository.findById(courseId).orElse(null);
                    if (course != null && r.getGroupId() != null && course.getGroupId() != null && !course.getGroupId().equals(r.getGroupId())) {
                        throw ApiException.badRequest(ErrorCodes.VALIDATION_FAILED, where + ": resource belongs to a different group.");
                    }
                    if (course != null && r.getOwnerId() != null && actor != null && !r.getOwnerId().equals(actor.id())
                            && !r.getPurpose().name().equals("COURSE_MATERIAL")) {
                        throw ApiException.badRequest(ErrorCodes.VALIDATION_FAILED, where + ": private student resources cannot be embedded in lesson content.");
                    }
                }
                Map<String, Object> out = new LinkedHashMap<>();
                out.put("resourceId", resourceId.toString());
                if (type.equals("IMAGE")) {
                    putIfPresent(out, "alt", optionalText(c, "alt", where, 300));
                    putIfPresent(out, "caption", optionalText(c, "caption", where, 500));
                } else {
                    putIfPresent(out, "label", optionalText(c, "label", where, 300));
                }
                return out;
            }
            case "DIAGRAM" -> {
                allowOnly(c, where, Set.of("nodes", "edges", "title"));
                List<Map<String, Object>> nodes = requireListOfObjects(c, "nodes", where, 1, 100);
                List<Map<String, Object>> edges = optionalListOfObjects(c, "edges", where, 200);
                Set<String> nodeIds = new HashSet<>();
                List<Map<String, Object>> normNodes = new ArrayList<>();
                for (Map<String, Object> n : nodes) {
                    allowOnly(n, where + " node", Set.of("id", "label", "x", "y", "shape"));
                    String id = requireText(n, "id", where + " node", 60);
                    if (!nodeIds.add(id)) throw ApiException.badRequest(ErrorCodes.VALIDATION_FAILED, where + ": duplicate node id " + id + ".");
                    Map<String, Object> nn = new LinkedHashMap<>();
                    nn.put("id", id);
                    nn.put("label", requireText(n, "label", where + " node", 300));
                    nn.put("x", requireNumber(n, "x", where + " node", 0, 10000));
                    nn.put("y", requireNumber(n, "y", where + " node", 0, 10000));
                    putIfPresent(nn, "shape", optionalText(n, "shape", where + " node", 30));
                    normNodes.add(nn);
                }
                List<Map<String, Object>> normEdges = new ArrayList<>();
                for (Map<String, Object> e : edges) {
                    allowOnly(e, where + " edge", Set.of("from", "to", "label"));
                    String from = requireText(e, "from", where + " edge", 60);
                    String to = requireText(e, "to", where + " edge", 60);
                    if (!nodeIds.contains(from) || !nodeIds.contains(to)) throw ApiException.badRequest(ErrorCodes.VALIDATION_FAILED, where + ": edge references an unknown node.");
                    Map<String, Object> ne = new LinkedHashMap<>();
                    ne.put("from", from); ne.put("to", to);
                    putIfPresent(ne, "label", optionalText(e, "label", where + " edge", 200));
                    normEdges.add(ne);
                }
                Map<String, Object> out = new LinkedHashMap<>();
                putIfPresent(out, "title", optionalText(c, "title", where, 300));
                out.put("nodes", normNodes); out.put("edges", normEdges);
                return out;
            }
            case "YOUTUBE_VIDEO" -> {
                if (c.containsKey("html") || c.containsKey("iframe")) throw ApiException.badRequest(ErrorCodes.VALIDATION_FAILED, where + ": raw iframe/HTML is not allowed.");
                allowOnly(c, where, Set.of("videoId", "url", "title"));
                String videoId = c.get("videoId") == null ? null : String.valueOf(c.get("videoId")).trim();
                if (videoId == null && c.get("url") != null) videoId = extractYoutubeId(String.valueOf(c.get("url")));
                if (videoId == null || !YOUTUBE_ID.matcher(videoId).matches()) {
                    throw ApiException.badRequest(ErrorCodes.VALIDATION_FAILED, where + ": a valid YouTube videoId (11 characters) or YouTube URL is required.");
                }
                Map<String, Object> out = new LinkedHashMap<>();
                out.put("videoId", videoId);
                out.put("url", "https://www.youtube.com/watch?v=" + videoId);
                putIfPresent(out, "title", optionalText(c, "title", where, 300));
                return out;
            }
            case "EXTERNAL_VIDEO" -> {
                allowOnly(c, where, Set.of("url", "title", "provider"));
                String url = requireHttpsUrl(c, "url", where);
                Map<String, Object> out = new LinkedHashMap<>();
                out.put("url", url);
                putIfPresent(out, "title", optionalText(c, "title", where, 300));
                putIfPresent(out, "provider", optionalText(c, "provider", where, 80));
                return out;
            }
            case "AUDIO" -> {
                allowOnly(c, where, Set.of("resourceId", "externalUrl", "title", "startSeconds", "endSeconds"));
                UUID resourceId = c.get("resourceId") == null ? null : requireUuid(c, "resourceId", where);
                String externalUrl = c.get("externalUrl") == null ? null : requireHttpsUrl(c, "externalUrl", where);
                if ((resourceId == null) == (externalUrl == null)) throw ApiException.badRequest(ErrorCodes.VALIDATION_FAILED, where + ": provide exactly one of resourceId or externalUrl.");
                if (resourceId != null) {
                    Resource r = storedRevalidation ? resourceRepository.findById(resourceId).orElse(null) : resourceService.requireReadable(actor, resourceId);
                    if (r == null || r.getStatus() != ResourceStatus.AVAILABLE) throw ApiException.badRequest(ErrorCodes.VALIDATION_FAILED, where + ": audio resource is not available.");
                    if (!r.getContentType().startsWith("audio/")) throw ApiException.badRequest(ErrorCodes.VALIDATION_FAILED, where + ": resource must be audio.");
                }
                Map<String, Object> out = new LinkedHashMap<>();
                if (resourceId != null) out.put("resourceId", resourceId.toString()); else out.put("externalUrl", externalUrl);
                putIfPresent(out, "title", optionalText(c, "title", where, 300));
                return out;
            }
            case "BLACKBOARD_REFERENCE" -> {
                allowOnly(c, where, Set.of("blackboardId", "pageId", "label"));
                UUID boardId = requireUuid(c, "blackboardId", where);
                Blackboard board = blackboardRepository.findById(boardId).orElseThrow(() -> ApiException.badRequest(ErrorCodes.VALIDATION_FAILED, where + ": blackboard does not exist."));
                Map<String, Object> out = new LinkedHashMap<>();
                out.put("blackboardId", board.getId().toString());
                if (c.get("pageId") != null) {
                    UUID pageId = requireUuid(c, "pageId", where);
                    BlackboardPage page = blackboardPageRepository.findById(pageId).orElseThrow(() -> ApiException.badRequest(ErrorCodes.VALIDATION_FAILED, where + ": blackboard page does not exist."));
                    if (!page.getBoardId().equals(board.getId())) throw ApiException.badRequest(ErrorCodes.VALIDATION_FAILED, where + ": page does not belong to the referenced blackboard.");
                    out.put("pageId", page.getId().toString());
                }
                putIfPresent(out, "label", optionalText(c, "label", where, 300));
                return out;
            }
            case "CALLOUT" -> {
                allowOnly(c, where, Set.of("variant", "title", "text"));
                String variant = c.get("variant") == null ? "INFO" : String.valueOf(c.get("variant")).trim().toUpperCase(Locale.ROOT);
                if (!Set.of("INFO", "TIP", "WARNING", "SUCCESS").contains(variant)) throw ApiException.badRequest(ErrorCodes.VALIDATION_FAILED, where + ": variant must be INFO, TIP, WARNING or SUCCESS.");
                Map<String, Object> out = new LinkedHashMap<>();
                out.put("variant", variant);
                putIfPresent(out, "title", optionalText(c, "title", where, 300));
                out.put("text", requireText(c, "text", where, 10000));
                return out;
            }
            case "TABS" -> {
                allowOnly(c, where, Set.of("tabs"));
                List<Map<String, Object>> tabs = requireListOfObjects(c, "tabs", where, 1, 10);
                List<Map<String, Object>> out = new ArrayList<>();
                for (Map<String, Object> t : tabs) {
                    allowOnly(t, where + " tab", Set.of("title", "text"));
                    Map<String, Object> nt = new LinkedHashMap<>();
                    nt.put("title", requireText(t, "title", where + " tab", 200));
                    nt.put("text", requireText(t, "text", where + " tab", 20000));
                    out.add(nt);
                }
                return Map.of("tabs", out);
            }
            case "ACCORDION", "STEPPER" -> {
                allowOnly(c, where, Set.of("items", "steps"));
                String listKey = type.equals("ACCORDION") ? "items" : "steps";
                List<Map<String, Object>> items = requireListOfObjects(c, listKey, where, 1, 20);
                List<Map<String, Object>> out = new ArrayList<>();
                for (Map<String, Object> it : items) {
                    allowOnly(it, where + " entry", Set.of("title", "text"));
                    Map<String, Object> ni = new LinkedHashMap<>();
                    ni.put("title", requireText(it, "title", where + " entry", 200));
                    ni.put("text", requireText(it, "text", where + " entry", 10000));
                    out.add(ni);
                }
                return Map.of(listKey, out);
            }
            case "FLASHCARD" -> {
                allowOnly(c, where, Set.of("cards"));
                List<Map<String, Object>> cards = requireListOfObjects(c, "cards", where, 1, 100);
                List<Map<String, Object>> out = new ArrayList<>();
                for (Map<String, Object> card : cards) {
                    allowOnly(card, where + " card", Set.of("front", "back"));
                    Map<String, Object> nc = new LinkedHashMap<>();
                    nc.put("front", requireText(card, "front", where + " card", 2000));
                    nc.put("back", requireText(card, "back", where + " card", 4000));
                    out.add(nc);
                }
                return Map.of("cards", out);
            }
            case "QUIZ" -> {
                allowOnly(c, where, Set.of("quizId", "title"));
                UUID quizId = requireUuid(c, "quizId", where);
                Quiz quiz = quizRepository.findById(quizId).orElseThrow(() -> ApiException.badRequest(ErrorCodes.VALIDATION_FAILED, where + ": quiz does not exist."));
                if (lessonId == null || !quiz.getLessonId().equals(lessonId)) {
                    throw ApiException.badRequest(ErrorCodes.VALIDATION_FAILED, where + ": quiz must be authored for the same lesson before it can be referenced.");
                }
                Map<String, Object> out = new LinkedHashMap<>();
                out.put("quizId", quiz.getId().toString());
                putIfPresent(out, "title", optionalText(c, "title", where, 300));
                return out;
            }
            case "REFLECTION" -> {
                allowOnly(c, where, Set.of("prompt", "placeholder"));
                Map<String, Object> out = new LinkedHashMap<>();
                out.put("prompt", requireText(c, "prompt", where, 2000));
                putIfPresent(out, "placeholder", optionalText(c, "placeholder", where, 500));
                return out;
            }
            case "ASSIGNMENT" -> {
                allowOnly(c, where, Set.of("instructions", "submissionType", "title"));
                String submissionType = c.get("submissionType") == null ? "TEXT" : String.valueOf(c.get("submissionType")).trim().toUpperCase(Locale.ROOT);
                if (!Set.of("TEXT", "FILE", "AUDIO", "ACKNOWLEDGEMENT").contains(submissionType)) {
                    throw ApiException.badRequest(ErrorCodes.VALIDATION_FAILED, where + ": submissionType must be TEXT, FILE, AUDIO or ACKNOWLEDGEMENT.");
                }
                Map<String, Object> out = new LinkedHashMap<>();
                putIfPresent(out, "title", optionalText(c, "title", where, 300));
                out.put("instructions", requireText(c, "instructions", where, 10000));
                out.put("submissionType", submissionType);
                return out;
            }
            case "RELATED_LESSON" -> {
                allowOnly(c, where, Set.of("lessonId", "note"));
                UUID relatedId = requireUuid(c, "lessonId", where);
                CourseLesson related = lessonRepository.findById(relatedId).orElseThrow(() -> ApiException.badRequest(ErrorCodes.VALIDATION_FAILED, where + ": related lesson does not exist."));
                if (lessonId != null && relatedId.equals(lessonId)) throw ApiException.badRequest(ErrorCodes.VALIDATION_FAILED, where + ": a lesson cannot reference itself.");
                if (courseId == null || related.getCourseId() == null || !related.getCourseId().equals(courseId)) {
                    throw ApiException.badRequest(ErrorCodes.VALIDATION_FAILED, where + ": related lesson must belong to the same course.");
                }
                Map<String, Object> out = new LinkedHashMap<>();
                out.put("lessonId", relatedId.toString());
                putIfPresent(out, "note", optionalText(c, "note", where, 500));
                return out;
            }
            case "SLIDE_BREAK" -> {
                allowOnly(c, where, Set.of("title"));
                Map<String, Object> out = new LinkedHashMap<>();
                putIfPresent(out, "title", optionalText(c, "title", where, 200));
                return out;
            }
            default -> throw ApiException.badRequest(ErrorCodes.VALIDATION_FAILED, "Unsupported block type: " + type);
        }
    }

    private Map<String, Object> normalizeSettings(Map<String, Object> settings, int index) {
        if (settings == null || settings.isEmpty()) return null;
        sanitizeValue(settings, "settings", 0);
        allowOnly(settings, "Block #" + (index + 1) + " settings", Set.of("layout", "hidden", "exportable", "background"));
        Map<String, Object> out = new LinkedHashMap<>();
        if (settings.get("layout") != null) {
            String layout = String.valueOf(settings.get("layout")).trim().toUpperCase(Locale.ROOT);
            if (!Set.of("NARROW", "WIDE", "CENTER").contains(layout)) throw ApiException.badRequest(ErrorCodes.VALIDATION_FAILED, "Block settings.layout must be NARROW, WIDE or CENTER.");
            out.put("layout", layout);
        }
        if (settings.get("hidden") != null) out.put("hidden", requireBoolean(settings, "hidden", "Block settings"));
        if (settings.get("exportable") != null) out.put("exportable", requireBoolean(settings, "exportable", "Block settings"));
        if (settings.get("background") != null) out.put("background", optionalText(settings, "background", "Block settings", 40));
        return out.isEmpty() ? null : out;
    }

    @SuppressWarnings("unchecked")
    private void sanitizeValue(Object value, String path, int depth) {
        if (depth > 12) throw ApiException.badRequest(ErrorCodes.VALIDATION_FAILED, path + " is nested too deeply.");
        if (value == null || value instanceof Boolean || value instanceof Number) return;
        if (value instanceof String s) {
            if (s.length() > MAX_STRING_LENGTH) throw ApiException.badRequest(ErrorCodes.VALIDATION_FAILED, path + " exceeds the maximum string length.");
            String lower = s.toLowerCase(Locale.ROOT);
            for (String token : ACTIVE_TOKENS) {
                if (lower.contains(token)) throw ApiException.badRequest(ErrorCodes.VALIDATION_FAILED, path + " contains disallowed active content.");
            }
            if (!Jsoup.parseBodyFragment(s).body().children().isEmpty()) {
                throw ApiException.badRequest(ErrorCodes.VALIDATION_FAILED, path + " contains HTML markup; only plain text is accepted.");
            }
            for (int i = 0; i < s.length(); i++) {
                char ch = s.charAt(i);
                if (ch < 0x20 && ch != '\n' && ch != '\t' && ch != '\r') {
                    throw ApiException.badRequest(ErrorCodes.VALIDATION_FAILED, path + " contains disallowed control characters.");
                }
            }
            return;
        }
        if (value instanceof Map<?, ?> map) {
            for (Map.Entry<?, ?> e : map.entrySet()) {
                if (!(e.getKey() instanceof String key) || key.isBlank() || key.length() > 100) {
                    throw ApiException.badRequest(ErrorCodes.VALIDATION_FAILED, path + " contains an invalid field name.");
                }
                if (key.toLowerCase(Locale.ROOT).matches(".*\\bon[a-z]+\\b.*")) {
                    throw ApiException.badRequest(ErrorCodes.VALIDATION_FAILED, path + " contains a disallowed event-handler field.");
                }
                sanitizeValue(e.getValue(), path + "." + key, depth + 1);
            }
            return;
        }
        if (value instanceof List<?> list) {
            if (list.size() > 500) throw ApiException.badRequest(ErrorCodes.VALIDATION_FAILED, path + " contains too many items.");
            for (Object item : list) sanitizeValue(item, path + "[]", depth + 1);
            return;
        }
        throw ApiException.badRequest(ErrorCodes.VALIDATION_FAILED, path + " contains an unsupported value type.");
    }

    private void allowOnly(Map<String, Object> map, String where, Set<String> allowed) {
        for (String key : map.keySet()) {
            if (!allowed.contains(key)) throw ApiException.badRequest(ErrorCodes.VALIDATION_FAILED, where + ": unexpected field '" + key + "'.");
        }
    }

    private String requireText(Map<String, Object> map, String key, String where, int max) {
        Object v = map.get(key);
        if (!(v instanceof String s) || s.isBlank()) throw ApiException.badRequest(ErrorCodes.VALIDATION_FAILED, where + ": '" + key + "' is required.");
        String t = s.trim();
        if (t.length() > max) throw ApiException.badRequest(ErrorCodes.VALIDATION_FAILED, where + ": '" + key + "' exceeds " + max + " characters.");
        return t;
    }
    private String optionalText(Map<String, Object> map, String key, String where, int max) {
        Object v = map.get(key);
        if (v == null) return null;
        if (!(v instanceof String s)) throw ApiException.badRequest(ErrorCodes.VALIDATION_FAILED, where + ": '" + key + "' must be a string.");
        String t = s.trim();
        if (t.length() > max) throw ApiException.badRequest(ErrorCodes.VALIDATION_FAILED, where + ": '" + key + "' exceeds " + max + " characters.");
        return t.isEmpty() ? null : t;
    }
    private UUID requireUuid(Map<String, Object> map, String key, String where) {
        Object v = map.get(key);
        if (v == null) throw ApiException.badRequest(ErrorCodes.VALIDATION_FAILED, where + ": '" + key + "' is required.");
        try { return UUID.fromString(String.valueOf(v)); }
        catch (Exception e) { throw ApiException.badRequest(ErrorCodes.VALIDATION_FAILED, where + ": '" + key + "' must be a UUID."); }
    }
    private int requireInt(Map<String, Object> map, String key, String where, int min, int max) {
        Object v = map.get(key);
        if (!(v instanceof Number n)) throw ApiException.badRequest(ErrorCodes.VALIDATION_FAILED, where + ": '" + key + "' must be an integer.");
        double d = n.doubleValue();
        if (d != Math.rint(d) || d < min || d > max) throw ApiException.badRequest(ErrorCodes.VALIDATION_FAILED, where + ": '" + key + "' is out of range.");
        return (int) d;
    }
    private double requireNumber(Map<String, Object> map, String key, String where, double min, double max) {
        Object v = map.get(key);
        if (!(v instanceof Number n)) throw ApiException.badRequest(ErrorCodes.VALIDATION_FAILED, where + ": '" + key + "' must be a number.");
        double d = n.doubleValue();
        if (!Double.isFinite(d) || d < min || d > max) throw ApiException.badRequest(ErrorCodes.VALIDATION_FAILED, where + ": '" + key + "' is out of range.");
        return d;
    }
    private boolean requireBoolean(Map<String, Object> map, String key, String where) {
        Object v = map.get(key);
        if (!(v instanceof Boolean b)) throw ApiException.badRequest(ErrorCodes.VALIDATION_FAILED, where + ": '" + key + "' must be a boolean.");
        return b;
    }
    @SuppressWarnings("unchecked")
    private List<Map<String, Object>> requireListOfObjects(Map<String, Object> map, String key, String where, int min, int max) {
        Object v = map.get(key);
        if (!(v instanceof List<?> list) || list.size() < min || list.size() > max) {
            throw ApiException.badRequest(ErrorCodes.VALIDATION_FAILED, where + ": '" + key + "' must be a list with between " + min + " and " + max + " entries.");
        }
        List<Map<String, Object>> out = new ArrayList<>();
        for (Object item : list) {
            if (!(item instanceof Map<?, ?> m)) throw ApiException.badRequest(ErrorCodes.VALIDATION_FAILED, where + ": entries in '" + key + "' must be objects.");
            out.add((Map<String, Object>) m);
        }
        return out;
    }
    private List<Map<String, Object>> optionalListOfObjects(Map<String, Object> map, String key, String where, int max) {
        if (map.get(key) == null) return List.of();
        Object v = map.get(key);
        if (!(v instanceof List<?> list)) throw ApiException.badRequest(ErrorCodes.VALIDATION_FAILED, where + ": '" + key + "' must be a list.");
        if (list.size() > max) throw ApiException.badRequest(ErrorCodes.VALIDATION_FAILED, where + ": '" + key + "' allows at most " + max + " entries.");
        List<Map<String, Object>> out = new ArrayList<>();
        for (Object item : list) {
            if (!(item instanceof Map<?, ?> m)) throw ApiException.badRequest(ErrorCodes.VALIDATION_FAILED, where + ": entries in '" + key + "' must be objects.");
            @SuppressWarnings("unchecked") Map<String, Object> mm = (Map<String, Object>) m;
            out.add(mm);
        }
        return out;
    }
    private String requireHttpsUrl(Map<String, Object> map, String key, String where) {
        String raw = requireText(map, key, where, 1000);
        try {
            URI uri = URI.create(raw);
            if (!"https".equalsIgnoreCase(uri.getScheme())) throw new IllegalArgumentException("scheme");
            if (uri.getUserInfo() != null) throw new IllegalArgumentException("userinfo");
            String host = uri.getHost();
            if (host == null) throw new IllegalArgumentException("host");
            host = host.toLowerCase(Locale.ROOT);
            if (!PUBLIC_HOST.matcher(host).matches() || host.equals("localhost") || host.endsWith(".local") || host.endsWith(".internal")) {
                throw new IllegalArgumentException("host");
            }
            if (host.matches("\\d+\\.\\d+\\.\\d+\\.\\d+")) throw new IllegalArgumentException("ip");
            return uri.toString();
        } catch (Exception e) {
            throw ApiException.badRequest(ErrorCodes.VALIDATION_FAILED, where + ": '" + key + "' must be a safe public https URL.");
        }
    }
    private String extractYoutubeId(String url) {
        try {
            URI uri = URI.create(url.trim());
            String host = uri.getHost() == null ? "" : uri.getHost().toLowerCase(Locale.ROOT);
            if (host.equals("youtu.be")) {
                String path = uri.getPath() == null ? "" : uri.getPath().replace("/", "");
                return YOUTUBE_ID.matcher(path).matches() ? path : null;
            }
            if (host.endsWith("youtube.com") || host.endsWith("youtube-nocookie.com")) {
                if (uri.getPath() != null && uri.getPath().startsWith("/watch")) {
                    String query = uri.getQuery();
                    if (query != null) for (String part : query.split("&")) {
                        if (part.startsWith("v=")) {
                            String id = part.substring(2);
                            return YOUTUBE_ID.matcher(id).matches() ? id : null;
                        }
                    }
                }
                Matcher m = Pattern.compile("^/(embed|shorts|live)/([A-Za-z0-9_-]{11})").matcher(uri.getPath() == null ? "" : uri.getPath());
                if (m.find()) return m.group(2);
            }
        } catch (Exception ignored) {}
        return null;
    }
    private void putIfPresent(Map<String, Object> map, String key, Object value) { if (value != null) map.put(key, value); }
    private String toJson(Object value) {
        try { return objectMapper.writeValueAsString(value); }
        catch (Exception e) { throw new IllegalStateException("Unable to serialize block content", e); }
    }
    private Map<String, Object> fromJsonMap(String json) {
        if (json == null || json.isBlank()) return new LinkedHashMap<>();
        try { return objectMapper.readValue(json, new TypeReference<LinkedHashMap<String, Object>>() {}); }
        catch (Exception e) { throw new IllegalStateException("Stored block content is not valid JSON", e); }
    }
}
