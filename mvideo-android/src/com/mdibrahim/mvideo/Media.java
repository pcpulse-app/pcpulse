package com.mdibrahim.mvideo;

import java.util.ArrayList;
import java.util.List;

/** What a link resolved to: a title, and the qualities you can download. */
class Media {
    String link = "";           // the link the user pasted, kept so a failed stream can be re-resolved
    String site = "";
    String title = "";
    String author = "";
    long durationSec = 0;
    final List<Option> options = new ArrayList<>();

    static class Option {
        String label = "";          // "1080p", "HD", "720p"
        String note = "";           // "MP4 · ~42 MB"
        String videoUrl;
        String audioUrl;            // set when the site serves video and audio separately
        String container = "mp4";
        int height = 0;
        String agent;               // the user agent the site's own page was fetched with
        String referer;
    }

    void add(String label, String note, String videoUrl, String audioUrl, int height) {
        Option o = new Option();
        o.label = label;
        o.note = note;
        o.videoUrl = videoUrl;
        o.audioUrl = audioUrl;
        o.height = height;
        options.add(o);
    }
}
