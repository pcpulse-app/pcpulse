package com.mdibrahim.mcpdf;
/*
 * Minimal PDF writer: one JPEG per page, DCTDecode straight into the file.
 * Pure java.io so the same code runs in the app and in the desktop test.
 */
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

public final class PdfWriter {

    public static final float A4_W = 595.28f, A4_H = 841.89f;

    private static final class Page {
        byte[] jpeg; int w, h; float pw, ph;
    }

    private final List<Page> pages = new ArrayList<>();
    private String title = "Scanned document";

    public void setTitle(String t) { if (t != null && t.length() > 0) title = t; }

    public void addPage(byte[] jpeg, int w, int h) {
        Page p = new Page();
        p.jpeg = jpeg; p.w = w; p.h = h;
        boolean landscape = w > h;
        p.pw = landscape ? A4_H : A4_W;
        p.ph = landscape ? A4_W : A4_H;
        pages.add(p);
    }

    public int pageCount() { return pages.size(); }

    public void writeTo(OutputStream out) throws IOException {
        if (pages.isEmpty()) throw new IOException("no pages");
        ByteArrayOutputStream b = new ByteArrayOutputStream(1 << 20);
        List<Integer> offsets = new ArrayList<>();
        offsets.add(0); // object 0 is free

        write(b, "%PDF-1.4\n%\u00e2\u00e3\u00cf\u00d3\n");

        int objCount = 2 + pages.size() * 3 + 1; // catalog, pages, per page 3, info
        int infoNum = objCount;

        StringBuilder kids = new StringBuilder();
        for (int i = 0; i < pages.size(); i++) kids.append(3 + i * 3).append(" 0 R ");
        StringBuilder mediaBoxes = new StringBuilder();

        offsets.add(b.size());
        write(b, "1 0 obj\n<< /Type /Catalog /Pages 2 0 R >>\nendobj\n");
        offsets.add(b.size());
        write(b, "2 0 obj\n<< /Type /Pages /Kids [" + kids.toString().trim() + "] /Count " + pages.size() + " >>\nendobj\n");

        for (int i = 0; i < pages.size(); i++) {
            Page p = pages.get(i);
            int pageNum = 3 + i * 3, contentNum = pageNum + 1, imgNum = pageNum + 2;

            offsets.add(b.size());
            write(b, pageNum + " 0 obj\n<< /Type /Page /Parent 2 0 R /MediaBox [0 0 "
                    + fmt(p.pw) + " " + fmt(p.ph) + "] /Resources << /XObject << /Im0 " + imgNum
                    + " 0 R >> >> /Contents " + contentNum + " 0 R >>\nendobj\n");

            String content = "q\n" + fmt(p.pw) + " 0 0 " + fmt(p.ph) + " 0 0 cm\n/Im0 Do\nQ\n";
            byte[] cb = content.getBytes(StandardCharsets.US_ASCII);
            offsets.add(b.size());
            write(b, contentNum + " 0 obj\n<< /Length " + cb.length + " >>\nstream\n");
            b.write(cb);
            write(b, "endstream\nendobj\n");

            offsets.add(b.size());
            write(b, imgNum + " 0 obj\n<< /Type /XObject /Subtype /Image /Width " + p.w + " /Height " + p.h
                    + " /ColorSpace /DeviceRGB /BitsPerComponent 8 /Filter /DCTDecode /Length " + p.jpeg.length + " >>\nstream\n");
            b.write(p.jpeg);
            write(b, "\nendstream\nendobj\n");
        }

        offsets.add(b.size());
        write(b, infoNum + " 0 obj\n<< /Title (" + esc(title) + ") /Producer (M Cpdf 1.0.0) /Creator (M Cpdf) >>\nendobj\n");

        int xrefAt = b.size();
        write(b, "xref\n0 " + (objCount + 1) + "\n");
        write(b, "0000000000 65535 f \n");
        for (int i = 1; i <= objCount - 1; i++) {
            write(b, pad(offsets.get(i)) + " 00000 n \n");
        }
        write(b, "trailer\n<< /Size " + (objCount + 1) + " /Root 1 0 R /Info " + infoNum + " 0 R >>\nstartxref\n"
                + xrefAt + "\n%%EOF\n");
        b.writeTo(out);
        out.flush();
    }

    private static void write(ByteArrayOutputStream b, String s) throws IOException {
        b.write(s.getBytes(StandardCharsets.US_ASCII));
    }

    private static String pad(int v) {
        String s = Integer.toString(v);
        while (s.length() < 10) s = "0" + s;
        return s;
    }

    private static String fmt(float f) {
        return String.format(java.util.Locale.US, "%.2f", f);
    }

    private static String esc(String s) {
        StringBuilder sb = new StringBuilder();
        for (char c : s.toCharArray()) {
            if (c == '(' || c == ')' || c == '\\') sb.append('\\');
            sb.append(c);
        }
        return sb.toString();
    }
}
