package com.example.a24rp03303_practical_exam.ui.adapter;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.DiffUtil;
import androidx.recyclerview.widget.RecyclerView;

import com.example.a24rp03303_practical_exam.R;
import com.example.a24rp03303_practical_exam.model.PrintJob;
import com.example.a24rp03303_practical_exam.util.StatusUiHelper;
import com.google.android.material.button.MaterialButton;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

public class PrintJobAdapter extends RecyclerView.Adapter<PrintJobAdapter.JobViewHolder> {

    public interface OnJobInteractionListener {
        void onJobClicked(PrintJob job);
        void onViewPdfClicked(PrintJob job);
        void onEditJobClicked(PrintJob job);
        void onCancelJobClicked(PrintJob job);
        void onAdvanceStatusClicked(PrintJob job);
    }

    private final List<PrintJob> jobs = new ArrayList<>();
    private final boolean isOperator;
    private final OnJobInteractionListener listener;

    public PrintJobAdapter(boolean isOperator, OnJobInteractionListener listener) {
        this.isOperator = isOperator;
        this.listener = listener;
    }

    public void setJobs(List<PrintJob> newJobs) {
        final List<PrintJob> incoming = newJobs != null ? new ArrayList<>(newJobs) : new ArrayList<>();
        final List<PrintJob> oldList = new ArrayList<>(jobs);

        DiffUtil.DiffResult diff = DiffUtil.calculateDiff(new DiffUtil.Callback() {
            @Override
            public int getOldListSize() {
                return oldList.size();
            }

            @Override
            public int getNewListSize() {
                return incoming.size();
            }

            @Override
            public boolean areItemsTheSame(int oldPos, int newPos) {
                return oldList.get(oldPos).getRequestId() == incoming.get(newPos).getRequestId();
            }

            @Override
            public boolean areContentsTheSame(int oldPos, int newPos) {
                PrintJob o = oldList.get(oldPos);
                PrintJob n = incoming.get(newPos);
                return o.getPageCount() == n.getPageCount()
                        && o.getCopies() == n.getCopies()
                        && o.isCancelled() == n.isCancelled()
                        && Objects.equals(o.getDocumentTitle(), n.getDocumentTitle())
                        && Objects.equals(o.getPrintMode(), n.getPrintMode())
                        && Objects.equals(o.getStatus(), n.getStatus())
                        && Objects.equals(o.getFilePath(), n.getFilePath())
                        && Objects.equals(o.getRequesterName(), n.getRequesterName());
            }
        });

        jobs.clear();
        jobs.addAll(incoming);
        diff.dispatchUpdatesTo(this);
    }

    @NonNull
    @Override
    public JobViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_print_job, parent, false);
        return new JobViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull JobViewHolder holder, int position) {
        PrintJob job = jobs.get(position);
        holder.bind(job, isOperator, listener);
    }

    @Override
    public int getItemCount() {
        return jobs.size();
    }

    static class JobViewHolder extends RecyclerView.ViewHolder {
        private final TextView tvJobTitle;
        private final TextView tvJobStatusBadge;
        private final TextView tvRequesterMeta;
        private final TextView tvJobSpecs;
        private final TextView tvJobFileAndDate;
        private final MaterialButton btnViewPdf;
        private final MaterialButton btnEditJob;
        private final MaterialButton btnCancelJob;
        private final MaterialButton btnAdvanceStatus;

        JobViewHolder(@NonNull View itemView) {
            super(itemView);
            tvJobTitle = itemView.findViewById(R.id.tvJobTitle);
            tvJobStatusBadge = itemView.findViewById(R.id.tvJobStatusBadge);
            tvRequesterMeta = itemView.findViewById(R.id.tvRequesterMeta);
            tvJobSpecs = itemView.findViewById(R.id.tvJobSpecs);
            tvJobFileAndDate = itemView.findViewById(R.id.tvJobFileAndDate);
            btnViewPdf = itemView.findViewById(R.id.btnViewPdf);
            btnEditJob = itemView.findViewById(R.id.btnEditJob);
            btnCancelJob = itemView.findViewById(R.id.btnCancelJob);
            btnAdvanceStatus = itemView.findViewById(R.id.btnAdvanceStatus);
        }

        void bind(PrintJob job, boolean isOperator, OnJobInteractionListener listener) {
            tvJobTitle.setText(job.getDocumentTitle());
            StatusUiHelper.bindStatusBadge(tvJobStatusBadge, job);

            if (isOperator && !job.getRequesterName().isEmpty()) {
                tvRequesterMeta.setVisibility(View.VISIBLE);
                tvRequesterMeta.setText("Requester: " + job.getRequesterName());
            } else {
                tvRequesterMeta.setVisibility(View.GONE);
            }

            String specs = "#" + job.getRequestId()
                    + "  •  " + job.getPageCount() + (job.getPageCount() == 1 ? " page" : " pages")
                    + "  •  " + job.getCopies() + (job.getCopies() == 1 ? " copy" : " copies")
                    + "  •  " + job.getPrintModeLabel();
            tvJobSpecs.setText(specs);

            String dateInfo = job.isCancelled() && job.getDeletedAt() != null
                    ? "Cancelled: " + job.getDeletedAt()
                    : job.getCreatedAt();
            tvJobFileAndDate.setText(job.getFileName() + "  •  " + dateInfo);

            itemView.setOnClickListener(v -> listener.onJobClicked(job));
            btnViewPdf.setOnClickListener(v -> listener.onViewPdfClicked(job));

            if (!isOperator) {
                btnAdvanceStatus.setVisibility(View.GONE);
                if (job.isPending()) {
                    btnEditJob.setVisibility(View.VISIBLE);
                    btnCancelJob.setVisibility(View.VISIBLE);
                    btnEditJob.setOnClickListener(v -> listener.onEditJobClicked(job));
                    btnCancelJob.setOnClickListener(v -> listener.onCancelJobClicked(job));
                } else {
                    btnEditJob.setVisibility(View.GONE);
                    btnCancelJob.setVisibility(View.GONE);
                }
            } else {
                btnEditJob.setVisibility(View.GONE);
                btnCancelJob.setVisibility(View.GONE);
                if (job.isPending()) {
                    btnAdvanceStatus.setVisibility(View.VISIBLE);
                    btnAdvanceStatus.setText("Start Printing");
                    btnAdvanceStatus.setOnClickListener(v -> listener.onAdvanceStatusClicked(job));
                } else if (job.isInProgress()) {
                    btnAdvanceStatus.setVisibility(View.VISIBLE);
                    btnAdvanceStatus.setText("Mark Ready");
                    btnAdvanceStatus.setOnClickListener(v -> listener.onAdvanceStatusClicked(job));
                } else {
                    btnAdvanceStatus.setVisibility(View.GONE);
                }
            }
        }
    }
}
