package com.example.quranplatform.course.service.impl;

import com.example.quranplatform.common.audit.AuditService;
import com.example.quranplatform.common.error.ApiException;
import com.example.quranplatform.common.error.ErrorCodes;
import com.example.quranplatform.common.security.CurrentUser;
import com.example.quranplatform.course.dto.BlockInput;
import com.example.quranplatform.course.dto.CreateTemplateRequest;
import com.example.quranplatform.course.dto.TemplateDto;
import com.example.quranplatform.course.entity.CourseTemplate;
import com.example.quranplatform.course.entity.CourseTemplateStatus;
import com.example.quranplatform.course.repository.CourseTemplateRepository;
import com.example.quranplatform.course.service.CourseTemplateService;
import com.example.quranplatform.course.service.LessonBlockValidator;
import com.example.quranplatform.access.client.AccessInternalClient;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class CourseTemplateServiceImpl implements CourseTemplateService {
    private static final Set<String> TEMPLATE_BLOCK_TYPES = Set.of("TEXT", "CALLOUT", "TABS", "ACCORDION", "STEPPER", "FLASHCARD", "REFLECTION", "SLIDE_BREAK");
    private final CourseTemplateRepository repository;
    private final LessonBlockValidator validator;
    private final AccessInternalClient groupAccess;
    private final AuditService auditService;
    private final ObjectMapper objectMapper;

    private TemplateDto toDto(CourseTemplate t) {
        return new TemplateDto(t.getId(), t.getTemplateKey(), t.getTitle(), t.getDescription(), t.getCategory(), t.getLevel(),
                t.getLocale(), t.getThumbnailKey(), t.getSchemaVersion(), fromJson(t.getDefaultContentJson()), t.isSystem(),
                t.getStatus().name(), t.getCreatedBy(), t.getCreatedAt());
    }

    @Transactional(readOnly = true)
    public List<TemplateDto> list(String category, String level, String locale, String query) {
        return repository.search(blankToNull(category), blankToNull(level), blankToNull(locale), blankToNull(query)).stream().map(this::toDto).toList();
    }

    @Transactional(readOnly = true)
    public TemplateDto get(UUID templateId) {
        return toDto(repository.findById(templateId).orElseThrow(() -> ApiException.notFound("Course template")));
    }

    @Transactional
    public TemplateDto createCustom(CurrentUser actor, CreateTemplateRequest req) {
        boolean teacher = groupAccess.hasAnyActiveTeacherRole(actor.id(), LocalDate.now());
        if (!actor.platformAdmin() && !teacher) {
            throw new ApiException(HttpStatus.FORBIDDEN, ErrorCodes.FORBIDDEN, "Only platform administrators or active teachers may create course templates.");
        }
        String level = req.level().trim().toUpperCase();
        if (!Set.of("BEGINNER", "INTERMEDIATE", "ADVANCED").contains(level)) {
            throw ApiException.badRequest(ErrorCodes.VALIDATION_FAILED, "level must be BEGINNER, INTERMEDIATE or ADVANCED.");
        }
        Map<String, Object> normalized = validateTemplateContent(actor, req.defaultContent());
        CourseTemplate t = new CourseTemplate();
        t.setTemplateKey("custom-" + UUID.randomUUID());
        t.setTitle(req.title().trim());
        t.setDescription(req.description());
        t.setCategory(req.category().trim().toUpperCase());
        t.setLevel(level);
        t.setLocale(req.locale() == null || req.locale().isBlank() ? "ar" : req.locale().trim().toLowerCase());
        t.setThumbnailKey(req.thumbnailKey());
        t.setSchemaVersion(1);
        t.setDefaultContentJson(toJson(normalized));
        t.setSystem(false);
        t.setStatus(CourseTemplateStatus.ACTIVE);
        t.setCreatedBy(actor.id());
        CourseTemplate saved = repository.save(t);
        auditService.record(actor.id(), actor.keycloakSubject(), "COURSE_TEMPLATE_CREATED", "COURSE_TEMPLATE", saved.getId().toString(), null, toDto(saved), null);
        return toDto(saved);
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> validateTemplateContent(CurrentUser actor, Map<String, Object> content) {
        if (content == null) throw ApiException.badRequest(ErrorCodes.VALIDATION_FAILED, "defaultContent is required.");
        Object modulesObj = content.get("modules");
        if (!(modulesObj instanceof List<?> modules) || modules.isEmpty() || modules.size() > 20) {
            throw ApiException.badRequest(ErrorCodes.VALIDATION_FAILED, "defaultContent.modules must contain between 1 and 20 modules.");
        }
        List<Map<String, Object>> normModules = new ArrayList<>();
        for (Object mo : modules) {
            if (!(mo instanceof Map<?, ?> m)) throw ApiException.badRequest(ErrorCodes.VALIDATION_FAILED, "Each module must be an object.");
            String title = m.get("title") instanceof String s && !s.isBlank() ? s.trim() : null;
            if (title == null || title.length() > 250) throw ApiException.badRequest(ErrorCodes.VALIDATION_FAILED, "Each module needs a title (max 250 chars).");
            Object lessonsObj = m.get("lessons");
            if (!(lessonsObj instanceof List<?> lessons) || lessons.isEmpty() || lessons.size() > 50) {
                throw ApiException.badRequest(ErrorCodes.VALIDATION_FAILED, "Each module needs between 1 and 50 lessons.");
            }
            List<Map<String, Object>> normLessons = new ArrayList<>();
            for (Object lo : lessons) {
                if (!(lo instanceof Map<?, ?> l)) throw ApiException.badRequest(ErrorCodes.VALIDATION_FAILED, "Each lesson must be an object.");
                String lessonTitle = l.get("title") instanceof String s && !s.isBlank() ? s.trim() : null;
                if (lessonTitle == null || lessonTitle.length() > 250) throw ApiException.badRequest(ErrorCodes.VALIDATION_FAILED, "Each lesson needs a title (max 250 chars).");
                Integer duration = null;
                if (l.get("durationMinutes") != null) {
                    if (!(l.get("durationMinutes") instanceof Number n) || n.doubleValue() != Math.rint(n.doubleValue()) || n.intValue() < 1 || n.intValue() > 600) {
                        throw ApiException.badRequest(ErrorCodes.VALIDATION_FAILED, "durationMinutes must be an integer between 1 and 600.");
                    }
                    duration = ((Number) l.get("durationMinutes")).intValue();
                }
                List<Map<String, Object>> normBlocks = new ArrayList<>();
                Object blocksObj = l.get("blocks");
                if (blocksObj != null) {
                    if (!(blocksObj instanceof List<?> blocks) || blocks.size() > 50) throw ApiException.badRequest(ErrorCodes.VALIDATION_FAILED, "Lesson blocks must be a list of at most 50 blocks.");
                    List<BlockInput> inputs = new ArrayList<>();
                    for (Object bo : blocks) {
                        if (!(bo instanceof Map<?, ?> bm)) throw ApiException.badRequest(ErrorCodes.VALIDATION_FAILED, "Each block must be an object.");
                        Object typeObj = bm.get("type");
                        String type = typeObj instanceof String s ? s.trim().toUpperCase() : "";
                        if (!TEMPLATE_BLOCK_TYPES.contains(type)) {
                            throw ApiException.badRequest(ErrorCodes.VALIDATION_FAILED, "Template blocks may only use these types: " + TEMPLATE_BLOCK_TYPES + " (got " + type + ").");
                        }
                        Map<String, Object> contentMap = bm.get("content") instanceof Map<?, ?> cm ? (Map<String, Object>) cm : null;
                        Map<String, Object> settingsMap = bm.get("settings") instanceof Map<?, ?> sm ? (Map<String, Object>) sm : null;
                        inputs.add(new BlockInput(null, type, null, contentMap, settingsMap));
                    }
                    var validated = validator.validateAll(actor, null, null, inputs);
                    for (var vb : validated) normBlocks.add(blockMap(vb));
                }
                Map<String, Object> nl = new LinkedHashMap<>();
                nl.put("title", lessonTitle);
                if (duration != null) nl.put("durationMinutes", duration);
                if (l.get("objectives") != null) {
                    if (!(l.get("objectives") instanceof List<?> objs) || objs.size() > 20 || objs.stream().anyMatch(x -> !(x instanceof String))) {
                        throw ApiException.badRequest(ErrorCodes.VALIDATION_FAILED, "objectives must be a list of at most 20 strings.");
                    }
                    nl.put("objectives", objs);
                }
                nl.put("blocks", normBlocks);
                normLessons.add(nl);
            }
            Map<String, Object> nm = new LinkedHashMap<>();
            nm.put("title", title);
            nm.put("lessons", normLessons);
            normModules.add(nm);
        }
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("modules", normModules);
        return out;
    }

    private Map<String, Object> blockMap(LessonBlockValidator.ValidatedBlock b) {
        Map<String, Object> block = new LinkedHashMap<>();
        block.put("type", b.type());
        block.put("schemaVersion", b.schemaVersion());
        block.put("content", fromJson(b.contentJson()));
        if (b.settingsJson() != null) block.put("settings", fromJson(b.settingsJson()));
        return block;
    }

    /** Seeds the twelve system templates idempotently. Called at startup. */
    @Transactional
    public void seedSystemTemplates() {
        if (repository.count() > 0 && repository.findByTemplateKey("tajweed-foundations").isPresent()) return;
        List<Seed> seeds = systemSeeds();
        for (Seed seed : seeds) {
            if (repository.existsByTemplateKey(seed.key)) continue;
            CourseTemplate t = new CourseTemplate();
            t.setTemplateKey(seed.key);
            t.setTitle(seed.title);
            t.setDescription(seed.description);
            t.setCategory(seed.category);
            t.setLevel(seed.level);
            t.setLocale("ar");
            t.setSchemaVersion(1);
            Map<String, Object> content = new LinkedHashMap<>();
            content.put("modules", seed.modules);
            t.setDefaultContentJson(toJson(content));
            t.setSystem(true);
            t.setStatus(CourseTemplateStatus.ACTIVE);
            repository.save(t);
        }
    }

    private record Seed(String key, String title, String description, String category, String level, List<Map<String, Object>> modules) {}

    private Map<String, Object> module(String title, Map<String, Object>... lessons) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("title", title);
        m.put("lessons", List.of(lessons));
        return m;
    }
    private Map<String, Object> lesson(String title, int minutes, String[] objectives, Map<String, Object>... blocks) {
        Map<String, Object> l = new LinkedHashMap<>();
        l.put("title", title);
        l.put("durationMinutes", minutes);
        l.put("objectives", List.of(objectives));
        l.put("blocks", List.of(blocks));
        return l;
    }
    private Map<String, Object> text(String heading, String text) {
        Map<String, Object> c = new LinkedHashMap<>();
        if (heading != null) c.put("heading", heading);
        c.put("text", text);
        return Map.of("type", "TEXT", "content", c);
    }
    private Map<String, Object> callout(String variant, String title, String text) {
        return Map.of("type", "CALLOUT", "content", Map.of("variant", variant, "title", title, "text", text));
    }
    private Map<String, Object> reflection(String prompt) {
        return Map.of("type", "REFLECTION", "content", Map.of("prompt", prompt));
    }
    private Map<String, Object> flashcards(String[][] cards) {
        List<Map<String, Object>> list = new ArrayList<>();
        for (String[] c : cards) list.add(Map.of("front", c[0], "back", c[1]));
        return Map.of("type", "FLASHCARD", "content", Map.of("cards", list));
    }

    @SafeVarargs
    private List<Map<String, Object>> systemSeedsList(Map<String, Object>... items) { return List.of(items); }

    private List<Seed> systemSeeds() {
        List<Seed> list = new ArrayList<>();
        list.add(new Seed("tajweed-foundations", "أساسيات علم التجويد",
                "مقدمة شاملة في علم التجويد: تعريفه، حكمه، ومراتب القراءة، مع أنشطة تأملية.",
                "TAJWEED", "BEGINNER", List.of(
                module("مدخل إلى علم التجويد",
                        lesson("ما هو علم التجويد؟", 20, new String[]{"تعريف علم التجويد", "بيان الغاية من تعلمه"},
                                text("تعريف علم التجويد", "علم التجويد هو العلم الذي يبحث في كيفية النطق بالحروف العربية من مخارجها وصفاتها، وإعطاء كل حرف حقه ومستحقه."),
                                callout("INFO", "تنبيه", "يُتعلَّم التجويد بالتلقّي والمشافهة عن معلم مجيد، وهذه الدروس العلمية مرافقة للتمرين العملي."),
                                reflection("اذكر سببين يدفعانك إلى إتقان تلاوة القرآن الكريم."))))));
        list.add(new Seed("articulation-points", "مخارج الحروف",
                "دراسة مخارج الحروف العربية الخمسة عشر في حلق، ولسان، وشفتين، وخيشوم، وجوف.",
                "TAJWEED", "BEGINNER", List.of(
                module("المخارج العامة",
                        lesson("أقسام المخارج", 25, new String[]{"معرفة المخارج الخمسة العامة", "تمييز الحروف الحلقية"},
                                text("المخارج الخمسة", "المخارج العامة خمسة: الجوف، والحلق، واللسان، والشفتان، والخيشوم. ولكل مخرج منها مخارج خاصة تتوزع عليها الحروف."),
                                flashcards(new String[][]{{"مخرج الجوف", "حروف المد الثلاثة: الألف والواو والياء"}, {"مخرج الخيشوم", "الغنة"}}),
                                reflection("ميّز بين الحروف الحلقية والشفوية بأمثلة من كلمات قصيرة."))))));
        list.add(new Seed("letter-characteristics", "صفات الحروف",
                "الصفات اللازمة للحروف: الجهر والهمس، الشدة والرخاوة، الاستعلاء والاستفال، وغيرها.",
                "TAJWEED", "INTERMEDIATE", List.of(
                module("الصفات المتضادة",
                        lesson("الجهر والهمس", 25, new String[]{"تعريف الجهر والهمس", "إعطاء أمثلة على كل صفة"},
                                text("الجهر والهمس", "الجهر هو انحباس جريان النفس عند النطق بالحرف، والهمس هو جريان النفس. ويُعرف الجهر بقوة الاعتماد على المخرج."),
                                callout("TIP", "طريقة الحفظ", "اجمع الحروف المهموسة في عبارة: «فحثه شخص سكت»."),
                                reflection("صنّف الحروف الآتية إلى مجهورة ومهموسة: ب، ت، ج، ح، س."))))));
        list.add(new Seed("noon-sakinah-tanween", "أحكام النون الساكنة والتنوين",
                "الإظهار، الإدغام، الإقلاب، والإخفاء، مع أمثلة تطبيقية.",
                "TAJWEED", "BEGINNER", List.of(
                module("الأحكام الأربعة",
                        lesson("الإظهار والإدغام", 30, new String[]{"معرفة حروف الإظهار", "معرفة حروف الإدغام وأقسامه"},
                                text("الإظهار", "الإظهار هو إخراج النون الساكنة أو التنوين من غير غنة ظاهرة عند حروف الحلق الستة: الهمزة والهاء والعين والحاء والغين والخاء."),
                                text("الإدغام", "الإدغام هو إدخال النون الساكنة أو التنوين في الحرف الذي بعدهما، وحروفه مجموعة في «يرملون»، وهو قسمان: بغنة وبغير غنة."),
                                flashcards(new String[][]{{"حروف الإظهار", "ء ه ع ح غ خ"}, {"حروف الإدغام", "ي ر م ل و ن"}}),
                                reflection("استخرج مثالاً واحداً على الإظهار ومثالاً على الإدغام من تلاوتك."))))));
        list.add(new Seed("meem-sakinah", "أحكام الميم الساكنة",
                "الإخفاء الشفوي، الإدغام الشفوي، والإظهار الشفوي.",
                "TAJWEED", "BEGINNER", List.of(
                module("أحكام الميم الساكنة",
                        lesson("الإخفاء والإدغام والإظهار", 20, new String[]{"تفريق أحكام الميم الساكنة", "معرفة حروف كل حكم"},
                                text("أحكام الميم الساكنة", "للميم الساكنة ثلاثة أحكام: الإخفاء الشفوي عند الباء، والإدغام الشفوي عند الميم، والإظهار الشفوي عند بقية الحروف."),
                                callout("WARNING", "تنبيه", "يُسمى الإدغام الشفوي إدغاماً للميم في الميم مع بقاء الغنة."),
                                reflection("بيّن الحكم في الميم الساكنة في قولك: «اركب معنا»."))))));
        list.add(new Seed("madd-rules", "أحكام المدود",
                "المد الأصلي والمد الفرعي، وأقسام المد بسبب الهمز أو السكون.",
                "TAJWEED", "INTERMEDIATE", List.of(
                module("المد الطبيعي والفرعي",
                        lesson("المد الأصلي", 20, new String[]{"تعريف المد الأصلي", "مقداره"},
                                text("المد الأصلي", "المد الأصلي هو أن لا تقوم بالحرف همزة بعده ولا سكون، ويمد بمقدار حركتين."),
                                text("المد الفرعي", "ينقسم المد الفرعي إلى ما سببه الهمز، وهو المتصل والمنفصل والبدل، وإلى ما سببه السكون، وهو العارض للسكون واللازم."),
                                callout("INFO", "ملاحظة", "تختلف مقادير المدود الفرعية برواية ورش عن حفص، فراجع أحكام رواية ورش مع معلمك."),
                                reflection("قارن بين المد المتصل والمنفصل من حيث المقدار."))))));
        list.add(new Seed("sun-moon-letters", "اللام الشمسية والقمرية",
                "التعرف على اللام الشمسية والقمرية وطريقة النطق الصحيحة.",
                "TAJWEED", "BEGINNER", List.of(
                module("اللام الشمسية والقمرية",
                        lesson("التعريف والأمثلة", 15, new String[]{"التمييز بين اللامين", "قراءة الأمثلة قراءة صحيحة"},
                                text("اللام الشمسية", "اللام الشمسية هي التي تُكتب ولا تُنطق، ويُشدَّد الحرف الذي بعدها، مثل: «الشمس»."),
                                text("اللام القمرية", "اللام القمرية هي التي تُكتب وتُنطق ساكنة، مثل: «القمر»."),
                                flashcards(new String[][]{{"اللام الشمسية", "تُكتب ولا تُنطق وبعدها حرف مشدد"}, {"اللام القمرية", "تُكتب وتُنطق ساكنة"}}),
                                reflection("صنّف الكلمتين «الكتاب» و«الدار»."))))));
        list.add(new Seed("waqf-ibtida", "الوقف والابتداء",
                "أقسام الوقف والابتداء، وعلامات الوقف في المصحف.",
                "TAJWEED", "INTERMEDIATE", List.of(
                module("الوقف والابتداء",
                        lesson("أقسام الوقف", 25, new String[]{"معرفة أقسام الوقف", "اختيار موضع الوقف المناسب"},
                                text("الوقف والابتداء", "الوقف هو قطع الصوت زمناً يتنفس فيه القارئ بقصد استئناف القراءة. وهو حسنة يُفهم بها المعنى."),
                                callout("TIP", "قاعدة عملية", "الوقف على رؤوس الآي سنة، ويُستحب أن يكون الابتداء كلاماً تاماً مفيداً."),
                                reflection("لماذا يُعدّ الوقف والابتداء من تمام المعنى؟"))))));
        list.add(new Seed("juz-amma-hifz-1", "حفظ جزء عمّ (1): من سورة النبأ إلى سورة النازعات",
                "خطة حفظ متدرجة لسور جزء عمّ مع مراجعة دورية برواية ورش.",
                "MEMORIZATION", "BEGINNER", List.of(
                module("خطة الحفظ",
                        lesson("أصول الحفظ والمراجعة", 30, new String[]{"تنظيم جدول الحفظ", "بناء عادة المراجعة اليومية"},
                                text("خطة الحفظ", "قسّم حفظك إلى مقاطع صغيرة، وابدأ بسماع المقطع من قارئ مُجيد برواية ورش قبل حفظه، ثم راجع ما حفظته في اليوم التالي."),
                                callout("TIP", "المرافقة الصوتية", "استخدم المصحف المرتل برواية ورش المعتمد لدى معلمك، مع التحقق من نسبة التسجيل."),
                                reflection("اكتب هدفك لهذا الأسبوع من الحفظ والمراجعة."))))));
        list.add(new Seed("fatiha-warsh", "قراءة الفاتحة برواية ورش",
                "أحكام خاصة بسورة الفاتحة عند القراءة برواية ورش من طريق الأزرق.",
                "RECITATION", "BEGINNER", List.of(
                module("الفاتحة برواية ورش",
                        lesson("ملاحظات الأداء", 20, new String[]{"التنبيه على مواضع الأداء الخاصة برواية ورش"},
                                text("قراءة الفاتحة", "يحرص القارئ برواية ورش على مراعاة الأصول التي تخصّ روايته، ومنها أحكام اللامات والمدود وتفخيم الراء وترقيقها حسب القواعد."),
                                callout("INFO", "تنبيه علمي", "هذا الدرس إرشادي عام، والأحكام التفصيلية تؤخذ عن معلم مجيد مجاز برواية ورش."),
                                reflection("ما الفرق الذي لاحظته بين قراءتك وقراءة معلمك؟"))))));
        list.add(new Seed("ra-lam-rules", "أحكام الراء واللام",
                "تفخيم الراء وترقيقها، وأحكام اللام في لفظ الجلالة.",
                "TAJWEED", "ADVANCED", List.of(
                module("أحكام الراء واللام",
                        lesson("الراء واللام", 30, new String[]{"معرفة حالات تفخيم الراء وترقيقها", "معرفة حكم اللام في لفظ الجلالة"},
                                text("أحكام الراء", "تُفخَّم الراء إذا كانت مفتوحة أو مضمومة، وتُرقَّق إذا كانت مكسورة، مع مراعاة الأحوال التفصيلية التي تطرأ على السكون والوقف."),
                                text("لام لفظ الجلالة", "لام لفظ الجلالة تكون مفخمة إذا سبقها فتح أو ضم، ومرققة إذا سبقها كسر."),
                                reflection("طبّق القاعدة على مثالين من اختيارك."))))));
        list.add(new Seed("revision-consolidation", "مراجعة وتثبيت",
                "قالب عام لبناء جلسات مراجعة وتثبيت المحفوظ والمتعلم.",
                "REVISION", "INTERMEDIATE", List.of(
                module("جلسة مراجعة",
                        lesson("تنظيم جلسة المراجعة", 25, new String[]{"تخطيط جلسة مراجعة فعالة"},
                                text("خطوات المراجعة", "قسّم الجلسة إلى: مراجعة الماضي، وسماع المقطع الجديد، وتصحيح الأخطاء المتكررة، وتدوين الملاحظات."),
                                callout("TIP", "قاعدة", "المراجعة القليلة المستمرة خير من المراجعة الكثيرة المنقطعة."),
                                reflection("أي جزء من تلاوتك يحتاج إلى مراجعة إضافية؟"))))));
        return list;
    }

    private Map<String, Object> fromJson(String json) {
        try { return objectMapper.readValue(json, new TypeReference<LinkedHashMap<String, Object>>() {}); }
        catch (Exception e) { throw new IllegalStateException("Stored template content is not valid JSON", e); }
    }
    private String toJson(Object value) {
        try { return objectMapper.writeValueAsString(value); }
        catch (Exception e) { throw new IllegalStateException("Unable to serialize template content", e); }
    }
    private String blankToNull(String s) { return s == null || s.isBlank() ? null : s.trim(); }
}
