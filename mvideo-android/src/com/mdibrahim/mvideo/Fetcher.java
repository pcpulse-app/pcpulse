package com.mdibrahim.mvideo;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.Map;

/** Downloads one file with progress, and merges a video track with an audio track. */
class Fetcher {

    interface Progress {
        void onProgress(long done, long total);
    }

    static class Cancelled extends IOException {
        Cancelled() { super("Cancelled"); }
    }

    interface Flag {
        boolean cancelled();
    }

    static void download(File dest, String url, Map<String, String> headers, Progress p, Flag flag) throws IOException {
        HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
        c.setInstanceFollowRedirects(true);
        c.setConnectTimeout(15000);
        c.setReadTimeout(30000);
        if (headers != null) for (Map.Entry<String, String> e : headers.entrySet()) c.setRequestProperty(e.getKey(), e.getValue());
        try {
            int code = c.getResponseCode();
            if (code >= 400) throw new IOException("The video server refused it (HTTP " + code + ").");
            long total = c.getContentLengthLong();
            InputStream in = c.getInputStream();
            OutputStream out = new FileOutputStream(dest);
            byte[] buf = new byte[65536];
            long done = 0;
            int r;
            try {
                while ((r = in.read(buf)) != -1) {
                    if (flag != null && flag.cancelled()) throw new Cancelled();
                    out.write(buf, 0, r);
                    done += r;
                    if (p != null) p.onProgress(done, total);
                }
            } finally {
                try { out.close(); } catch (Exception ignored) {}
                try { in.close(); } catch (Exception ignored) {}
            }
        } finally {
            c.disconnect();
        }
    }
}
