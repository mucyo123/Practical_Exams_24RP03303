package com.example.a24rp03303_practical_exam.model;

import org.json.JSONObject;

public class JobSummary {
    private final int pending;
    private final int inProgress;
    private final int ready;
    private final int cancelled;
    private final int totalActive;

    public JobSummary(int pending, int inProgress, int ready, int cancelled, int totalActive) {
        this.pending = pending;
        this.inProgress = inProgress;
        this.ready = ready;
        this.cancelled = cancelled;
        this.totalActive = totalActive;
    }

    public static JobSummary fromJson(JSONObject obj) {
        if (obj == null) {
            return new JobSummary(0, 0, 0, 0, 0);
        }
        return new JobSummary(
                obj.optInt("pending", 0),
                obj.optInt("in_progress", 0),
                obj.optInt("ready", 0),
                obj.optInt("cancelled", 0),
                obj.optInt("total_active", 0)
        );
    }

    public int getPending() {
        return pending;
    }

    public int getInProgress() {
        return inProgress;
    }

    public int getReady() {
        return ready;
    }

    public int getCancelled() {
        return cancelled;
    }

    public int getTotalActive() {
        return totalActive;
    }
}
