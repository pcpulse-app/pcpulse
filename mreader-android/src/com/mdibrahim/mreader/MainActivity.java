package com.mdibrahim.mreader;

import android.app.Activity;
import android.graphics.Color;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.speech.tts.TextToSpeech;
import android.speech.tts.UtteranceProgressListener;
import android.text.Spannable;
import android.text.SpannableString;
import android.text.style.BackgroundColorSpan;
import android.view.View;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;

public class MainActivity extends Activity {

    private static final int MAX_BYTES = 3 * 1024 * 1024;
    private static final String UA =
        "Mozilla/5.0 (Linux; Android 13) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120 Mobile Safari/537.36";

    private EditText urlInput;
    private Button fetchBtn, playBtn, speedBtn, saveBtn;
    private TextView statusText, artTitle, artBody, wordsText, savedEmpty;
    private LinearLayout savedRow;
    private ScrollView artScroll;

    private String curTitle = "";
    private String curUrl = "";
    private String curText = "";
    private final List<String> chunks = new ArrayList<String>();
    private final List<Integer> offsets = new ArrayList<Integer>();
    private int chunkIndex = 0;
    private boolean paused = false;
    private float rate = 1.0f;

    private TextToSpeech tts;
    private boolean ttsReady = false;
    private final Handler ui = new Handler(Looper.getMainLooper());

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        setContentView(R.layout.activity_main);

        urlInput = (EditText) findViewById(R.id.urlInput);
        fetchBtn = (Button) findViewById(R.id.fetchBtn);
        playBtn = (Button) findViewById(R.id.playBtn);
        speedBtn = (Button) findViewById(R.id.speedBtn);
        saveBtn = (Button) findViewById(R.id.saveBtn);
        statusText = (TextView) findViewById(R.id.statusText);
        artTitle = (TextView) findViewById(R.id.artTitle);
        artBody = (TextView) findViewById(R.id.artBody);
        wordsText = (TextView) findViewById(R.id.wordsText);
        savedEmpty = (TextView) findViewById(R.id.savedEmpty);
        savedRow = (LinearLayout) findViewById(R.id.savedRow);
        artScroll = (ScrollView) findViewById(R.id.artScroll);

