package com.mdibrahim.mvidsmall;

/*
 * Works out what bitrate the video track needs to land at a target file size.
 * Pure arithmetic, so it is unit-tested off-device.
 */
public final class RatePlan {

    public static final int MIN_VIDEO_BPS = 150_000;
    public static final int MAX_VIDEO_BPS = 20_000_000;

    public static final class Plan {
        public boolean copyOnly;      // already small enough
        public int videoBitrate;      // bits per second for the video track
        public int audioBitrate;      // bits per second kept for audio
        public long estimatedBytes;   // what the result should weigh
        public String note;           // why the plan came out this way
    }

    public static Plan plan(long durationMs, long sourceBytes, long targetBytes, int audioBitrate, long sourceVideoBitrate) {
        Plan p = new Plan();
        if (durationMs <= 0 || targetBytes <= 0) {
            p.copyOnly = true;
            p.note = "nothing to compute";
            p.estimatedBytes = sourceBytes;
            return p;
        }
        if (sourceBytes > 0 && sourceBytes <= targetBytes) {
            p.copyOnly = true;
            p.note = "already under the target";
            p.estimatedBytes = sourceBytes;
            return p;
        }
        double seconds = durationMs / 1000.0;
        double totalBits = targetBytes * 8.0;
        // leave a little room for the container overhead
        double usable = totalBits * 0.94;
        int audio = Math.max(0, audioBitrate);
        long video = Math.round(usable / seconds) - audio;

        if (video < MIN_VIDEO_BPS) {
            video = MIN_VIDEO_BPS;
            p.note = "target is very tight; video is at the floor bitrate";
        } else if (video > MAX_VIDEO_BPS) {
            video = MAX_VIDEO_BPS;
            p.note = "target is generous; capped at the ceiling bitrate";
        } else {
            p.note = "bitrate chosen to hit the target";
        }
        if (sourceVideoBitrate > 0 && video > sourceVideoBitrate) {
            video = sourceVideoBitrate;
            p.note = "source already uses less than the target allows";
        }
        p.videoBitrate = (int) video;
        p.audioBitrate = audio;
        p.estimatedBytes = (long) (((video + audio) / 8.0) * seconds);
        return p;
    }
}
