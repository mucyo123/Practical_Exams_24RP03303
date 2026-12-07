package com.example.a24rp03303_practical_exam.model;

import org.json.JSONObject;
import java.io.Serializable;

public class PrintJob implements Serializable {
    public static final String STATUS_PENDING = "pending";
    public static final String STATUS_IN_PROGRESS = "in_progress";
    public static final String STATUS_READY = "ready";

    public static final String MODE_BW = "black_and_white";
    public static final String MODE_COLOUR = "colour";

    private final int requestId;
    private final int requesterId;
    private final String requesterName;
    private final String documentTitle;
    private final int pageCount;
    private final int copies;
    private final String printMode;
    private final String printModeLabel;
    private final String filePath;
    private final String fileName;
    private final String status;
    private final String displayStatus;
    private final boolean cancelled;
    private final String createdAt;
    private final String deletedAt;

    public PrintJob(
            int requestId,
            int requesterId,
            String requesterName,
            String documentTitle,
            int pageCount,
            int copies,
            String printMode,
            String printModeLabel,
            String filePath,
            String fileName,
            String status,
            String displayStatus,
            boolean cancelled,
            String createdAt,
            String deletedAt
    ) {
        this.requestId = requestId;
        this.requesterId = requesterId;
        this.requesterName = requesterName;
        this.documentTitle = documentTitle;
        this.pageCount = pageCount;
        this.copies = copies;
        this.printMode = printMode;
        this.printModeLabel = printModeLabel;
        this.filePath = filePath;
        this.fileName = fileName;
        this.status = status;
        this.displayStatus = displayStatus;
        this.cancelled = cancelled;
        this.createdAt = createdAt;
        this.deletedAt = deletedAt;
    }

    public static PrintJob fromJson(JSONObject obj) {
        String deletedAt = obj.isNull("deleted_at") ? null : obj.optString("deleted_at", null);
        boolean cancelled = obj.optBoolean("is_cancelled", deletedAt != null && !deletedAt.isEmpty());
        String status = obj.optString("status", STATUS_PENDING);
        String mode = obj.optString("print_mode", MODE_BW);

        String fallbackModeLabel = MODE_COLOUR.equals(mode) ? "Colour" : "Black & White";
        String fallbackStatusLabel;
        if (cancelled) {
            fallbackStatusLabel = "Cancelled";
        } else if (STATUS_IN_PROGRESS.equals(status)) {
            fallbackStatusLabel = "In Progress";
        } else if (STATUS_READY.equals(status)) {
            fallbackStatusLabel = "Ready";
        } else {
            fallbackStatusLabel = "Pending";
        }

        return new PrintJob(
                obj.optInt("request_id", 0),
                obj.optInt("requester_id", 0),
                obj.optString("requester_name", ""),
                obj.optString("document_title", ""),
                obj.optInt("page_count", 1),
                obj.optInt("copies", 1),
                mode,
                obj.optString("print_mode_label", fallbackModeLabel),
                obj.optString("file_path", ""),
                obj.optString("file_name", "document.pdf"),
                status,
                obj.optString("display_status", fallbackStatusLabel),
                cancelled,
                obj.optString("created_at", ""),
                deletedAt
        );
    }

    public int getRequestId() {
        return requestId;
    }

    public int getRequesterId() {
        return requesterId;
    }

    public String getRequesterName() {
        return requesterName;
    }

    public String getDocumentTitle() {
        return documentTitle;
    }

    public int getPageCount() {
        return pageCount;
    }

    public int getCopies() {
        return copies;
    }

    public String getPrintMode() {
        return printMode;
    }

    public String getPrintModeLabel() {
        return printModeLabel;
    }

    public String getFilePath() {
        return filePath;
    }

    public String getFileName() {
        return fileName;
    }

    public String getStatus() {
        return status;
    }

    public String getDisplayStatus() {
        return displayStatus;
    }

    public boolean isCancelled() {
        return cancelled;
    }

    public boolean isPending() {
        return !cancelled && STATUS_PENDING.equals(status);
    }

    public boolean isInProgress() {
        return !cancelled && STATUS_IN_PROGRESS.equals(status);
    }

    public boolean isReady() {
        return !cancelled && STATUS_READY.equals(status);
    }

    public String getCreatedAt() {
        return createdAt;
    }

    public String getDeletedAt() {
        return deletedAt;
    }
}
