package com.mdibrahim.mvideo;

import org.schabi.newpipe.extractor.downloader.Downloader;
import org.schabi.newpipe.extractor.downloader.Request;
import org.schabi.newpipe.extractor.downloader.Response;
import org.schabi.newpipe.extractor.exceptions.ReCaptchaException;

import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Lets the extractor library talk HTTP through the phone's normal network stack. */
class NpDownloader extends Downloader {
    @Override
    public Response execute(Request r) throws IOException, ReCaptchaException {
        HttpURLConnection c = (HttpURLConnection) new URL(r.url()).openConnection();
        c.setRequestMethod(r.httpMethod());
        c.setInstanceFollowRedirects(true);
        c.setConnectTimeout(15000);
        c.setReadTimeout(25000);
        if (r.headers() != null) {
            for (Map.Entry<String, List<String>> e : r.headers().entrySet()) {
                if (e.getKey() == null) continue;
                for (String v : e.getValue()) c.addRequestProperty(e.getKey(), v);
            }
        }
        if (r.dataToSend() != null) {
            c.setDoOutput(true);
            c.getOutputStream().write(r.dataToSend());
        }
        int code = c.getResponseCode();
        InputStream in = code >= 400 ? c.getErrorStream() : c.getInputStream();
        String body = in == null ? "" : Net.read(in);
        Map<String, List<String>> h = new HashMap<>();
        for (Map.Entry<String, List<String>> e : c.getHeaderFields().entrySet()) {
            if (e.getKey() == null) continue;
            h.put(e.getKey(), new ArrayList<>(e.getValue()));
        }
        c.disconnect();
        return new Response(code, c.getResponseMessage(), h, body, r.url());
    }
}
