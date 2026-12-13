package com.md.mread;

import android.content.Context;
import android.speech.tts.Voice;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;

/** Offline Arabic voices first, then any voice that needs the internet, clearly separated. */
public class VoiceAdapter extends BaseAdapter {

    public interface OnVoicePick {
        void onPick(Voice voice);
    }

    private static final int TYPE_HEADER = 0;
    private static final int TYPE_VOICE = 1;

    private final Context ctx;
    private final List<Object> rows = new ArrayList<>();
    private final Prefs prefs;
    private final OnVoicePick onPick;

    public VoiceAdapter(Context c, List<Voice> offline, List<Voice> online, OnVoicePick onPick) {
        this.ctx = c;
        this.prefs = Prefs.get(c);
        this.onPick = onPick;
        rows.add("default");
        for (Voice v : offline) rows.add(v);
        if (!online.isEmpty()) {
            rows.add("ONLINE_HEADER");
            for (Voice v : online) rows.add(v);
        }
    }

    @Override
    public int getCount() {
        return rows.size();
    }

    @Override
    public Object getItem(int position) {
        return rows.get(position);
    }

    @Override
    public long getItemId(int position) {
        return position;
    }

    @Override
    public int getViewTypeCount() {
        return 2;
    }

    @Override
    public int getItemViewType(int position) {
        return rows.get(position) instanceof Voice ? TYPE_VOICE : TYPE_HEADER;
    }

    @Override
    public boolean isEnabled(int position) {
        return rows.get(position) instanceof Voice || "default".equals(rows.get(position));
    }

    @Override
    public View getView(int position, View convertView, ViewGroup parent) {
        Object row = rows.get(position);
        if (row instanceof Voice) {
            View v = convertView;
            if (v == null || v.findViewById(R.id.voiceName) == null) {
                v = LayoutInflater.from(ctx).inflate(R.layout.item_voice, parent, false);
            }
            final Voice voice = (Voice) row;
            TextView name = (TextView) v.findViewById(R.id.voiceName);
            TextView meta = (TextView) v.findViewById(R.id.voiceMeta);
            View radio = v.findViewById(R.id.voiceRadio);

            boolean online = voice.isNetworkConnectionRequired();
            name.setText(SpeechEngine.describeShort(voice));
            meta.setText(SpeechEngine.describeMeta(voice));
            name.setTextColor(online ? 0xFFB9B9C4 : 0xFFFFFFFF);

            String chosen = prefs.voiceName();
            boolean selected = online
                    ? voice.getName().equals(chosen) && prefs.networkConfirmed()
                    : voice.getName().equals(chosen);
            radio.setBackgroundResource(selected ? R.drawable.ic_radio_on : R.drawable.ic_radio_off);

            v.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View view) {
                    if (onPick != null) onPick.onPick(voice);
                }
            });
            return v;
        }

        View header = LayoutInflater.from(ctx).inflate(R.layout.item_voice_header, parent, false);
        TextView title = (TextView) header.findViewById(R.id.headerText);
        TextView sub = (TextView) header.findViewById(R.id.headerSub);
        if ("ONLINE_HEADER".equals(row)) {
            title.setText("Needs internet");
            title.setTextColor(0xFFFF4B55);
            sub.setText("These voices send the notification text to the speech engine's servers to speak it. Off by default.");
            sub.setVisibility(View.VISIBLE);
            header.setOnClickListener(null);
        } else {
            title.setText("Phone default (Arabic)");
            title.setTextColor(0xFFFFFFFF);
            sub.setText("Uses the offline Arabic voice your phone is set to");
            sub.setVisibility(View.VISIBLE);
            View radio = header.findViewById(R.id.headerRadio);
            radio.setVisibility(View.VISIBLE);
            boolean selected = prefs.voiceName().length() == 0;
            radio.setBackgroundResource(selected ? R.drawable.ic_radio_on : R.drawable.ic_radio_off);
            header.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View view) {
                    if (onPick != null) onPick.onPick(null);
                }
            });
        }
        return header;
    }
}
