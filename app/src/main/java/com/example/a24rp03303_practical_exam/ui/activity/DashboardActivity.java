package com.example.a24rp03303_practical_exam.ui.activity;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.ImageButton;
import android.widget.TextView;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout;

import com.example.a24rp03303_practical_exam.R;
import com.example.a24rp03303_practical_exam.model.JobSummary;
import com.example.a24rp03303_practical_exam.model.PrintJob;
import com.example.a24rp03303_practical_exam.model.User;
import com.example.a24rp03303_practical_exam.network.ApiCallback;
import com.example.a24rp03303_practical_exam.network.ApiClient;
import com.example.a24rp03303_practical_exam.network.SessionManager;
import com.example.a24rp03303_practical_exam.ui.adapter.PrintJobAdapter;
import com.example.a24rp03303_practical_exam.util.JobActionHelper;
import com.google.android.material.button.MaterialButton;

import java.util.List;

public class DashboardActivity extends AppCompatActivity implements PrintJobAdapter.OnJobInteractionListener {

    private SessionManager sessionManager;
    private ApiClient apiClient;
    private User currentUser;

    private SwipeRefreshLayout swipeDashboard;
    private TextView tvWelcomeName;
    private TextView tvRoleBadge;
    private TextView tvUsernameSub;
    private TextView tvCountPending;
    private TextView tvCountInProgress;
    private TextView tvCountReady;
    private TextView tvCancelledBadge;
    private TextView tvDashboardEmpty;
    private View layoutDashboardError;
    private TextView tvDashboardError;
    private PrintJobAdapter recentAdapter;
    private boolean isFetchingDashboard = false;

    private final ActivityResultLauncher<Intent> refreshResultLauncher = registerForActivityResult(
            new ActivityResultContracts.StartActivityForResult(),
            result -> { /* onResume refreshes dashboard data cleanly once */ }
    );

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        sessionManager = new SessionManager(this);
        currentUser = sessionManager.getUser();
        if (!sessionManager.isLoggedIn() || currentUser == null) {
            redirectToLogin();
            return;
        }

        setContentView(R.layout.activity_dashboard);
        apiClient = new ApiClient(this);

        swipeDashboard = findViewById(R.id.swipeDashboard);
        tvWelcomeName = findViewById(R.id.tvWelcomeName);
        tvRoleBadge = findViewById(R.id.tvRoleBadge);
        tvUsernameSub = findViewById(R.id.tvUsernameSub);
        tvCountPending = findViewById(R.id.tvCountPending);
        tvCountInProgress = findViewById(R.id.tvCountInProgress);
        tvCountReady = findViewById(R.id.tvCountReady);
        tvCancelledBadge = findViewById(R.id.tvCancelledBadge);
        tvDashboardEmpty = findViewById(R.id.tvDashboardEmpty);
        layoutDashboardError = findViewById(R.id.layoutDashboardError);
        tvDashboardError = findViewById(R.id.tvDashboardError);

        ImageButton btnRefreshDashboard = findViewById(R.id.btnRefreshDashboard);
        ImageButton btnLogout = findViewById(R.id.btnLogout);
        MaterialButton btnRetryDashboard = findViewById(R.id.btnRetryDashboard);

        tvWelcomeName.setText("Hello, " + currentUser.getFullName());
        tvRoleBadge.setText(currentUser.getRoleDisplayName());
        tvUsernameSub.setText("@" + currentUser.getUsername());
        TextView tvAvatarInitials = findViewById(R.id.tvAvatarInitials);
        if (tvAvatarInitials != null) {
            tvAvatarInitials.setText(extractInitials(currentUser.getFullName()));
        }

        configureRoleNavigation();

        RecyclerView rvRecentJobs = findViewById(R.id.rvRecentJobs);
        rvRecentJobs.setLayoutManager(new LinearLayoutManager(this));
        recentAdapter = new PrintJobAdapter(currentUser.isPrintOperator(), this);
        rvRecentJobs.setAdapter(recentAdapter);

