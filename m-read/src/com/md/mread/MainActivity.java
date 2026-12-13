package com.md.mread;

import android.animation.ObjectAnimator;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.Color;
import android.os.Bundle;
import android.provider.Settings;
import android.speech.tts.Voice;
import android.text.Editable;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.view.View;
import android.view.animation.DecelerateInterpolator;
import android.widget.AdapterView;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.TextView;
import android.widget.Toast;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.Date;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

public class MainActivity extends Activity {

    private static final String VERSION = "v1.0.1";

    private Prefs prefs;
    private SpeechEngine speech;

    private View pageHome, pageApps, pageVoices;
    private int currentPage = 0;

    private View statusDot;
    private TextView statusTitle, statusBody, btnAccess;
    private ToggleView switchMaster, switchCodes;
    private TextView masterSub, codesSub;
    private TextView pillMale, pillFemale, voiceInfo, voiceNote, internetLine, btnTest, btnVoices;
    private TextView appsCount, appsSub, btnChoose;
    private LinearLayout recentList;
    private TextView recentEmpty;
    private ObjectAnimator pulse;

    private ListView appList;
    private EditText searchBox;
    private TextView appsSelectedLabel, appsHeadSub;
    private AppAdapter adapter;

    private ListView voiceList;

    private final List<AppInfo> allApps = new ArrayList<>();
    private final List<AppInfo> shownApps = new ArrayList<>();
    private final Map<String, String> labelOf = new HashMap<>();
    private boolean appsLoaded = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);
        prefs = Prefs.get(this);
        speech = SpeechEngine.get(this);

        pageHome = findViewById(R.id.pageHome);
        pageApps = findViewById(R.id.pageApps);
        pageVoices = findViewById(R.id.pageVoices);

        statusDot = findViewById(R.id.statusDot);
        statusTitle = (TextView) findViewById(R.id.statusTitle);
        statusBody = (TextView) findViewById(R.id.statusBody);
        btnAccess = (TextView) findViewById(R.id.btnAccess);
        switchMaster = (ToggleView) findViewById(R.id.switchMaster);
        switchCodes = (ToggleView) findViewById(R.id.switchCodes);
        masterSub = (TextView) findViewById(R.id.masterSub);
        codesSub = (TextView) findViewById(R.id.codesSub);
        pillMale = (TextView) findViewById(R.id.pillMale);
        pillFemale = (TextView) findViewById(R.id.pillFemale);
        voiceInfo = (TextView) findViewById(R.id.voiceInfo);
        voiceNote = (TextView) findViewById(R.id.voiceNote);
        internetLine = (TextView) findViewById(R.id.internetLine);
        btnTest = (TextView) findViewById(R.id.btnTest);
        btnVoices = (TextView) findViewById(R.id.btnVoices);
        appsCount = (TextView) findViewById(R.id.appsCount);
        appsSub = (TextView) findViewById(R.id.appsSub);
        btnChoose = (TextView) findViewById(R.id.btnChoose);
        recentList = (LinearLayout) findViewById(R.id.recentList);
        recentEmpty = (TextView) findViewById(R.id.recentEmpty);

        appList = (ListView) findViewById(R.id.appList);
        searchBox = (EditText) findViewById(R.id.searchBox);
        appsSelectedLabel = (TextView) findViewById(R.id.appsSelectedLabel);
        appsHeadSub = (TextView) findViewById(R.id.appsHeadSub);
        voiceList = (ListView) findViewById(R.id.voiceList);

        ((TextView) findViewById(R.id.versionBadge)).setText(VERSION);
        ((TextView) findViewById(R.id.versionText)).setText(VERSION);

        btnAccess.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                openAccessSettings();
            }
        });

        switchMaster.setOnCheckedChangeListener(new ToggleView.OnCheckedChangeListener() {
            @Override
            public void onCheckedChanged(boolean checked) {
                prefs.setMaster(checked);
                if (!checked) speech.stop();
                refreshMaster();
            }
        });

        switchCodes.setOnCheckedChangeListener(new ToggleView.OnCheckedChangeListener() {
            @Override
            public void onCheckedChanged(boolean checked) {
                prefs.setSkipCodes(checked);
                refreshCodes();
            }
        });

        pillMale.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                prefs.setFemale(false);
                refreshVoice();
                speakSample("أهلاً بيك، ده الصوت الرجالي.");
            }
        });

        pillFemale.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                prefs.setFemale(true);
                refreshVoice();
                speakSample("أهلاً بيك، ده الصوت النسائي.");
            }
        });

        btnTest.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                speakSample("أهلاً بيك. أنا م قراءة، هقرا لك إشعاراتك بالعامية المصرية زي ما هي مكتوبة.");
            }
        });

        btnVoices.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                showPage(2);
                fillVoices();
            }
        });

        btnChoose.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                showPage(1);
                if (!appsLoaded) loadApps();
            }
        });

        findViewById(R.id.backApps).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                showPage(0);
            }
        });

        findViewById(R.id.backVoices).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                showPage(0);
            }
        });

        findViewById(R.id.btnSelectAll).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                List<String> pkgs = new ArrayList<>();
                for (AppInfo a : shownApps) pkgs.add(a.pkg);
                prefs.selectAll(pkgs);
                adapter.notifyDataSetChanged();
                refreshAppsCount();
            }
        });

        findViewById(R.id.btnClear).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                prefs.clearAll();
                adapter.notifyDataSetChanged();
                refreshAppsCount();
            }
        });

        searchBox.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                applyFilter(s.toString());
            }

            @Override
            public void afterTextChanged(Editable s) {
            }
        });

        appList.setOnItemClickListener(new AdapterView.OnItemClickListener() {
            @Override
            public void onItemClick(AdapterView<?> parent, View view, int position, long id) {
                AppInfo item = adapter.getItem(position);
                prefs.toggle(item.pkg);
                View check = view.findViewById(R.id.appCheck);
                check.setScaleX(0.7f);
                check.setScaleY(0.7f);
                check.animate().scaleX(1f).scaleY(1f).setDuration(170).start();
                adapter.notifyDataSetChanged();
                refreshAppsCount();
            }
        });

        adapter = new AppAdapter(this, shownApps);
        appList.setAdapter(adapter);

        speech.setOnReady(new Runnable() {
            @Override
            public void run() {
                runOnUiThread(new Runnable() {
                    @Override
                    public void run() {
                        refreshVoice();
                        if (currentPage == 2) fillVoices();
                    }
                });
            }
        });

        refreshAll();
        animateIn();
        loadApps();
    }

    @Override
    protected void onResume() {
        super.onResume();
        refreshAll();
    }

    @Override
    public void onBackPressed() {
        if (currentPage != 0) {
            showPage(0);
        } else {
            super.onBackPressed();
        }
    }

    private void speakSample(String text) {
        if (speech.activeVoice() == null) {
            Toast.makeText(this, "No offline Arabic voice on this phone yet. Open Voices for what to install.", Toast.LENGTH_LONG).show();
            return;
        }
        speech.speak(text);
    }

    private void openAccessSettings() {
        try {
            startActivity(new Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS));
        } catch (Exception e) {
            try {
                startActivity(new Intent(Settings.ACTION_SETTINGS));
            } catch (Exception ignored) {
            }
        }
    }

    private boolean accessEnabled() {
        String flat = Settings.Secure.getString(getContentResolver(), "enabled_notification_listeners");
        return flat != null && flat.contains(getPackageName());
    }

    private void refreshAll() {
        refreshStatus();
        refreshMaster();
        refreshCodes();
        refreshVoice();
        refreshAppsCount();
        refreshRecent();
    }

    private void refreshStatus() {
        boolean on = accessEnabled();
        statusDot.setBackgroundResource(on ? R.drawable.bg_dot_on : R.drawable.bg_dot_off);
        if (on) {
            statusTitle.setText("Notification access is on");
            statusBody.setText("M Read can see notifications now. Tick the apps you want below and it reads them out loud.");
            btnAccess.setText("Access granted");
            btnAccess.setBackgroundResource(R.drawable.bg_btn_ghost);
            stopPulse();
        } else {
            statusTitle.setText("Notification access is off");
            statusBody.setText("Android only lets a reader app see notifications after you allow it once. Tap below, find M Read in the list and switch it on.");
            btnAccess.setText("Allow access");
            btnAccess.setBackgroundResource(R.drawable.bg_btn_red);
            startPulse();
        }
    }

    private void refreshMaster() {
        boolean on = prefs.master();
        switchMaster.setChecked(on);
        masterSub.setText(on ? "New notifications are spoken" : "Paused, nothing is spoken");
        masterSub.setTextColor(on ? Color.parseColor("#9A9AA6") : Color.parseColor("#E11D2A"));
    }

    private void refreshCodes() {
        boolean skip = prefs.skipCodes();
        switchCodes.setChecked(skip);
        codesSub.setText(skip ? "One-time codes (OTP) are not read out" : "One-time codes are read out too");
        codesSub.setTextColor(skip ? Color.parseColor("#9A9AA6") : Color.parseColor("#E11D2A"));
    }

    private void refreshVoice() {
        boolean female = prefs.isFemale();
        pillMale.setBackgroundResource(female ? R.drawable.bg_pill_off : R.drawable.bg_pill_on);
        pillFemale.setBackgroundResource(female ? R.drawable.bg_pill_on : R.drawable.bg_pill_off);
        pillMale.setTextColor(female ? Color.parseColor("#9A9AA6") : Color.WHITE);
        pillFemale.setTextColor(female ? Color.WHITE : Color.parseColor("#9A9AA6"));
        updateVoiceInfo();
    }

    private void updateVoiceInfo() {
        if (speech.isFailed()) {
            voiceInfo.setText("Your phone's speech engine did not start.");
            voiceNote.setText("Open Settings > General management > Text-to-speech, install a speech engine, then reopen M Read.");
            return;
        }
        if (!speech.isReady()) {
            voiceInfo.setText("Starting your phone's speech engine...");
            voiceNote.setText("");
            return;
        }

        int offline = speech.offlineCount();
        String pitch = prefs.isFemale() ? "1.22x" : "0.78x";

        if (offline == 0) {
            voiceInfo.setText("No offline Arabic voice on this phone yet.");
            voiceNote.setText("Install one: Settings > General management > Text-to-speech > Google speech services > Install voice data > Arabic. Until then nothing is read out loud.");
            internetLine.setText("M Read has no internet permission, so it will not fall back to a voice that needs the internet.");
            return;
        }

        Voice active = speech.activeVoice();
        if (active != null && active.isNetworkConnectionRequired()) {
            voiceInfo.setText("Reading with: " + speech.activeVoiceLabel());
            voiceInfo.setTextColor(Color.parseColor("#FF4B55"));
            voiceNote.setText("This voice sends the notification text to the speech engine's servers over the internet to speak it. M Read itself has no internet permission.");
            internetLine.setText("You chose this voice yourself on the Voices page. Pick an offline voice there to keep every notification on the phone.");
        } else {
            voiceInfo.setTextColor(Color.parseColor("#9A9AA6"));
            voiceInfo.setText("Reading with: " + speech.activeVoiceLabel());
            if (offline == 1) {
                voiceNote.setText("Male / Female here is approximated by pitch (" + pitch + "), because your phone has one offline Arabic voice.");
            } else {
                voiceNote.setText("Male / Female comes from the pitch of the voice you picked (" + pitch + "). Voices page lists every Arabic voice on this phone.");
            }
            internetLine.setText("M Read has no internet permission. With an offline voice the notification text never leaves your phone.");
        }
    }

    private void refreshAppsCount() {
        int n = prefs.selectedCount();
        appsCount.setText(String.valueOf(n));
        if (appsLoaded) {
            if (n == 0) {
                appsSub.setText("No apps chosen yet. Tap Choose apps and tick WhatsApp, Telegram and the rest.");
            } else {
                List<String> labels = new ArrayList<>();
                for (String pkg : prefs.selected()) {
                    String label = labelOf.get(pkg);
                    if (label != null) labels.add(label);
                }
                Collections.sort(labels, String.CASE_INSENSITIVE_ORDER);
                StringBuilder sb = new StringBuilder();
                int shown = 0;
                for (String label : labels) {
                    if (shown == 3) {
                        sb.append(" and ").append(labels.size() - 3).append(" more");
                        break;
                    }
                    if (shown > 0) sb.append(", ");
                    sb.append(label);
                    shown++;
                }
                if (shown == 0) sb.append(n).append(" apps chosen");
                appsSub.setText(sb.toString());
            }
        } else {
            appsSub.setText(n == 0 ? "No apps chosen yet." : n + " apps chosen");
        }
        appsSelectedLabel.setText(n + " selected");
        appsHeadSub.setText(n == 0 ? "Tick the apps whose notifications get read" : n + " apps will be read out loud");
    }

    private void refreshRecent() {
        recentList.removeAllViews();
        List<String[]> recent = prefs.recent();
        if (recent.isEmpty()) {
            recentEmpty.setVisibility(View.VISIBLE);
            return;
        }
        recentEmpty.setVisibility(View.GONE);
        SimpleDateFormat fmt = new SimpleDateFormat("h:mm a", Locale.US);
        int count = 0;
        for (String[] row : recent) {
            if (count >= 3) break;
            long t = 0;
            try {
                t = Long.parseLong(row[0]);
            } catch (Exception ignored) {
            }
            LinearLayout block = new LinearLayout(this);
            block.setOrientation(LinearLayout.VERTICAL);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            lp.topMargin = dp(10);
            block.setLayoutParams(lp);

            TextView head = new TextView(this);
            head.setText(row[1] + "  ·  " + fmt.format(new Date(t)));
            head.setTextColor(Color.parseColor("#5F5F6B"));
            head.setTextSize(10.5f);
            block.addView(head);

            TextView body = new TextView(this);
            body.setText(row[2]);
            body.setTextColor(Color.parseColor("#C9C9D2"));
            body.setTextSize(12.5f);
            body.setMaxLines(2);
            body.setEllipsize(TextUtils.TruncateAt.END);
            body.setPadding(0, dp(2), 0, 0);
            block.addView(body);

            recentList.addView(block);
            count++;
        }
    }

    private void showPage(final int index) {
        View[] pages = {pageHome, pageApps, pageVoices};
        for (int i = 0; i < pages.length; i++) {
            View p = pages[i];
            if (i == index) {
                if (p.getVisibility() != View.VISIBLE) {
                    p.setVisibility(View.VISIBLE);
                    p.setAlpha(0f);
                    p.setTranslationX(dp(28));
                    p.animate().alpha(1f).translationX(0f).setDuration(220)
                            .setInterpolator(new DecelerateInterpolator()).start();
                }
            } else if (p.getVisibility() == View.VISIBLE) {
                p.setVisibility(View.GONE);
            }
        }
        currentPage = index;
        if (index == 1) {
            refreshAppsCount();
        }
        if (index == 0) {
            refreshAll();
        }
    }

    private void fillVoices() {
        VoiceAdapter va = new VoiceAdapter(this, speech.offlineVoices(), speech.onlineVoices(),
                new VoiceAdapter.OnVoicePick() {
                    @Override
                    public void onPick(Voice voice) {
                        pickVoice(voice);
                    }
                });
        voiceList.setAdapter(va);
    }

    private void pickVoice(final Voice voice) {
        if (voice == null) {
            prefs.setVoiceName("");
            prefs.setNetworkConfirmed(false);
            fillVoices();
            refreshVoice();
            speakSample("أهلاً بيك، ده الصوت الافتراضي.");
            return;
        }
        if (!voice.isNetworkConnectionRequired()) {
            prefs.setVoiceName(voice.getName());
            prefs.setNetworkConfirmed(false);
            fillVoices();
            refreshVoice();
            speakSample("أهلاً بيك، ده الصوت الجديد.");
            return;
        }
        new AlertDialog.Builder(this, R.style.Theme_MRead_Dialog)
                .setTitle("This voice needs the internet")
                .setMessage("To speak, this voice sends the notification text to the speech engine's servers. M Read itself has no internet permission, but the speech engine does.\n\nUse it anyway?")
                .setPositiveButton("Use it anyway", new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        prefs.setVoiceName(voice.getName());
                        prefs.setNetworkConfirmed(true);
                        fillVoices();
                        refreshVoice();
                        speakSample("أهلاً بيك، ده الصوت اللي بيحتاج نت.");
                    }
                })
                .setNegativeButton("Keep offline voice", new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        dialog.dismiss();
                        fillVoices();
                        refreshVoice();
                    }
                })
                .show();
    }

    private void loadApps() {
        new Thread(new Runnable() {
            @Override
            public void run() {
                final List<AppInfo> found = new ArrayList<>();
                try {
                    PackageManager pm = getPackageManager();
                    Intent main = new Intent(Intent.ACTION_MAIN, null);
                    main.addCategory(Intent.CATEGORY_LAUNCHER);
                    List<ResolveInfo> resolved = pm.queryIntentActivities(main, 0);
                    Set<String> seen = new HashSet<>();
                    for (ResolveInfo ri : resolved) {
                        if (ri.activityInfo == null || ri.activityInfo.applicationInfo == null) continue;
                        String pkg = ri.activityInfo.applicationInfo.packageName;
                        if (getPackageName().equals(pkg) || seen.contains(pkg)) continue;
                        seen.add(pkg);
                        String label = ri.loadLabel(pm).toString();
                        AppInfo info = new AppInfo(label, pkg);
                        try {
                            info.icon = ri.loadIcon(pm);
                        } catch (Exception ignored) {
                        }
                        found.add(info);
                    }
                    Collections.sort(found, new Comparator<AppInfo>() {
                        @Override
                        public int compare(AppInfo a, AppInfo b) {
                            return a.label.compareToIgnoreCase(b.label);
                        }
                    });
                } catch (Exception ignored) {
                }
                runOnUiThread(new Runnable() {
                    @Override
                    public void run() {
                        allApps.clear();
                        allApps.addAll(found);
                        labelOf.clear();
                        for (AppInfo a : allApps) labelOf.put(a.pkg, a.label);
                        appsLoaded = true;
                        applyFilter(searchBox.getText().toString());
                        refreshAppsCount();
                    }
                });
            }
        }).start();
    }

    private void applyFilter(String query) {
        String q = query == null ? "" : query.trim().toLowerCase(Locale.ENGLISH);
        shownApps.clear();
        for (AppInfo a : allApps) {
            if (q.length() == 0
                    || a.label.toLowerCase(Locale.ENGLISH).contains(q)
                    || a.pkg.toLowerCase(Locale.ENGLISH).contains(q)) {
                shownApps.add(a);
            }
        }
        if (adapter != null) adapter.notifyDataSetChanged();
    }

    private void startPulse() {
        if (pulse != null) return;
        pulse = ObjectAnimator.ofFloat(statusDot, "alpha", 1f, 0.25f);
        pulse.setDuration(900);
        pulse.setRepeatMode(ObjectAnimator.REVERSE);
        pulse.setRepeatCount(ObjectAnimator.INFINITE);
        pulse.start();
    }

    private void stopPulse() {
        if (pulse != null) {
            pulse.cancel();
            pulse = null;
            statusDot.setAlpha(1f);
        }
    }

    private void animateIn() {
        int[] ids = {R.id.cardStatus, R.id.cardMaster, R.id.cardCodes, R.id.cardVoice, R.id.cardApps, R.id.cardRecent};
        for (int i = 0; i < ids.length; i++) {
            final View card = findViewById(ids[i]);
            card.setAlpha(0f);
            card.setTranslationY(dp(16));
            card.animate().alpha(1f).translationY(0f).setStartDelay(60L * i)
                    .setDuration(320).setInterpolator(new DecelerateInterpolator()).start();
        }
    }

    private int dp(float v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }
}
