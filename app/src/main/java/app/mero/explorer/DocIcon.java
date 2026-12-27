package app.mero.explorer;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.text.TextPaint;
import android.util.LruCache;

import java.util.Locale;

/**
 * A document tile: the file's own extension on a coloured band, over the first page when there is
 * one to draw. A PDF, a Word file and a spreadsheet are told apart at a glance, and a document that
 * cannot be rendered still gets this tile instead of an empty box.
 */
final class DocIcon {

    private static final int CACHE_BYTES = 6 * 1024 * 1024;
    private static LruCache<String, Bitmap> memory;

    private DocIcon() {
    }

    private static LruCache<String, Bitmap> cache() {
        if (memory == null) {
            memory = new LruCache<String, Bitmap>(CACHE_BYTES) {
                @Override
                protected int sizeOf(String key, Bitmap value) {
                    return value.getByteCount();
                }
            };
        }
        return memory;
    }

    /** The band label for a name, or null when the file is not a document we draw for. */
    static String labelFor(String name) {
        String lower = name.toLowerCase(Locale.US);
        int dot = lower.lastIndexOf('.');
        if (dot < 0 || dot == lower.length() - 1) {
            return null;
        }
        String ext = lower.substring(dot + 1);
        if (ext.equals("pdf")) {
            return "PDF";
        }
        if (ext.equals("doc")) {
            return "DOC";
        }
        if (ext.equals("docx")) {
            return "DOCX";
        }
        if (ext.equals("odt")) {
            return "ODT";
        }
        if (ext.equals("rtf")) {
            return "RTF";
        }
        if (ext.equals("xls")) {
            return "XLS";
        }
        if (ext.equals("xlsx")) {
            return "XLSX";
        }
        if (ext.equals("csv")) {
            return "CSV";
        }
        if (ext.equals("ppt")) {
            return "PPT";
        }
        if (ext.equals("pptx")) {
            return "PPTX";
        }
        if (ext.equals("txt")) {
            return "TXT";
        }
        if (ext.equals("md")) {
            return "MD";
        }
        if (ext.equals("log")) {
            return "LOG";
        }
        if (ext.equals("json")) {
            return "JSON";
        }
        if (ext.equals("xml")) {
            return "XML";
        }
        if (ext.equals("html")) {
            return "HTML";
        }
        return null;
    }

    static int colourFor(String label) {
        if (label.startsWith("PDF")) {
            return 0xFFD8342A;
        }
        if (label.startsWith("DOC") || label.equals("ODT") || label.equals("RTF")) {
            return 0xFF2B579A;
        }
        if (label.startsWith("XLS") || label.equals("CSV")) {
            return 0xFF1E7245;
        }
        if (label.startsWith("PPT")) {
            return 0xFFC4411C;
        }
        if (label.equals("JSON") || label.equals("XML") || label.equals("HTML")) {
            return 0xFF9A6A00;
        }
        return 0xFF5B6270;
    }

    /** A drawn sheet carrying the extension, for documents with no first page to show. */
    static Bitmap card(String label, int sizePx) {
        String key = "card:" + label + ":" + sizePx;
        Bitmap cached = cache().get(key);
        if (cached != null && !cached.isRecycled()) {
            return cached;
        }
        Bitmap made = compose(label, null, sizePx);
        cache().put(key, made);
        return made;
    }

    /** The page (or the drawn sheet) with the extension band over it. */
    static Bitmap compose(String label, Bitmap page, int sizePx) {
        int size = Math.max(24, sizePx);
        Bitmap out = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(out);
        float s = size;
        Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        paint.setFilterBitmap(true);

        paint.setColor(0xFFEFF1F5);
        canvas.drawRoundRect(new RectF(0, 0, s, s), s * 0.16f, s * 0.16f, paint);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(Math.max(1f, s * 0.014f));
        paint.setColor(0xFFD9DDE5);
        canvas.drawRoundRect(new RectF(s * 0.007f, s * 0.007f, s * 0.993f, s * 0.993f),
                s * 0.155f, s * 0.155f, paint);
        paint.setStyle(Paint.Style.FILL);

        float left = s * 0.15f;
        float top = s * 0.08f;
        float right = s * 0.85f;
        float bottom = s * 0.62f;
        if (page != null && !page.isRecycled()) {
            // The page fills the tile from the top and is cropped at the bottom, the way a first
            // page reads in a file manager, rather than floating small in the middle.
            float scale = (right - left) / Math.max(1, page.getWidth());
            RectF target = new RectF(left, top, right, top + page.getHeight() * scale);
            canvas.save();
            canvas.clipRect(left, top, right, bottom);
            canvas.drawBitmap(page, null, target, paint);
            canvas.restore();
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(Math.max(1f, s * 0.014f));
            paint.setColor(0xFFC7CDD8);
            canvas.drawRect(left, top, right, bottom, paint);
            paint.setStyle(Paint.Style.FILL);
        } else {
            sheet(canvas, paint, left, top, right, bottom);
        }
        band(canvas, label, s);
        return out;
    }

    private static void sheet(Canvas canvas, Paint paint, float left, float top,
                              float right, float bottom) {
        float fold = (right - left) * 0.24f;
        Path page = new Path();
        page.moveTo(left, top);
        page.lineTo(right - fold, top);
        page.lineTo(right, top + fold);
        page.lineTo(right, bottom);
        page.lineTo(left, bottom);
        page.close();
        paint.setColor(0xFFFFFFFF);
        canvas.drawPath(page, paint);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(Math.max(1f, (right - left) * 0.035f));
        paint.setColor(0xFFC7CDD8);
        canvas.drawPath(page, paint);
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(0xFFE8EBF1);
        Path corner = new Path();
        corner.moveTo(right - fold, top);
        corner.lineTo(right - fold, top + fold);
        corner.lineTo(right, top + fold);
        corner.close();
        canvas.drawPath(corner, paint);

        paint.setColor(0xFFD3D9E3);
        float height = Math.max(1.5f, (bottom - top) * 0.05f);
        float gap = (bottom - top) * 0.12f;
        float startX = left + (right - left) * 0.17f;
        float endX = right - (right - left) * 0.17f;
        float y = top + gap * 1.6f;
        for (int i = 0; i < 4; i++) {
            float lineEnd = i == 3 ? startX + (endX - startX) * 0.55f : endX;
            canvas.drawRoundRect(new RectF(startX, y, lineEnd, y + height),
                    height / 2f, height / 2f, paint);
            y += height + gap;
        }
    }

    private static void band(Canvas canvas, String label, float s) {
        TextPaint text = new TextPaint(Paint.ANTI_ALIAS_FLAG);
        text.setTypeface(Typeface.create(Typeface.DEFAULT, Typeface.BOLD));
        text.setTextSize(s * 0.20f);
        text.setColor(0xFFFFFFFF);
        float padH = s * 0.08f;
        float widest = s * 0.88f;
        float width = Math.min(widest, text.measureText(label) + padH * 2f);
        float height = s * 0.26f;
        float left = (s - width) / 2f;
        float top = s * 0.66f;

        Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        paint.setColor(colourFor(label));
        canvas.drawRoundRect(new RectF(left, top, left + width, top + height),
                height * 0.3f, height * 0.3f, paint);

        float textWidth = text.measureText(label);
        if (textWidth > width - padH * 1.1f) {
            text.setTextSize(text.getTextSize() * (width - padH * 1.1f) / textWidth);
            textWidth = text.measureText(label);
        }
        float baseline = top + height / 2f - (text.descent() + text.ascent()) / 2f;
        canvas.drawText(label, (s - textWidth) / 2f, baseline, text);
    }

}
