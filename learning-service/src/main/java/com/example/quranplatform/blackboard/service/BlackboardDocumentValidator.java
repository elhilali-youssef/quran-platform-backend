package com.example.quranplatform.blackboard.service;

import com.example.quranplatform.common.error.ApiException;
import com.example.quranplatform.common.error.ErrorCodes;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

/** Validates and normalizes the structured blackboard drawing document (no HTML/SVG/scripts). */
@Component
@RequiredArgsConstructor
public class BlackboardDocumentValidator {
    public static final int SCHEMA_VERSION = 1;
    private static final int MAX_BYTES = 1_000_000;
    private static final int MAX_ITEMS = 5000;
    private static final Pattern COLOR = Pattern.compile("^#([0-9a-fA-F]{6}|[0-9a-fA-F]{8})$");
    private final ObjectMapper objectMapper;

    public String validateAndNormalize(Object rawDocument) {
        if (rawDocument instanceof String s) {
            if (s.getBytes(StandardCharsets.UTF_8).length > MAX_BYTES) throw fail("Document exceeds the maximum size of 1000000 bytes.");
            try { rawDocument = objectMapper.readValue(s, Map.class); }
            catch (Exception e) { throw fail("document must be a JSON object or JSON-encoded object."); }
        }
        if (!(rawDocument instanceof Map<?, ?> raw)) throw fail("document is required and must be an object.");
        allowOnly(raw, "document", Set.of("schemaVersion", "width", "height", "background", "items", "quranReference", "meta"));
        Map<String, Object> out = new LinkedHashMap<>();
        int schemaVersion = raw.get("schemaVersion") == null ? SCHEMA_VERSION : requireInt(raw, "schemaVersion", "document", 1, SCHEMA_VERSION);
        out.put("schemaVersion", schemaVersion);
        out.put("width", raw.containsKey("width") ? requireInt(raw, "width", "document", 320, 4096) : 1280);
        out.put("height", raw.containsKey("height") ? requireInt(raw, "height", "document", 240, 4096) : 720);
        out.put("background", raw.containsKey("background") ? requireColor(raw, "background", "document") : "#FFFFFF");
        if (raw.get("quranReference") != null) out.put("quranReference", normalizeQuranRef(raw.get("quranReference")));
        if (raw.get("meta") != null) out.put("meta", normalizeMeta(raw.get("meta")));
        Object itemsObj = raw.get("items");
        if (!(itemsObj instanceof List<?> items)) throw fail("document.items must be a list.");
        if (items.size() > MAX_ITEMS) throw fail("document.items allows at most " + MAX_ITEMS + " items.");
        List<Map<String, Object>> normItems = new ArrayList<>();
        for (int i = 0; i < items.size(); i++) normItems.add(normalizeItem(items.get(i), i));
        out.put("items", normItems);
        try {
            String json = objectMapper.writeValueAsString(out);
            if (json.getBytes(StandardCharsets.UTF_8).length > MAX_BYTES) throw fail("Document exceeds the maximum size of 1000000 bytes.");
            return json;
        } catch (ApiException e) { throw e; }
        catch (Exception e) { throw fail("Unable to serialize blackboard document."); }
    }

    private Map<String, Object> normalizeQuranRef(Object value) {
        if (!(value instanceof Map<?, ?> m)) throw fail("quranReference must be an object.");
        allowOnly(m, "quranReference", Set.of("editionId", "surahNumber", "ayahNumber", "ayahId", "note"));
        Map<String, Object> out = new LinkedHashMap<>();
        if (m.get("editionId") != null) out.put("editionId", requireUuidString(m.get("editionId"), "quranReference.editionId"));
        if (m.get("ayahId") != null) out.put("ayahId", requireUuidString(m.get("ayahId"), "quranReference.ayahId"));
        if (m.get("surahNumber") != null) out.put("surahNumber", requireInt(m, "surahNumber", "quranReference", 1, 114));
        if (m.get("ayahNumber") != null) out.put("ayahNumber", requireInt(m, "ayahNumber", "quranReference", 1, 300));
        if (m.get("note") != null) out.put("note", requireText(m.get("note"), "quranReference.note", 1000));
        return out;
    }
    private Map<String, Object> normalizeMeta(Object value) {
        if (!(value instanceof Map<?, ?> m)) throw fail("meta must be an object.");
        allowOnly(m, "meta", Set.of("pageNumberLabel", "lessonTitle"));
        Map<String, Object> out = new LinkedHashMap<>();
        for (String k : List.of("pageNumberLabel", "lessonTitle")) {
            if (m.get(k) != null) out.put(k, requireText(m.get(k), "meta." + k, 300));
        }
        return out;
    }

