package com.example.a24rp03303_practical_exam.ui.activity;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.TextView;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;

import com.example.a24rp03303_practical_exam.R;
import com.example.a24rp03303_practical_exam.model.PrintJob;
import com.example.a24rp03303_practical_exam.model.User;
import com.example.a24rp03303_practical_exam.network.ApiClient;
import com.example.a24rp03303_practical_exam.network.SessionManager;
import com.example.a24rp03303_practical_exam.util.JobActionHelper;
import com.example.a24rp03303_practical_exam.util.StatusUiHelper;
import com.google.android.material.button.MaterialButton;

public class JobDetailActivity extends AppCompatActivity {

    public static final String EXTRA_JOB = "extra_job";

    private ApiClient apiClient;
    private User currentUser;
    private PrintJob job;

    private final ActivityResultLauncher<Intent> editLauncher = registerForActivityResult(
            new ActivityResultContracts.StartActivityForResult(),
            result -> {
                if (result.getResultCode() == RESULT_OK) {
                    setResult(RESULT_OK);
                    finish();
                }
            }
    );

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        SessionManager sessionManager = new SessionManager(this);
        currentUser = sessionManager.getUser();
        job = (PrintJob) getIntent().getSerializableExtra(EXTRA_JOB);

        if (currentUser == null || job == null) {
            finish();
            return;
        }

        setContentView(R.layout.activity_job_detail);
        apiClient = new ApiClient(this);

        findViewById(R.id.btnBackDetail).setOnClickListener(v -> finish());

        TextView tvDetailId = findViewById(R.id.tvDetailId);
        TextView tvDetailStatusBadge = findViewById(R.id.tvDetailStatusBadge);
        TextView tvDetailTitle = findViewById(R.id.tvDetailTitle);
        TextView tvStepPending = findViewById(R.id.tvStepPending);
        TextView tvStepInProgress = findViewById(R.id.tvStepInProgress);
        TextView tvStepReady = findViewById(R.id.tvStepReady);
        View layoutStatusTimeline = findViewById(R.id.layoutStatusTimeline);
        TextView tvCancelledNotice = findViewById(R.id.tvCancelledNotice);

        TextView tvDetailRequester = findViewById(R.id.tvDetailRequester);
        TextView tvDetailPagesCopies = findViewById(R.id.tvDetailPagesCopies);
        TextView tvDetailPrintMode = findViewById(R.id.tvDetailPrintMode);
        TextView tvDetailPdfPath = findViewById(R.id.tvDetailPdfPath);
        TextView tvDetailCreatedAt = findViewById(R.id.tvDetailCreatedAt);

        MaterialButton btnDetailOpenPdf = findViewById(R.id.btnDetailOpenPdf);
        MaterialButton btnDetailAdvanceStatus = findViewById(R.id.btnDetailAdvanceStatus);
        MaterialButton btnDetailEdit = findViewById(R.id.btnDetailEdit);
        MaterialButton btnDetailCancel = findViewById(R.id.btnDetailCancel);

        tvDetailId.setText("Request #" + job.getRequestId());
        tvDetailTitle.setText(job.getDocumentTitle());
        StatusUiHelper.bindStatusBadge(tvDetailStatusBadge, job);

        if (job.isCancelled()) {
            layoutStatusTimeline.setVisibility(View.GONE);
            tvCancelledNotice.setVisibility(View.VISIBLE);
            tvCancelledNotice.setText("Cancelled on " + (job.getDeletedAt() != null ? job.getDeletedAt() : "-")
                    + ". Record and uploaded PDF remain archived.");
        } else {
            layoutStatusTimeline.setVisibility(View.VISIBLE);
            tvCancelledNotice.setVisibility(View.GONE);
            highlightStep(tvStepPending, true);
            highlightStep(tvStepInProgress, job.isInProgress() || job.isReady());
            highlightStep(tvStepReady, job.isReady());
        }

        String requesterLabel = job.getRequesterName().isEmpty()
                ? currentUser.getFullName()
                : job.getRequesterName();
        tvDetailRequester.setText("Requester: " + requesterLabel);
        tvDetailPagesCopies.setText("Pages: " + job.getPageCount() + "   |   Copies: " + job.getCopies());
        tvDetailPrintMode.setText("Print Mode: " + job.getPrintModeLabel());
        tvDetailPdfPath.setText("PDF File: " + job.getFileName());
        tvDetailCreatedAt.setText("Submitted: " + job.getCreatedAt());

        btnDetailOpenPdf.setOnClickListener(v -> JobActionHelper.openPdfViewer(this, job));

        if (currentUser.isPrintOperator()) {
            btnDetailEdit.setVisibility(View.GONE);
            btnDetailCancel.setVisibility(View.GONE);

            if (job.isPending()) {
                btnDetailAdvanceStatus.setVisibility(View.VISIBLE);
                btnDetailAdvanceStatus.setText("Move to In Progress");
                btnDetailAdvanceStatus.setOnClickListener(v ->
                        JobActionHelper.confirmAndAdvanceStatus(this, apiClient, job, () -> {
                            setResult(RESULT_OK);
                            finish();
                        })
                );
            } else if (job.isInProgress()) {
                btnDetailAdvanceStatus.setVisibility(View.VISIBLE);
                btnDetailAdvanceStatus.setText("Mark as Ready");
                btnDetailAdvanceStatus.setOnClickListener(v ->
                        JobActionHelper.confirmAndAdvanceStatus(this, apiClient, job, () -> {
                            setResult(RESULT_OK);
                            finish();
                        })
                );
            } else {
                btnDetailAdvanceStatus.setVisibility(View.GONE);
            }
        } else {
            btnDetailAdvanceStatus.setVisibility(View.GONE);
            if (job.isPending()) {
                btnDetailEdit.setVisibility(View.VISIBLE);
                btnDetailCancel.setVisibility(View.VISIBLE);

                btnDetailEdit.setOnClickListener(v -> {
                    Intent i = new Intent(this, JobFormActivity.class);
                    i.putExtra(JobFormActivity.EXTRA_JOB, job);
                    editLauncher.launch(i);
                });

                btnDetailCancel.setOnClickListener(v ->
                        JobActionHelper.confirmAndCancelJob(this, apiClient, job, () -> {
                            setResult(RESULT_OK);
                            finish();
                        })
                );
            } else {
                btnDetailEdit.setVisibility(View.GONE);
                btnDetailCancel.setVisibility(View.GONE);
            }
        }
    }

    private void highlightStep(TextView tv, boolean active) {
        tv.setTextColor(ContextCompat.getColor(
                this,
                active ? R.color.accent_teal : R.color.text_muted
        ));
    }
}
