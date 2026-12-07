package com.example.a24rp03303_practical_exam.util;

import android.content.Context;
import android.content.Intent;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;

import com.example.a24rp03303_practical_exam.model.PrintJob;
import com.example.a24rp03303_practical_exam.network.ApiCallback;
import com.example.a24rp03303_practical_exam.network.ApiClient;
import com.example.a24rp03303_practical_exam.ui.activity.PdfViewerActivity;

public final class JobActionHelper {
    private JobActionHelper() {
    }

    public static void openPdfViewer(Context context, PrintJob job) {
        Intent intent = new Intent(context, PdfViewerActivity.class);
        intent.putExtra(PdfViewerActivity.EXTRA_REQUEST_ID, job.getRequestId());
        intent.putExtra(PdfViewerActivity.EXTRA_DOC_TITLE, job.getDocumentTitle());
        intent.putExtra(PdfViewerActivity.EXTRA_PRINT_MODE, job.getPrintMode());
        intent.putExtra(PdfViewerActivity.EXTRA_PRINT_MODE_LABEL, job.getPrintModeLabel());
        intent.putExtra(PdfViewerActivity.EXTRA_FILE_NAME, job.getFileName());
        context.startActivity(intent);
    }

    public static void confirmAndCancelJob(
            Context context,
            ApiClient apiClient,
            PrintJob job,
            Runnable onSuccessRefresh
    ) {
        new AlertDialog.Builder(context)
                .setTitle("Cancel Print Request?")
                .setMessage("Cancel \"" + job.getDocumentTitle() + "\" (Request #" + job.getRequestId()
                        + ")?\n\nThe job will be excluded from active lists and archived as Cancelled in history.")
                .setNegativeButton("Keep Job", null)
                .setPositiveButton("Cancel Job", (dialog, which) -> {
                    apiClient.cancelJob(job.getRequestId(), new ApiCallback<PrintJob>() {
                        @Override
                        public void onSuccess(PrintJob result, String message) {
                            Toast.makeText(context, message, Toast.LENGTH_LONG).show();
                            if (onSuccessRefresh != null) {
                                onSuccessRefresh.run();
                            }
                        }

                        @Override
                        public void onError(String errorMessage, boolean isConnectionError) {
                            showErrorDialog(context, errorMessage);
                        }
                    });
                })
                .show();
    }

    public static void confirmAndAdvanceStatus(
            Context context,
            ApiClient apiClient,
            PrintJob job,
            Runnable onSuccessRefresh
    ) {
        final String targetStatus;
        final String label;
        if (job.isPending()) {
            targetStatus = PrintJob.STATUS_IN_PROGRESS;
            label = "In Progress";
        } else if (job.isInProgress()) {
            targetStatus = PrintJob.STATUS_READY;
            label = "Ready";
        } else {
            return;
        }

        new AlertDialog.Builder(context)
                .setTitle("Update Job Status")
                .setMessage("Move \"" + job.getDocumentTitle() + "\" (#" + job.getRequestId()
                        + ") from " + job.getDisplayStatus() + " to " + label + "?")
                .setNegativeButton("Not Yet", null)
                .setPositiveButton("Mark " + label, (dialog, which) -> {
                    apiClient.updateJobStatus(job.getRequestId(), targetStatus, new ApiCallback<PrintJob>() {
                        @Override
                        public void onSuccess(PrintJob result, String message) {
                            Toast.makeText(context, message, Toast.LENGTH_LONG).show();
                            if (onSuccessRefresh != null) {
                                onSuccessRefresh.run();
                            }
                        }

                        @Override
                        public void onError(String errorMessage, boolean isConnectionError) {
                            showErrorDialog(context, errorMessage);
                        }
                    });
                })
                .show();
    }

    public static void showErrorDialog(Context context, String message) {
        new AlertDialog.Builder(context)
                .setTitle("Action Failed")
                .setMessage(message)
                .setPositiveButton("OK", null)
                .show();
    }
}