        fetchBtn.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { fetchFromField(); }
        });
        playBtn.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { togglePlay(); }
        });
        speedBtn.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { cycleRate(); }
        });
        saveBtn.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { saveCurrent(); }
        });

        initTts();
        refreshSaved();

        if (getIntent() != null && Intent_ACTION_SEND.equals(getIntent().getAction())) {
            String shared = getIntent().getStringExtra(android.content.Intent.EXTRA_TEXT);
            String url = ArticleCore.normalizeUrl(shared);
            if (url.length() > 0) {
                urlInput.setText(url);
                fetch(url);
            }
        }
    }

    private static final String Intent_ACTION_SEND = "android.intent.action.SEND";

    @Override
    protected void onNewIntent(android.content.Intent intent) {
        super.onNewIntent(intent);
        if (intent != null && Intent_ACTION_SEND.equals(intent.getAction())) {
            String shared = intent.getStringExtra(android.content.Intent.EXTRA_TEXT);
            String url = ArticleCore.normalizeUrl(shared);
            if (url.length() > 0) {
                urlInput.setText(url);
                fetch(url);
            }
        }
    }

    // ---------- fetching ----------

    private void fetchFromField() {
        String url = ArticleCore.normalizeUrl(urlInput.getText().toString());
        if (url.length() == 0) {
            statusText.setText("Paste a link first.");
            return;
        }
        urlInput.setText(url);
        fetch(url);
    }

    private void fetch(final String url) {
        stopSpeaking();
        statusText.setText("Fetching " + ArticleCore.hostOf(url) + " ...");
        fetchBtn.setEnabled(false);
        new Thread(new Runnable() {
            public void run() {
                String html = null;
                String error = null;
                try {
                    html = download(url);
                } catch (Exception e) {
                    error = e.getClass().getSimpleName();
                }
                final String fHtml = html;
                final String fError = error;
                ui.post(new Runnable() {
                    public void run() { onFetched(url, fHtml, fError); }
                });
            }
        }).start();
    }

    private String download(String url) throws Exception {
        HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
        c.setConnectTimeout(15000);
        c.setReadTimeout(20000);
        c.setInstanceFollowRedirects(true);
        c.setRequestProperty("User-Agent", UA);
        c.setRequestProperty("Accept", "text/html,application/xhtml+xml");
        int code = c.getResponseCode();
        if (code < 200 || code >= 400) {
            throw new java.io.IOException("HTTP " + code);
        }
        String ctype = c.getContentType() == null ? "" : c.getContentType().toLowerCase(Locale.ROOT);
        String charset = "UTF-8";
        int cs = ctype.indexOf("charset=");
        if (cs >= 0) {
            charset = ctype.substring(cs + 8).trim();
            int semi = charset.indexOf(';');
            if (semi > 0) charset = charset.substring(0, semi);
        }
        InputStream in = c.getInputStream();
        java.io.ByteArrayOutputStream buf = new java.io.ByteArrayOutputStream();
        byte[] tmp = new byte[16384];
        int n;
        int total = 0;
        while ((n = in.read(tmp)) > 0) {
            buf.write(tmp, 0, n);
            total += n;
            if (total > MAX_BYTES) break;
        }
        in.close();
        String html = buf.toString(charset);
        String lower = html.toLowerCase(Locale.ROOT);
        int meta = lower.indexOf("charset=");
        if (meta >= 0 && meta < 2000 && charset.equalsIgnoreCase("UTF-8")) {
            String m = html.substring(meta + 8, Math.min(html.length(), meta + 28));
            m = m.replaceAll("[^A-Za-z0-9_\\-]", " ");
            String guess = m.trim().split("\\s+")[0];
            if (guess.length() > 2 && !guess.equalsIgnoreCase("UTF-8")) {
                try {
                    html = new String(buf.toByteArray(), guess);
                } catch (Exception ignored) { }
            }
        }
        return html;
    }

    private void onFetched(String url, String html, String error) {
        fetchBtn.setEnabled(true);
        if (html == null) {
            statusText.setText("That link did not load" + (error == null ? "." : " (" + error + ")."));
            return;
        }
        String title = ArticleCore.extractTitle(html);
        List<String> blocks = ArticleCore.extractBlocks(html);
        String text = ArticleCore.toPlainText(blocks);
        if (text.length() < 200) {
            statusText.setText("No readable article text on that page.");
            return;
        }
        curTitle = title.length() == 0 ? ArticleCore.hostOf(url) : title;
        curUrl = url;
        curText = text;
        artTitle.setText(curTitle);
        artBody.setText(text);
        splitChunks();
        chunkIndex = 0;
        int words = text.split("\\s+").length;
        wordsText.setText(words + " words");
        statusText.setText("Ready. " + ArticleCore.hostOf(url) + ", about " +
            Math.max(1, words / 180) + " min of listening.");
    }

    // ---------- speech ----------

    private void initTts() {
        tts = new TextToSpeech(this, new TextToSpeech.OnInitListener() {
            public void onInit(int status) {
                if (status != TextToSpeech.SUCCESS || tts == null) {
                    statusText.setText("No text-to-speech voice on this phone.");
                    return;
                }
                tts.setSpeechRate(rate);
                tts.setOnUtteranceProgressListener(new UtteranceProgressListener() {
                    public void onStart(String id) { }
                    public void onDone(String id) {
                        ui.post(new Runnable() {
                            public void run() { advance(); }
                        });
                    }
                    public void onError(String id) {
                        ui.post(new Runnable() {
                            public void run() {
                                statusText.setText("The voice stopped. Check the phone's text-to-speech settings.");
                                setPlayingUi(false);
                            }
                        });
                    }
                });
                ttsReady = true;
            }
        });
    }

    private void applyLanguage() {
        if (!ttsReady || tts == null) return;
        boolean arabic = false;
        for (int i = 0; i < Math.min(curText.length(), 4000); i++) {
            char ch = curText.charAt(i);
            if (ch >= 0x0600 && ch <= 0x06FF) { arabic = true; break; }
        }
        Locale loc = arabic ? new Locale("ar") : Locale.US;
        int res = tts.setLanguage(loc);
        if (res == TextToSpeech.LANG_MISSING_DATA || res == TextToSpeech.LANG_NOT_SUPPORTED) {
            tts.setLanguage(Locale.getDefault());
            if (arabic) statusText.setText("No Arabic voice installed, using the phone's default voice.");
        }
    }

    private void splitChunks() {
        chunks.clear();
        offsets.clear();
        List<String> s = ArticleCore.sentences(curText);
        int from = 0;
        for (String part : s) {
            int at = curText.indexOf(part, from);
            if (at < 0) at = from;
            chunks.add(part);
            offsets.add(at);
            from = at + part.length();
        }
    }

    private void togglePlay() {
        if (curText.length() == 0) {
            statusText.setText("Fetch an article first.");
            return;
        }
        if (tts == null || !ttsReady) {
            statusText.setText("Text-to-speech is not ready on this phone.");
            return;
        }
        if (tts.isSpeaking()) {
            paused = true;
            tts.stop();
            setPlayingUi(false);
            statusText.setText("Paused at " + (chunkIndex + 1) + " of " + chunks.size() + ".");
            return;
        }
        if (!paused || chunkIndex >= chunks.size()) chunkIndex = 0;
        paused = false;
        applyLanguage();
        setPlayingUi(true);
        speakFrom(chunkIndex);
    }

    private void speakFrom(int i) {
        if (i >= chunks.size()) {
            setPlayingUi(false);
            statusText.setText("Finished.");
            chunkIndex = 0;
            highlight(-1);
            return;
        }
        chunkIndex = i;
        highlight(i);
        android.os.Bundle params = new android.os.Bundle();
        params.putFloat(TextToSpeech.Engine.KEY_PARAM_VOLUME, 1.0f);
        tts.speak(chunks.get(i), TextToSpeech.QUEUE_FLUSH, params, String.valueOf(i));
        statusText.setText("Reading " + (i + 1) + " of " + chunks.size() + ".");
    }

    private void advance() {
        if (paused) return;
        int next = chunkIndex + 1;
        if (next >= chunks.size()) {
            setPlayingUi(false);
            statusText.setText("Finished.");
            chunkIndex = 0;
            highlight(-1);
            return;
        }
        speakFrom(next);
    }

    private void stopSpeaking() {
        paused = false;
        if (tts != null && ttsReady) tts.stop();
        setPlayingUi(false);
        highlight(-1);
    }

    private void setPlayingUi(boolean playing) {
        playBtn.setText(playing ? "Pause" : "Listen");
        if (playing) {
            getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        } else {
            getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        }
    }

    private void highlight(int i) {
        if (curText.length() == 0) return;
        if (i < 0 || i >= chunks.size()) {
            artBody.setText(curText);
            return;
        }
        int start = offsets.get(i);
        int end = Math.min(curText.length(), start + chunks.get(i).length());
        if (start < 0 || end <= start) {
            artBody.setText(curText);
            return;
        }
        SpannableString sp = new SpannableString(curText);
        sp.setSpan(new BackgroundColorSpan(0xFFF3DCDC), start, end, Spannable.SPAN_EXCLUSIVE_EXCLUSIVE);
        artBody.setText(sp);
        scrollToOffset(start);
    }

    /** Keep the sentence being read on screen without yanking the text on every chunk. */
    private void scrollToOffset(final int offset) {
        if (artScroll == null) return;
        artBody.post(new Runnable() {
            public void run() {
                android.text.Layout lay = artBody.getLayout();
                if (lay == null) return;
                int line = lay.getLineForOffset(Math.min(offset, Math.max(0, lay.getText().length() - 1)));
                int y = lay.getLineTop(line);
                int view = artScroll.getHeight();
                int cur = artScroll.getScrollY();
                int lh = lay.getLineBottom(line) - lay.getLineTop(line);
                if (y < cur || y > cur + view - 3 * lh) {
                    artScroll.smoothScrollTo(0, Math.max(0, y - view / 3));
                }
            }
        });
    }

    private void cycleRate() {
        if (rate < 1.05f) rate = 1.25f;
        else if (rate < 1.3f) rate = 1.5f;
        else if (rate < 1.6f) rate = 0.75f;
        else rate = 1.0f;
        speedBtn.setText(String.format(Locale.US, "%.2fx", rate).replace("0x", "x"));
        if (tts != null && ttsReady) tts.setSpeechRate(rate);
        boolean was = tts != null && tts.isSpeaking();
        if (was) {
            paused = false;
            speakFrom(chunkIndex);
        }
    }

    // ---------- saved articles ----------

    private File savedDir() {
        File d = new File(getFilesDir(), "saved");
        if (!d.exists()) d.mkdirs();
        return d;
    }

    private void saveCurrent() {
        if (curText.length() == 0) {
            statusText.setText("Nothing to save yet.");
            return;
        }
        try {
            File f = new File(savedDir(), System.currentTimeMillis() + ".txt");
            FileOutputStream out = new FileOutputStream(f);
            String head = curTitle.replace('\n', ' ') + "\n" + curUrl.replace('\n', ' ') + "\n";
            out.write(head.getBytes("UTF-8"));
            out.write(curText.getBytes("UTF-8"));
            out.close();
            statusText.setText("Saved. It stays on the phone for offline listening.");
            refreshSaved();
        } catch (Exception e) {
            statusText.setText("Could not save: " + e.getMessage());
        }
    }

    private void refreshSaved() {
        savedRow.removeAllViews();
        File[] files = savedDir().listFiles();
        if (files == null || files.length == 0) {
            savedRow.setVisibility(View.GONE);
            savedEmpty.setVisibility(View.VISIBLE);
            return;
        }
        Arrays.sort(files, new java.util.Comparator<File>() {
            public int compare(File a, File b) { return b.getName().compareTo(a.getName()); }
        });
        savedRow.setVisibility(View.VISIBLE);
        savedEmpty.setVisibility(View.GONE);
        int shown = 0;
        for (final File f : files) {
            if (shown >= 4) break;
            String title = readFirstLine(f);
            if (title.length() == 0) continue;
            TextView chip = new TextView(this);
            chip.setText(title.length() > 16 ? title.substring(0, 16) + "..." : title);
            chip.setTextSize(11);
            chip.setTextColor(0xFF141414);
            chip.setBackgroundResource(R.drawable.bg_chip);
            chip.setPadding(dp(10), dp(8), dp(10), dp(8));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            lp.rightMargin = dp(6);
            chip.setLayoutParams(lp);
            chip.setOnClickListener(new View.OnClickListener() {
                public void onClick(View v) { loadSaved(f); }
            });
            savedRow.addView(chip);
            shown++;
        }
    }

    private String readFirstLine(File f) {
        try {
            java.io.BufferedReader r = new java.io.BufferedReader(
                new java.io.InputStreamReader(new java.io.FileInputStream(f), "UTF-8"));
            String line = r.readLine();
            r.close();
            return line == null ? "" : line.trim();
        } catch (Exception e) {
            return "";
        }
    }

    private void loadSaved(File f) {
        try {
            String all = new String(readAll(f), "UTF-8");
            int a = all.indexOf('\n');
            int b = all.indexOf('\n', a + 1);
            if (a < 0 || b < 0) return;
            stopSpeaking();
            curTitle = all.substring(0, a).trim();
            curUrl = all.substring(a + 1, b).trim();
            curText = all.substring(b + 1);
            artTitle.setText(curTitle);
            artBody.setText(curText);
            splitChunks();
            chunkIndex = 0;
            int words = curText.split("\\s+").length;
            wordsText.setText(words + " words");
            urlInput.setText(curUrl);
            statusText.setText("Loaded from saved. Offline listening ready.");
        } catch (Exception e) {
            statusText.setText("Could not open that one.");
        }
    }

    private byte[] readAll(File f) throws Exception {
        InputStream in = new java.io.FileInputStream(f);
        java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream();
        byte[] buf = new byte[8192];
        int n;
        while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
        in.close();
        return out.toByteArray();
    }

    private int dp(int v) {
        return (int) (v * getResources().getDisplayMetrics().density);
    }

    @Override
    protected void onDestroy() {
        if (tts != null) {
            tts.stop();
            tts.shutdown();
        }
        super.onDestroy();
    }
}
