package com.example.a24rp03303_practical_exam.ui.activity;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.ImageButton;
import android.widget.TextView;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout;

import com.example.a24rp03303_practical_exam.R;
import com.example.a24rp03303_practical_exam.model.PrintJob;
import com.example.a24rp03303_practical_exam.model.User;
import com.example.a24rp03303_practical_exam.network.ApiCallback;
import com.example.a24rp03303_practical_exam.network.ApiClient;
import com.example.a24rp03303_practical_exam.network.SessionManager;
import com.example.a24rp03303_practical_exam.ui.adapter.PrintJobAdapter;
import com.example.a24rp03303_practical_exam.util.JobActionHelper;
import com.google.android.material.chip.ChipGroup;
import com.google.android.material.floatingactionbutton.FloatingActionButton;

public class JobListActivity extends AppCompatActivity implements PrintJobAdapter.OnJobInteractionListener {

    public static final String EXTRA_MODE = "extra_mode";
    public static final String MODE_REQUESTER_ACTIVE = "requester_active";
    public static final String MODE_OPERATOR_ACTIVE = "operator_active";
    public static final String MODE_OPERATOR_CANCELLED = "operator_cancelled";

    private ApiClient apiClient;
    private User currentUser;
    private String mode = MODE_REQUESTER_ACTIVE;
    private String selectedStatusFilter = "";

    private SwipeRefreshLayout swipeJobList;
    private PrintJobAdapter adapter;
    private TextView tvEmptyList;
    private View layoutListError;
    private TextView tvListError;
    private boolean isFetchingJobs = false;

    private final ActivityResultLauncher<Intent> childLauncher = registerForActivityResult(
            new ActivityResultContracts.StartActivityForResult(),
            result -> loadJobs()
    );

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        SessionManager sessionManager = new SessionManager(this);
        currentUser = sessionManager.getUser();
        if (!sessionManager.isLoggedIn() || currentUser == null) {
            finish();
            return;
        }

        setContentView(R.layout.activity_job_list);
        apiClient = new ApiClient(this);

        String extraMode = getIntent().getStringExtra(EXTRA_MODE);
        if (extraMode != null) {
            mode = extraMode;
        } else if (currentUser.isPrintOperator()) {
            mode = MODE_OPERATOR_ACTIVE;
        }

        TextView tvListTitle = findViewById(R.id.tvListTitle);
        ImageButton btnBack = findViewById(R.id.btnBack);
        ImageButton btnRefreshList = findViewById(R.id.btnRefreshList);
        View scrollFilterChips = findViewById(R.id.scrollFilterChips);
        ChipGroup chipGroupStatus = findViewById(R.id.chipGroupStatus);
        FloatingActionButton fabNewJob = findViewById(R.id.fabNewJob);

        swipeJobList = findViewById(R.id.swipeJobList);
        tvEmptyList = findViewById(R.id.tvEmptyList);
        layoutListError = findViewById(R.id.layoutListError);
        tvListError = findViewById(R.id.tvListError);

        if (MODE_OPERATOR_CANCELLED.equals(mode)) {
            tvListTitle.setText("Cancelled Jobs History");
            scrollFilterChips.setVisibility(View.GONE);
            fabNewJob.setVisibility(View.GONE);
        } else if (MODE_OPERATOR_ACTIVE.equals(mode)) {
            tvListTitle.setText("Active Print Queue");
            scrollFilterChips.setVisibility(View.VISIBLE);
            fabNewJob.setVisibility(View.GONE);
        } else {
            tvListTitle.setText("My Print Requests");
            scrollFilterChips.setVisibility(View.VISIBLE);
            fabNewJob.setVisibility(View.VISIBLE);
            fabNewJob.setOnClickListener(v -> childLauncher.launch(new Intent(this, JobFormActivity.class)));
        }

        RecyclerView rvJobList = findViewById(R.id.rvJobList);
        rvJobList.setLayoutManager(new LinearLayoutManager(this));
        adapter = new PrintJobAdapter(currentUser.isPrintOperator(), this);
        rvJobList.setAdapter(adapter);

        chipGroupStatus.setOnCheckedStateChangeListener((group, checkedIds) -> {
            if (checkedIds.isEmpty()) {
                return;
            }
            int id = checkedIds.get(0);
            if (id == R.id.chipPending) {
                selectedStatusFilter = PrintJob.STATUS_PENDING;
            } else if (id == R.id.chipInProgress) {
                selectedStatusFilter = PrintJob.STATUS_IN_PROGRESS;
            } else if (id == R.id.chipReady) {
                selectedStatusFilter = PrintJob.STATUS_READY;
            } else {
                selectedStatusFilter = "";
            }
            loadJobs();
        });

        btnBack.setOnClickListener(v -> finish());
        btnRefreshList.setOnClickListener(v -> loadJobs());
        findViewById(R.id.btnRetryList).setOnClickListener(v -> loadJobs());
        swipeJobList.setOnRefreshListener(this::loadJobs);

        loadJobs();
    }

    private void loadJobs() {
        if (isFetchingJobs) {
            return;
        }
        isFetchingJobs = true;
        swipeJobList.setRefreshing(true);
        layoutListError.setVisibility(View.GONE);

        String viewParam = MODE_OPERATOR_CANCELLED.equals(mode) ? "cancelled" : "active";
        String statusParam = MODE_OPERATOR_CANCELLED.equals(mode) ? "" : selectedStatusFilter;

        apiClient.fetchJobs(viewParam, statusParam, new ApiCallback<ApiClient.JobsResult>() {
            @Override
            public void onSuccess(ApiClient.JobsResult result, String message) {
                isFetchingJobs = false;
                swipeJobList.setRefreshing(false);
                adapter.setJobs(result.jobs);
                if (result.jobs.isEmpty()) {
                    tvEmptyList.setVisibility(View.VISIBLE);
                    tvEmptyList.setText(MODE_OPERATOR_CANCELLED.equals(mode)
                            ? "No cancelled print requests in history."
                            : "No matching print requests found.");
                } else {
                    tvEmptyList.setVisibility(View.GONE);
                }
            }

            @Override
            public void onError(String errorMessage, boolean isConnectionError) {
                isFetchingJobs = false;
                swipeJobList.setRefreshing(false);
                layoutListError.setVisibility(View.VISIBLE);
                tvListError.setText(isConnectionError
                        ? getString(R.string.error_network_unreachable)
                        : errorMessage);
            }
        });
    }

    @Override
    public void onJobClicked(PrintJob job) {
        Intent i = new Intent(this, JobDetailActivity.class);
        i.putExtra(JobDetailActivity.EXTRA_JOB, job);
        childLauncher.launch(i);
    }

    @Override
    public void onViewPdfClicked(PrintJob job) {
        JobActionHelper.openPdfViewer(this, job);
    }

    @Override
    public void onEditJobClicked(PrintJob job) {
        Intent i = new Intent(this, JobFormActivity.class);
        i.putExtra(JobFormActivity.EXTRA_JOB, job);
        childLauncher.launch(i);
    }

    @Override
    public void onCancelJobClicked(PrintJob job) {
        JobActionHelper.confirmAndCancelJob(this, apiClient, job, this::loadJobs);
    }

    @Override
    public void onAdvanceStatusClicked(PrintJob job) {
        JobActionHelper.confirmAndAdvanceStatus(this, apiClient, job, this::loadJobs);
    }
}
