package com.example.quranplatform.bootstrap;

import com.example.quranplatform.course.service.CourseTemplateService;
import com.example.quranplatform.recitation.entity.TajweedRule;
import com.example.quranplatform.recitation.repository.TajweedRuleRepository;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class LearningSeedServiceImpl implements LearningSeedService {
    private static final Logger log = LoggerFactory.getLogger(LearningSeedServiceImpl.class);
    private final TajweedRuleRepository tajweedRuleRepository;
    private final CourseTemplateService courseTemplateService;

    @Transactional
    public void seedTajweedRules() {
        List<RuleSeed> seeds = ruleSeeds();
        Map<String, UUID> codeToId = new LinkedHashMap<>();
        for (TajweedRule existing : tajweedRuleRepository.findAll()) codeToId.put(existing.getCode().toUpperCase(), existing.getId());
        int created = 0;
        for (RuleSeed seed : seeds) {
            if (codeToId.containsKey(seed.code())) continue;
            TajweedRule rule = new TajweedRule();
            rule.setCode(seed.code());
            rule.setNameAr(seed.nameAr());
            rule.setNameEn(seed.nameEn());
            rule.setDescription(seed.description());
            rule.setCategory(seed.category());
            rule.setParentId(seed.parentCode() == null ? null : codeToId.get(seed.parentCode()));
            rule.setSortOrder(seed.sortOrder());
            rule.setTaxonomyVersion("1.0");
            rule.setActive(true);
            rule = tajweedRuleRepository.save(rule);
            codeToId.put(rule.getCode(), rule.getId());
            created++;
        }
        if (created > 0) log.info("Seeded {} Tajweed taxonomy rule(s)", created);
    }

    @Transactional
    public void seedCourseTemplates() { courseTemplateService.seedSystemTemplates(); }

    private record RuleSeed(String code, String nameAr, String nameEn, String description, String category,
                            String parentCode, int sortOrder) {}

    private List<RuleSeed> ruleSeeds() {
        List<RuleSeed> list = new ArrayList<>();
        list.add(new RuleSeed("NOON_SAKINAH_TANWEEN", "أحكام النون الساكنة والتنوين", "Rules of Noon Sakinah and Tanween",
                "الأحكام الأربعة للنون الساكنة والتنوين: الإظهار، الإدغام، الإقلاب، الإخفاء.", "NOON", null, 10));
        list.add(new RuleSeed("IDHAR_HALQI", "الإظهار الحلقي", "Izhar Halqi",
                "إظهار النون الساكنة أو التنوين عند حروف الحلق الستة.", "NOON", "NOON_SAKINAH_TANWEEN", 11));
        list.add(new RuleSeed("IDGHAM_GHUNNAH", "الإدغام بغنة", "Idgham with Ghunnah",
                "إدغام النون الساكنة أو التنوين في حروف (ينمو) مع الغنة.", "NOON", "NOON_SAKINAH_TANWEEN", 12));
        list.add(new RuleSeed("IDGHAM_BILA_GHUNNAH", "الإدغام بغير غنة", "Idgham without Ghunnah",
                "إدغام النون الساكنة أو التنوين في اللام والراء بغير غنة.", "NOON", "NOON_SAKINAH_TANWEEN", 13));
        list.add(new RuleSeed("IQLAB", "الإقلاب", "Iqlab",
                "قلب النون الساكنة أو التنوين ميماً مخفاة مع الغنة عند الباء.", "NOON", "NOON_SAKINAH_TANWEEN", 14));
        list.add(new RuleSeed("IKHFAA_HAQIQI", "الإخفاء الحقيقي", "Ikhfa Haqiqi",
                "إخفاء النون الساكنة أو التنوين عند الحروف الخمسة عشر مع الغنة.", "NOON", "NOON_SAKINAH_TANWEEN", 15));
        list.add(new RuleSeed("MEEM_SAKINAH", "أحكام الميم الساكنة", "Rules of Meem Sakinah",
                "أحكام الميم الساكنة: الإخفاء الشفوي، الإدغام المتماثلين الصغير، الإظهار الشفوي.", "MEEM", null, 20));
        list.add(new RuleSeed("IKHFAA_SHAFAWI", "الإخفاء الشفوي", "Ikhfa Shafawi",
                "إخفاء الميم الساكنة عند الباء مع الغنة.", "MEEM", "MEEM_SAKINAH", 21));
        list.add(new RuleSeed("IDGHAM_MITHLAYNI", "الإدغام المتماثلين الصغير", "Idgham Mithlayni",
                "إدغام الميم الساكنة في ميم متحركة بعدها.", "MEEM", "MEEM_SAKINAH", 22));
        list.add(new RuleSeed("IZHAR_SHAFAWI", "الإظهار الشفوي", "Izhar Shafawi",
                "إظهار الميم الساكنة عند باقي الحروف.", "MEEM", "MEEM_SAKINAH", 23));
        list.add(new RuleSeed("MADD", "أحكام المدود", "Rules of Madd",
                "أقسام المد الطبيعي والفرعي وأحكامه.", "MADD", null, 30));
        list.add(new RuleSeed("MADD_TABII", "المد الطبيعي", "Natural Madd",
                "مد الحروف الثلاثة بمقدار حركتين دون سبب.", "MADD", "MADD", 31));
        list.add(new RuleSeed("MADD_MUTTASIL", "المد المتصل", "Connected Madd",
                "مد حرف المد والهمزة في كلمة واحدة.", "MADD", "MADD", 32));
        list.add(new RuleSeed("MADD_MUNFASIL", "المد المنفصل", "Separated Madd",
                "مد حرف المد والهمزة في كلمتين منفصلتين.", "MADD", "MADD", 33));
        list.add(new RuleSeed("MADD_LAZIM", "المد اللازم", "Obligatory Madd",
                "مد حرف المد عند سكون لازم أو تشديد.", "MADD", "MADD", 34));
        list.add(new RuleSeed("MADD_ARID_LISSUKOON", "المد العارض للسكون", "Temporary Madd for Sukoon",
                "مد حرف المد عند الوقف بسكون عارض.", "MADD", "MADD", 35));
        list.add(new RuleSeed("QALQALAH", "القلقلة", "Qalqalah",
                "اضطراب الصوت عند النطق بحروف القلقلة الساكنة (قطب جد).", "QALQALAH", null, 40));
        list.add(new RuleSeed("GHUNNAH", "الغنة", "Ghunnah",
                "صوت أنفي يلازم النون والميم المشددتين.", "GHUNNAH", null, 50));
        list.add(new RuleSeed("WAQF_IBTIDA", "الوقف والابتداء", "Waqf and Ibtida",
                "أحكام الوقف على أواخر الكلم والابتداء بها.", "WAQF", null, 60));
        list.add(new RuleSeed("TAJWEED_GENERAL", "ملاحظات تجويدية عامة", "General Tajweed Notes",
                "ملاحظات عامة على الأداء والتلاوة لا تندرج تحت تصنيف محدد.", "GENERAL", null, 90));
        list.add(new RuleSeed("OTHER", "أخرى", "Other",
                "تصنيف احتياطي للملاحظات التجويدية غير المصنفة.", "OTHER", null, 99));
        return list;
    }
}