        swipeDashboard.setOnRefreshListener(this::loadDashboardData);
        btnRefreshDashboard.setOnClickListener(v -> loadDashboardData());
        btnRetryDashboard.setOnClickListener(v -> loadDashboardData());
        btnLogout.setOnClickListener(v -> confirmLogout());
        findViewById(R.id.cardChangePassword).setOnClickListener(v ->
                startActivity(new Intent(this, ChangePasswordActivity.class)));
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (sessionManager.isLoggedIn()) {
            loadDashboardData();
        }
    }

    private void configureRoleNavigation() {
        View requesterSection = findViewById(R.id.sectionRequesterActions);
        View operatorSection = findViewById(R.id.sectionOperatorActions);
        TextView tvRecentHeader = findViewById(R.id.tvRecentHeader);

        if (currentUser.isPrintOperator()) {
            requesterSection.setVisibility(View.GONE);
            operatorSection.setVisibility(View.VISIBLE);
            tvRecentHeader.setText("Recent Active Print Queue");

            findViewById(R.id.cardOperatorQueue).setOnClickListener(v -> {
                Intent i = new Intent(this, JobListActivity.class);
                i.putExtra(JobListActivity.EXTRA_MODE, JobListActivity.MODE_OPERATOR_ACTIVE);
                refreshResultLauncher.launch(i);
            });

            findViewById(R.id.cardCancelledHistory).setOnClickListener(v -> {
                Intent i = new Intent(this, JobListActivity.class);
                i.putExtra(JobListActivity.EXTRA_MODE, JobListActivity.MODE_OPERATOR_CANCELLED);
                refreshResultLauncher.launch(i);
            });

            findViewById(R.id.cardRegisterRequester).setOnClickListener(v -> {
                Intent i = new Intent(this, RegisterRequesterActivity.class);
                refreshResultLauncher.launch(i);
            });
        } else {
            requesterSection.setVisibility(View.VISIBLE);
            operatorSection.setVisibility(View.GONE);
            tvRecentHeader.setText("My Recent Print Requests");

            findViewById(R.id.cardSubmitJob).setOnClickListener(v -> {
                Intent i = new Intent(this, JobFormActivity.class);
                refreshResultLauncher.launch(i);
            });

            findViewById(R.id.cardMyJobs).setOnClickListener(v -> {
                Intent i = new Intent(this, JobListActivity.class);
                i.putExtra(JobListActivity.EXTRA_MODE, JobListActivity.MODE_REQUESTER_ACTIVE);
                refreshResultLauncher.launch(i);
            });
        }
    }

    private String extractInitials(String fullName) {
        if (fullName == null || fullName.trim().isEmpty()) {
            return "CP";
        }
        String[] parts = fullName.trim().split("\\s+");
        if (parts.length == 1) {
            return parts[0].substring(0, Math.min(2, parts[0].length())).toUpperCase();
        }
        return ("" + parts[0].charAt(0) + parts[parts.length - 1].charAt(0)).toUpperCase();
    }

    private void loadDashboardData() {
        if (isFetchingDashboard) {
            return;
        }
        isFetchingDashboard = true;
        swipeDashboard.setRefreshing(true);
        layoutDashboardError.setVisibility(View.GONE);

        apiClient.fetchJobs("active", "", new ApiCallback<ApiClient.JobsResult>() {
            @Override
            public void onSuccess(ApiClient.JobsResult result, String message) {
                isFetchingDashboard = false;
                swipeDashboard.setRefreshing(false);
                JobSummary summary = result.summary;
                tvCountPending.setText(String.valueOf(summary.getPending()));
                tvCountInProgress.setText(String.valueOf(summary.getInProgress()));
                tvCountReady.setText(String.valueOf(summary.getReady()));
                if (tvCancelledBadge != null) {
                    tvCancelledBadge.setText(String.valueOf(summary.getCancelled()));
                }

                List<PrintJob> preview = result.jobs.size() > 5
                        ? result.jobs.subList(0, 5)
                        : result.jobs;
                recentAdapter.setJobs(preview);
                tvDashboardEmpty.setVisibility(preview.isEmpty() ? View.VISIBLE : View.GONE);
            }

            @Override
            public void onError(String errorMessage, boolean isConnectionError) {
                isFetchingDashboard = false;
                swipeDashboard.setRefreshing(false);
                layoutDashboardError.setVisibility(View.VISIBLE);
                tvDashboardError.setText(isConnectionError
                        ? getString(R.string.error_network_unreachable)
                        : errorMessage);
            }
        });
    }

    private void confirmLogout() {
        new AlertDialog.Builder(this)
                .setTitle("Sign Out")
                .setMessage("Are you sure you want to sign out of " + currentUser.getFullName() + "?")
                .setNegativeButton("Stay", null)
                .setPositiveButton("Sign Out", (dialog, which) -> {
                    sessionManager.clearSession();
                    redirectToLogin();
                })
                .show();
    }

    private void redirectToLogin() {
        Intent intent = new Intent(this, LoginActivity.class);
        intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(intent);
        finish();
    }

    @Override
    public void onJobClicked(PrintJob job) {
        Intent i = new Intent(this, JobDetailActivity.class);
        i.putExtra(JobDetailActivity.EXTRA_JOB, job);
        refreshResultLauncher.launch(i);
    }

    @Override
    public void onViewPdfClicked(PrintJob job) {
        JobActionHelper.openPdfViewer(this, job);
    }

    @Override
    public void onEditJobClicked(PrintJob job) {
        Intent i = new Intent(this, JobFormActivity.class);
        i.putExtra(JobFormActivity.EXTRA_JOB, job);
        refreshResultLauncher.launch(i);
    }

    @Override
    public void onCancelJobClicked(PrintJob job) {
        JobActionHelper.confirmAndCancelJob(this, apiClient, job, this::loadDashboardData);
    }

    @Override
    public void onAdvanceStatusClicked(PrintJob job) {
        JobActionHelper.confirmAndAdvanceStatus(this, apiClient, job, this::loadDashboardData);
    }
}
