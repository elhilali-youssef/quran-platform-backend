package com.example.quranplatform.attendance.service;

import com.example.quranplatform.common.error.ApiException;
import com.example.quranplatform.common.error.ErrorCodes;
import com.example.quranplatform.common.util.ArabicTextShaper;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.util.List;
import javax.imageio.ImageIO;

/** Deterministic server-side PNG attendance sheet renderer with Arabic shaping and RTL layout. */
@Component
public class AttendancePngRenderer {
    private static final int WIDTH = 1080;
    private static final int PADDING = 44;
    private static final int ROW_HEIGHT = 56;
    private static final Color HEADER_BG = new Color(15, 76, 92);
    private static final Color HEADER_FG = Color.WHITE;
    private static final Color ROW_ALT = new Color(244, 247, 249);
    private static final Color BORDER = new Color(214, 222, 228);
    private static final Color TEXT = new Color(17, 24, 39);

    public record Row(String studentName, String statusLabel, String note) {}

    public byte[] render(String title, String subtitle, String dateLine, List<Row> rows, String footer) {
        String safeTitle = title == null ? "" : title;
        int headerHeight = 190;
        int tableHeader = 64;
        int height = headerHeight + tableHeader + Math.max(rows.size(), 1) * ROW_HEIGHT + 90;
        BufferedImage image = new BufferedImage(WIDTH, height, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = image.createGraphics();
        try {
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            Font base = loadFont();
            g.setColor(Color.WHITE);
            g.fillRect(0, 0, WIDTH, height);
            // Header band
            g.setColor(HEADER_BG);
            g.fillRect(0, 0, WIDTH, headerHeight);
            g.setColor(HEADER_FG);
            g.setFont(base.deriveFont(Font.BOLD, 40f));
            drawRight(g, safeTitle, WIDTH - PADDING, 72);
            g.setFont(base.deriveFont(Font.PLAIN, 24f));
            if (subtitle != null) drawRight(g, subtitle, WIDTH - PADDING, 116);
            if (dateLine != null) drawRight(g, dateLine, WIDTH - PADDING, 152);

            int y = headerHeight;
            // Table header
            g.setColor(new Color(232, 238, 242));
            g.fillRect(PADDING, y, WIDTH - 2 * PADDING, tableHeader);
            int colNameRight = WIDTH - PADDING - 24;
            int colStatusRight = 420;
            int colNoteRight = 250;
            g.setColor(TEXT);
            g.setFont(base.deriveFont(Font.BOLD, 24f));
            drawRight(g, "الطالب", colNameRight, y + 40);
            drawRight(g, "الحالة", colStatusRight, y + 40);
            drawRight(g, "ملاحظة", colNoteRight, y + 40);
            y += tableHeader;

            g.setFont(base.deriveFont(Font.PLAIN, 22f));
            if (rows.isEmpty()) {
                g.setColor(new Color(107, 114, 128));
                drawCentered(g, "لا توجد سجلات حضور", WIDTH / 2, y + 36);
                y += ROW_HEIGHT;
            }
            int index = 0;
            for (Row row : rows) {
                if (index % 2 == 1) {
                    g.setColor(ROW_ALT);
                    g.fillRect(PADDING, y, WIDTH - 2 * PADDING, ROW_HEIGHT);
                }
                g.setColor(BORDER);
                g.setStroke(new BasicStroke(1f));
                g.drawLine(PADDING, y + ROW_HEIGHT, WIDTH - PADDING, y + ROW_HEIGHT);
                g.drawLine(WIDTH - PADDING - 24, y, WIDTH - PADDING - 24, y + ROW_HEIGHT);
                g.setColor(TEXT);
                drawRight(g, row.studentName() == null ? "" : row.studentName(), colNameRight, y + 36);
                drawRight(g, row.statusLabel() == null ? "" : row.statusLabel(), colStatusRight, y + 36);
                String note = row.note() == null ? "" : row.note();
                if (note.length() > 40) note = note.substring(0, 40) + "…";
                drawRight(g, note, colNoteRight, y + 36);
                y += ROW_HEIGHT;
                index++;
            }
            // Outer table border
            g.setColor(BORDER);
            g.drawRect(PADDING, headerHeight, WIDTH - 2 * PADDING, tableHeader + Math.max(rows.size(), 1) * ROW_HEIGHT);
            g.setColor(new Color(107, 114, 128));
            g.setFont(base.deriveFont(Font.PLAIN, 18f));
            if (footer != null) drawRight(g, footer, WIDTH - PADDING, height - 36);
        } finally {
            g.dispose();
        }
        try (ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            ImageIO.write(image, "png", out);
            return out.toByteArray();
        } catch (Exception e) {
            throw new ApiException(HttpStatus.INTERNAL_SERVER_ERROR, ErrorCodes.INTERNAL_ERROR, "Unable to render attendance image.");
        }
    }

    private Font loadFont() {
        String[] candidates = {
                "/usr/share/fonts/truetype/noto/NotoNaskhArabic-Regular.ttf",
                "/usr/share/fonts/truetype/noto/NotoSansArabic-Regular.ttf",
                "/usr/share/fonts/truetype/dejavu/DejaVuSans.ttf",
                "/Library/Fonts/Arial Unicode.ttf"
        };
        for (String path : candidates) {
            File f = new File(path);
            if (f.isFile()) {
                try { return Font.createFont(Font.TRUETYPE_FONT, f); }
                catch (Exception ignored) {}
            }
        }
        return new Font(Font.SANS_SERIF, Font.PLAIN, 24);
    }

    private void drawRight(Graphics2D g, String text, int rightX, int baselineY) {
        String visual = ArabicTextShaper.shape(text);
        FontMetrics fm = g.getFontMetrics();
        g.drawString(visual, rightX - fm.stringWidth(visual), baselineY);
    }
    private void drawCentered(Graphics2D g, String text, int centerX, int baselineY) {
        String visual = ArabicTextShaper.shape(text);
        FontMetrics fm = g.getFontMetrics();
        g.drawString(visual, centerX - fm.stringWidth(visual) / 2, baselineY);
    }
}
