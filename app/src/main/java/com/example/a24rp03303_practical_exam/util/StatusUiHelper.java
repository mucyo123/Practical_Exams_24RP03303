package com.example.a24rp03303_practical_exam.util;

import android.content.Context;
import android.widget.TextView;

import androidx.core.content.ContextCompat;

import com.example.a24rp03303_practical_exam.R;
import com.example.a24rp03303_practical_exam.model.PrintJob;

public final class StatusUiHelper {
    private StatusUiHelper() {
    }

    public static void bindStatusBadge(TextView badge, PrintJob job) {
        Context ctx = badge.getContext();
        badge.setText(job.getDisplayStatus());

        if (job.isCancelled()) {
            badge.setBackgroundResource(R.drawable.bg_badge_cancelled);
            badge.setTextColor(ContextCompat.getColor(ctx, R.color.status_cancelled_fg));
        } else if (job.isInProgress()) {
            badge.setBackgroundResource(R.drawable.bg_badge_in_progress);
            badge.setTextColor(ContextCompat.getColor(ctx, R.color.status_progress_fg));
        } else if (job.isReady()) {
            badge.setBackgroundResource(R.drawable.bg_badge_ready);
            badge.setTextColor(ContextCompat.getColor(ctx, R.color.status_ready_fg));
        } else {
            badge.setBackgroundResource(R.drawable.bg_badge_pending);
            badge.setTextColor(ContextCompat.getColor(ctx, R.color.status_pending_fg));
        }
    }
}
