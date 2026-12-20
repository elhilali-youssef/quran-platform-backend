package com.example.quranplatform.blackboard.service;

import com.example.quranplatform.common.error.ApiException;
import com.example.quranplatform.common.error.ErrorCodes;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import javax.imageio.ImageIO;

/** Deterministic server-side PNG rendering of the structured blackboard document. */
@Component
@RequiredArgsConstructor
public class BlackboardPngRenderer {
    private final ObjectMapper objectMapper;
    private static final int MAX_DIMENSION = 4096;

    public byte[] render(String documentJson) {
        Map<String, Object> doc;
        try { doc = objectMapper.readValue(documentJson, new TypeReference<Map<String, Object>>() {}); }
        catch (Exception e) { throw ApiException.badRequest(ErrorCodes.VALIDATION_FAILED, "Blackboard document is not valid JSON."); }
        int width = 1280, height = 720;
        if (doc.get("width") instanceof Number n) width = clamp(n.intValue(), 320, MAX_DIMENSION);
        if (doc.get("height") instanceof Number n) height = clamp(n.intValue(), 240, MAX_DIMENSION);
        Color background = parseColor(doc.get("background"), Color.WHITE);
        BufferedImage image = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = image.createGraphics();
        try {
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            g.setColor(background);
            g.fillRect(0, 0, width, height);
            Object itemsObj = doc.get("items");
            if (itemsObj instanceof List<?> items) {
                for (Object itemObj : items) {
                    if (!(itemObj instanceof Map<?, ?> raw)) continue;
                    String type = String.valueOf(raw.get("type"));
                    if ("STROKE".equals(type)) drawStroke(g, raw, width, height);
                    else if ("TEXT".equals(type)) drawText(g, raw, width, height);
                    else if ("RECT".equals(type)) drawRect(g, raw, width, height);
                    else if ("LINE".equals(type)) drawLine(g, raw, width, height);
                }
            }
        } finally {
            g.dispose();
        }
        try (ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            ImageIO.write(image, "png", out);
            return out.toByteArray();
        } catch (Exception e) {
            throw new ApiException(HttpStatus.INTERNAL_SERVER_ERROR, ErrorCodes.INTERNAL_ERROR, "Unable to render blackboard preview.");
        }
    }

    private void drawStroke(Graphics2D g, Map<?, ?> item, int w, int h) {
        if (!(item.get("points") instanceof List<?> pts)) return;
        List<int[]> points = new ArrayList<>();
        for (Object p : pts) {
            if (p instanceof List<?> pair && pair.size() >= 2 && pair.get(0) instanceof Number x && pair.get(1) instanceof Number y) {
                points.add(new int[]{clamp(x.intValue(), 0, w), clamp(y.intValue(), 0, h)});
            }
        }
        if (points.size() < 2) return;
        g.setColor(parseColor(item.get("color"), Color.BLACK));
        int strokeWidth = item.get("width") instanceof Number n ? clamp(n.intValue(), 1, 64) : 3;
        g.setStroke(new BasicStroke(strokeWidth, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        for (int i = 1; i < points.size(); i++) {
            g.drawLine(points.get(i - 1)[0], points.get(i - 1)[1], points.get(i)[0], points.get(i)[1]);
        }
    }
    private void drawText(Graphics2D g, Map<?, ?> item, int w, int h) {
        if (!(item.get("text") instanceof String text)) return;
        g.setColor(parseColor(item.get("color"), Color.BLACK));
        int size = item.get("fontSize") instanceof Number n ? clamp(n.intValue(), 8, 200) : 24;
        g.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, size));
        int x = item.get("x") instanceof Number n ? clamp(n.intValue(), 0, w) : 20;
        int y = item.get("y") instanceof Number n ? clamp(n.intValue(), 0, h) : 40;
        String[] lines = text.split("\\n");
        for (int i = 0; i < lines.length; i++) g.drawString(lines[i], x, y + i * (int) (size * 1.3));
    }
    private void drawRect(Graphics2D g, Map<?, ?> item, int w, int h) {
        g.setColor(parseColor(item.get("color"), Color.BLACK));
        int x = num(item.get("x"), 0), y = num(item.get("y"), 0), rw = num(item.get("width"), 10), rh = num(item.get("height"), 10);
        if (Boolean.TRUE.equals(item.get("filled"))) g.fillRect(clamp(x, 0, w), clamp(y, 0, h), clamp(rw, 0, w), clamp(rh, 0, h));
        else g.drawRect(clamp(x, 0, w), clamp(y, 0, h), clamp(rw, 0, w), clamp(rh, 0, h));
    }
    private void drawLine(Graphics2D g, Map<?, ?> item, int w, int h) {
        g.setColor(parseColor(item.get("color"), Color.BLACK));
        g.setStroke(new BasicStroke(item.get("width") instanceof Number n ? clamp(n.intValue(), 1, 64) : 2));
        g.drawLine(clamp(num(item.get("x1"), 0), 0, w), clamp(num(item.get("y1"), 0), 0, h),
                clamp(num(item.get("x2"), 0), 0, w), clamp(num(item.get("y2"), 0), 0, h));
    }
    private int num(Object v, int fallback) { return v instanceof Number n ? n.intValue() : fallback; }
    private int clamp(int v, int min, int max) { return Math.max(min, Math.min(max, v)); }
    private Color parseColor(Object v, Color fallback) {
        if (!(v instanceof String s)) return fallback;
        try { return Color.decode(s.trim()); } catch (Exception e) { return fallback; }
    }
}