    private Map<String, Object> normalizeItem(Object obj, int index) {
        String where = "items[" + index + "]";
        if (!(obj instanceof Map<?, ?> raw)) throw fail(where + " must be an object.");
        if (!(raw.get("type") instanceof String typeRaw)) throw fail(where + ".type is required.");
        String type = typeRaw.trim().toUpperCase();
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("type", type);
        if (raw.get("id") != null) out.put("id", requireText(raw.get("id"), where + ".id", 80));
        switch (type) {
            case "STROKE" -> {
                allowOnly(raw, where, Set.of("type", "id", "color", "width", "points", "opacity"));
                out.put("color", raw.get("color") == null ? "#111827" : requireColor(raw, "color", where));
                out.put("width", raw.get("width") == null ? 3 : requireInt(raw, "width", where, 1, 64));
                Object ptsObj = raw.get("points");
                if (!(ptsObj instanceof List<?> pts) || pts.isEmpty() || pts.size() > 10000) throw fail(where + ".points must be a non-empty list of at most 10000 points.");
                List<List<Number>> points = new ArrayList<>();
                for (Object p : pts) {
                    if (!(p instanceof List<?> pair) || pair.size() != 2) throw fail(where + ".points entries must be [x, y] pairs.");
                    double x = requireCoord(pair.get(0), where + ".points[].x", 10000);
                    double y = requireCoord(pair.get(1), where + ".points[].y", 10000);
                    List<Number> n = new ArrayList<>(2);
                    if (x == Math.rint(x)) n.add((int) x); else n.add(x);
                    if (y == Math.rint(y)) n.add((int) y); else n.add(y);
                    points.add(n);
                }
                out.put("points", points);
                if (raw.get("opacity") != null) out.put("opacity", requireInt(raw, "opacity", where, 0, 100) / 100.0);
            }
            case "TEXT" -> {
                allowOnly(raw, where, Set.of("type", "id", "x", "y", "text", "color", "fontSize"));
                out.put("x", requireInt(raw, "x", where, 0, 10000));
                out.put("y", requireInt(raw, "y", where, 0, 10000));
                out.put("text", requireText(raw.get("text"), where + ".text", 4000));
                out.put("color", raw.get("color") == null ? "#111827" : requireColor(raw, "color", where));
                out.put("fontSize", raw.get("fontSize") == null ? 24 : requireInt(raw, "fontSize", where, 8, 200));
            }
            case "RECT", "LINE" -> {
                Set<String> fields = type.equals("RECT")
                        ? Set.of("type", "id", "x", "y", "width", "height", "color", "filled")
                        : Set.of("type", "id", "x1", "y1", "x2", "y2", "color", "width");
                allowOnly(raw, where, fields);
                for (String k : fields) {
                    if (k.equals("type") || k.equals("id") || k.equals("color") || k.equals("filled") || (k.equals("width") && type.equals("LINE"))) continue;
                    out.put(k, requireInt(raw, k, where, 0, 10000));
                }
                if (type.equals("LINE")) out.put("width", raw.get("width") == null ? 2 : requireInt(raw, "width", where, 1, 64));
                out.put("color", raw.get("color") == null ? "#111827" : requireColor(raw, "color", where));
                if (type.equals("RECT")) out.put("filled", Boolean.TRUE.equals(raw.get("filled")));
            }
            default -> throw fail(where + ".type must be STROKE, TEXT, RECT or LINE.");
        }
        return out;
    }

    private static void allowOnly(Map<?, ?> map, String where, Set<String> allowed) {
        for (Object k : map.keySet()) {
            if (!(k instanceof String key) || !allowed.contains(key)) throw fail(where + " contains an unexpected field: " + k);
        }
    }
    private String requireColor(Map<?, ?> m, String key, String where) {
        Object v = m.get(key);
        if (!(v instanceof String s) || !COLOR.matcher(s.trim()).matches()) throw fail(where + "." + key + " must be a hex color like #112233.");
        return s.trim();
    }
    private int requireInt(Map<?, ?> m, String key, String where, int min, int max) {
        Object v = m.get(key);
        if (!(v instanceof Number n)) throw fail(where + "." + key + " must be an integer.");
        double d = n.doubleValue();
        if (d != Math.rint(d) || d < min || d > max) throw fail(where + "." + key + " must be between " + min + " and " + max + ".");
        return (int) d;
    }
    private double requireCoord(Object v, String where, double max) {
        if (!(v instanceof Number n)) throw fail(where + " must be a number.");
        double d = n.doubleValue();
        if (!Double.isFinite(d) || d < 0 || d > max) throw fail(where + " is out of range.");
        return d;
    }
    private String requireText(Object v, String where, int max) {
        if (!(v instanceof String s) || s.isBlank()) throw fail(where + " is required.");
        String t = s.trim();
        if (t.length() > max) throw fail(where + " exceeds " + max + " characters.");
        String lower = t.toLowerCase();
        if (lower.contains("javascript:") || lower.contains("data:") || lower.contains("<script") || lower.contains("<svg")) throw fail(where + " contains disallowed active content.");
        return t;
    }
    private String requireUuidString(Object v, String where) {
        try { return java.util.UUID.fromString(String.valueOf(v)).toString(); }
        catch (Exception e) { throw fail(where + " must be a UUID."); }
    }
    private static ApiException fail(String message) { return ApiException.badRequest(ErrorCodes.VALIDATION_FAILED, message); }
}
