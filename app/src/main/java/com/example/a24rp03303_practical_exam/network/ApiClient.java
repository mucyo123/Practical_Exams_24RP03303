package com.example.a24rp03303_practical_exam.network;

import android.content.ContentResolver;
import android.content.Context;
import android.content.res.AssetFileDescriptor;
import android.database.Cursor;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;
import android.provider.OpenableColumns;

import com.example.a24rp03303_practical_exam.model.JobSummary;
import com.example.a24rp03303_practical_exam.model.PrintJob;
import com.example.a24rp03303_practical_exam.model.User;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class ApiClient {
    static {
        System.setProperty("http.keepAlive", "true");
        System.setProperty("http.maxConnections", "6");
    }

    private static final int CONNECT_TIMEOUT_MS = 8000;
    private static final int READ_TIMEOUT_MS = 15000;
    private static final int UPLOAD_BUFFER_BYTES = 32768;

    private final Context appContext;
    private final SessionManager sessionManager;
    private final ExecutorService executor = Executors.newFixedThreadPool(4);
    private final Handler mainHandler = new Handler(Looper.getMainLooper());

    public static class JobsResult {
        public final List<PrintJob> jobs;
        public final JobSummary summary;

        public JobsResult(List<PrintJob> jobs, JobSummary summary) {
            this.jobs = jobs;
            this.summary = summary;
        }
    }

    public ApiClient(Context context) {
        this.appContext = context.getApplicationContext();
        this.sessionManager = new SessionManager(this.appContext);
    }

    public void checkHealth(ApiCallback<Boolean> callback) {
        executeJsonRequest("GET", "/health.php", null, false, (json, msg) -> {
            postSuccess(callback, true, msg);
        }, callback);
    }

    public void login(String username, String password, ApiCallback<User> callback) {
        try {
            JSONObject body = new JSONObject();
            body.put("username", username);
            body.put("password", password);
            executeJsonRequest("POST", "/login.php", body, false, (data, msg) -> {
                String token = data.optString("token", "");
                JSONObject userJson = data.optJSONObject("user");
                if (token.isEmpty() || userJson == null) {
                    postError(callback, "Invalid server login response.", false);
                    return;
                }
                User user = User.fromJson(userJson);
                sessionManager.saveSession(token, user);
                postSuccess(callback, user, msg);
            }, callback);
        } catch (Exception e) {
            postError(callback, "Failed to prepare login request.", false);
        }
    }

    public void changePassword(
            String currentPassword,
            String newPassword,
            String confirmPassword,
            ApiCallback<Void> callback
    ) {
        try {
            JSONObject body = new JSONObject();
            body.put("current_password", currentPassword);
            body.put("new_password", newPassword);
            body.put("confirm_password", confirmPassword);
            executeJsonRequest("POST", "/change_password.php", body, true, (data, msg) -> {
                postSuccess(callback, null, msg);
            }, callback);
        } catch (Exception e) {
            postError(callback, "Failed to prepare change password request.", false);
        }
    }

    public void registerRequester(String fullName, String username, String password, ApiCallback<User> callback) {
        try {
            JSONObject body = new JSONObject();
            body.put("full_name", fullName);
            body.put("username", username);
            body.put("password", password);
            executeJsonRequest("POST", "/register_requester.php", body, true, (data, msg) -> {
                JSONObject userJson = data.optJSONObject("user");
                User user = userJson != null ? User.fromJson(userJson) : null;
                postSuccess(callback, user, msg);
            }, callback);
        } catch (Exception e) {
            postError(callback, "Failed to prepare registration request.", false);
        }
    }

    public void fetchJobs(String view, String statusFilter, ApiCallback<JobsResult> callback) {
        StringBuilder path = new StringBuilder("/jobs_list.php?view=");
        try {
            path.append(URLEncoder.encode(view, "UTF-8"));
            if (statusFilter != null && !statusFilter.isEmpty()) {
                path.append("&status=").append(URLEncoder.encode(statusFilter, "UTF-8"));
            }
        } catch (Exception ignored) {
        }

        executeJsonRequest("GET", path.toString(), null, true, (data, msg) -> {
            List<PrintJob> list = new ArrayList<>();
            JSONArray arr = data.optJSONArray("jobs");
            if (arr != null) {
                for (int i = 0; i < arr.length(); i++) {
                    JSONObject item = arr.optJSONObject(i);
                    if (item != null) {
                        list.add(PrintJob.fromJson(item));
                    }
                }
            }
            JobSummary summary = JobSummary.fromJson(data.optJSONObject("summary"));
            postSuccess(callback, new JobsResult(list, summary), msg);
        }, callback);
    }

    public void submitJob(
            String documentTitle,
            int pageCount,
            int copies,
            String printMode,
            Uri pdfUri,
            ApiCallback<PrintJob> callback
    ) {
        Map<String, String> fields = new HashMap<>();
        fields.put("document_title", documentTitle);
        fields.put("page_count", String.valueOf(pageCount));
        fields.put("copies", String.valueOf(copies));
        fields.put("print_mode", printMode);

        executeMultipartRequest("/job_submit.php", fields, pdfUri, callback);
    }

    public void editJob(
            int requestId,
            String documentTitle,
            int pageCount,
            int copies,
            String printMode,
            Uri optionalPdfUri,
            ApiCallback<PrintJob> callback
    ) {
        Map<String, String> fields = new HashMap<>();
        fields.put("request_id", String.valueOf(requestId));
        fields.put("document_title", documentTitle);
        fields.put("page_count", String.valueOf(pageCount));
        fields.put("copies", String.valueOf(copies));
        fields.put("print_mode", printMode);

        executeMultipartRequest("/job_edit.php", fields, optionalPdfUri, callback);
    }

    public void cancelJob(int requestId, ApiCallback<PrintJob> callback) {
        try {
            JSONObject body = new JSONObject();
            body.put("request_id", requestId);
            executeJsonRequest("POST", "/job_cancel.php", body, true, (data, msg) -> {
                JSONObject jobObj = data.optJSONObject("job");
                PrintJob job = jobObj != null ? PrintJob.fromJson(jobObj) : null;
                postSuccess(callback, job, msg);
            }, callback);
        } catch (Exception e) {
            postError(callback, "Failed to prepare cancel request.", false);
        }
    }

    public void updateJobStatus(int requestId, String newStatus, ApiCallback<PrintJob> callback) {
        try {
            JSONObject body = new JSONObject();
            body.put("request_id", requestId);
            body.put("new_status", newStatus);
            executeJsonRequest("POST", "/job_update_status.php", body, true, (data, msg) -> {
                JSONObject jobObj = data.optJSONObject("job");
                PrintJob job = jobObj != null ? PrintJob.fromJson(jobObj) : null;
                postSuccess(callback, job, msg);
            }, callback);
        } catch (Exception e) {
            postError(callback, "Failed to prepare status update request.", false);
        }
    }

    public void downloadJobPdf(int requestId, String expectedFileName, ApiCallback<File> callback) {
        executor.execute(() -> {
            HttpURLConnection conn = null;
            try {
                File pdfDir = new File(appContext.getCacheDir(), "pdfs");
                if (!pdfDir.exists() && !pdfDir.mkdirs()) {
                    postError(callback, "Unable to create local PDF cache directory.", false);
                    return;
                }

                String cacheKey = (expectedFileName != null && !expectedFileName.trim().isEmpty())
                        ? expectedFileName.replaceAll("[^a-zA-Z0-9._-]", "_")
                        : ("print_job_" + requestId + ".pdf");
                File outFile = new File(pdfDir, "job_" + requestId + "_" + cacheKey);

                if (outFile.exists() && outFile.length() > 5) {
                    postSuccess(callback, outFile, "PDF loaded from cache.");
                    return;
                }

                String token = sessionManager.getToken();
                if (token == null || token.isEmpty()) {
                    postError(callback, "Session expired. Please sign in again.", false);
                    return;
                }

                URL url = new URL(buildAuthenticatedUrl("/job_file.php?request_id=" + requestId, token));
                conn = (HttpURLConnection) url.openConnection();
                conn.setRequestMethod("GET");
                conn.setConnectTimeout(CONNECT_TIMEOUT_MS);
                conn.setReadTimeout(READ_TIMEOUT_MS);
                conn.setRequestProperty("Authorization", "Bearer " + token);

                int code = conn.getResponseCode();
                if (code >= 200 && code < 300) {
                    // Clean up older cached versions for this requestId before writing the new one
                    File[] oldFiles = pdfDir.listFiles((dir, name) -> name.startsWith("job_" + requestId + "_"));
                    if (oldFiles != null) {
                        for (File old : oldFiles) {
                            if (!old.equals(outFile)) {
                                //noinspection ResultOfMethodCallIgnored
                                old.delete();
                            }
                        }
                    }

                    File tempFile = new File(pdfDir, outFile.getName() + ".tmp");
                    try (InputStream in = new BufferedInputStream(conn.getInputStream(), 16384);
                         FileOutputStream fos = new FileOutputStream(tempFile)) {
                        byte[] buf = new byte[16384];
                        int len;
                        while ((len = in.read(buf)) != -1) {
                            fos.write(buf, 0, len);
                        }
                    }
                    if (outFile.exists()) {
                        //noinspection ResultOfMethodCallIgnored
                        outFile.delete();
                    }
                    if (!tempFile.renameTo(outFile)) {
                        postError(callback, "Failed to save downloaded PDF.", false);
                        return;
                    }
                    postSuccess(callback, outFile, "PDF loaded.");
                } else {
                    String errBody = readStream(conn.getErrorStream());
                    String errMsg = parseServerError(errBody, "Unable to open PDF (HTTP " + code + ").");
                    postError(callback, errMsg, false);
                }
            } catch (IOException e) {
                postError(callback, "Cannot reach server to download PDF. Check your connection.", true);
            } catch (Exception e) {
                postError(callback, "Unexpected error while loading PDF: " + e.getMessage(), false);
            } finally {
                if (conn != null) {
                    conn.disconnect();
                }
            }
        });
    }

    private interface DataHandler {
        void handle(JSONObject data, String message) throws Exception;
    }

    private <T> void executeJsonRequest(
            String method,
            String path,
            JSONObject body,
            boolean requireAuth,
            DataHandler onSuccessData,
            ApiCallback<T> callback
    ) {
        executor.execute(() -> {
            HttpURLConnection conn = null;
            try {
                String token = null;
                if (requireAuth) {
                    token = sessionManager.getToken();
                    if (token == null || token.isEmpty()) {
                        postError(callback, "Session expired. Please sign in again.", false);
                        return;
                    }
                }

                String resolvedUrl = requireAuth
                        ? buildAuthenticatedUrl(path, token)
                        : sessionManager.getApiBaseUrl() + path;
                URL url = new URL(resolvedUrl);
                conn = (HttpURLConnection) url.openConnection();
                conn.setRequestMethod(method);
                conn.setConnectTimeout(CONNECT_TIMEOUT_MS);
                conn.setReadTimeout(READ_TIMEOUT_MS);
                conn.setRequestProperty("Accept", "application/json");

                if (requireAuth) {
                    conn.setRequestProperty("Authorization", "Bearer " + token);
                }

                if (body != null) {
                    conn.setDoOutput(true);
                    conn.setRequestProperty("Content-Type", "application/json; charset=utf-8");
                    byte[] bytes = body.toString().getBytes(StandardCharsets.UTF_8);
                    try (OutputStream os = conn.getOutputStream()) {
                        os.write(bytes);
                    }
                }

                int code = conn.getResponseCode();
                InputStream stream = (code >= 200 && code < 300)
                        ? conn.getInputStream()
                        : conn.getErrorStream();
                String raw = readStream(stream);

                JSONObject json = new JSONObject(raw);
                boolean ok = json.optBoolean("success", false);
                String message = json.optString("message", "Request completed.");

                if (code >= 200 && code < 300 && ok) {
                    JSONObject data = json.optJSONObject("data");
                    if (data == null) {
                        data = new JSONObject();
                    }
                    onSuccessData.handle(data, message);
                } else {
                    postError(callback, message, false);
                }
            } catch (IOException e) {
                postError(callback, "Cannot reach server. Check your internet connection or hosted server URL.", true);
            } catch (Exception e) {
                postError(callback, "Unexpected response from server.", false);
            } finally {
                if (conn != null) {
                    conn.disconnect();
                }
            }
        });
    }

    private void executeMultipartRequest(
            String path,
            Map<String, String> fields,
            Uri pdfUri,
            ApiCallback<PrintJob> callback
    ) {
        executor.execute(() -> {
            HttpURLConnection conn = null;
            String boundary = "----PrintHubBoundary" + UUID.randomUUID().toString().replace("-", "");
            try {
                String token = sessionManager.getToken();
                if (token == null || token.isEmpty()) {
                    postError(callback, "Session expired. Please sign in again.", false);
                    return;
                }

                URL url = new URL(buildAuthenticatedUrl(path, token));
                conn = (HttpURLConnection) url.openConnection();
                conn.setRequestMethod("POST");
                conn.setDoOutput(true);
                conn.setUseCaches(false);
                conn.setConnectTimeout(CONNECT_TIMEOUT_MS);
                conn.setReadTimeout(45000);
                conn.setRequestProperty("Authorization", "Bearer " + token);
                conn.setRequestProperty("Accept", "application/json");
                conn.setRequestProperty("Content-Type", "multipart/form-data; boundary=" + boundary);

                ByteArrayOutputStream fieldsBuf = new ByteArrayOutputStream();
                for (Map.Entry<String, String> entry : fields.entrySet()) {
                    String partHeader = "--" + boundary + "\r\n"
                            + "Content-Disposition: form-data; name=\"" + entry.getKey() + "\"\r\n"
                            + "Content-Type: text/plain; charset=UTF-8\r\n\r\n";
                    fieldsBuf.write(partHeader.getBytes(StandardCharsets.UTF_8));
                    fieldsBuf.write(entry.getValue().getBytes(StandardCharsets.UTF_8));
                    fieldsBuf.write("\r\n".getBytes(StandardCharsets.UTF_8));
                }
                byte[] fieldsBytes = fieldsBuf.toByteArray();

                byte[] fileHeaderBytes = null;
                byte[] fileTrailerBytes = "\r\n".getBytes(StandardCharsets.UTF_8);
                long knownPdfLength = -1L;

                if (pdfUri != null) {
                    String fileName = queryDisplayName(appContext.getContentResolver(), pdfUri);
                    if (!fileName.toLowerCase().endsWith(".pdf")) {
                        fileName = fileName + ".pdf";
                    }
                    String fileHeader = "--" + boundary + "\r\n"
                            + "Content-Disposition: form-data; name=\"pdf_file\"; filename=\"" + fileName + "\"\r\n"
                            + "Content-Type: application/pdf\r\n\r\n";
                    fileHeaderBytes = fileHeader.getBytes(StandardCharsets.UTF_8);
                    knownPdfLength = resolveExactFileLength(appContext.getContentResolver(), pdfUri);
                }

                byte[] closingBytes = ("--" + boundary + "--\r\n").getBytes(StandardCharsets.UTF_8);
                if (pdfUri == null || knownPdfLength > 0) {
                    long totalLength = fieldsBytes.length
                            + (pdfUri != null ? (fileHeaderBytes.length + knownPdfLength + fileTrailerBytes.length) : 0L)
                            + closingBytes.length;
                    conn.setFixedLengthStreamingMode(totalLength);
                }

                try (BufferedOutputStream out = new BufferedOutputStream(conn.getOutputStream(), UPLOAD_BUFFER_BYTES)) {
                    out.write(fieldsBytes);

                    if (pdfUri != null) {
                        out.write(fileHeaderBytes);
                        try (InputStream rawIn = appContext.getContentResolver().openInputStream(pdfUri)) {
                            if (rawIn == null) {
                                postError(callback, "Could not read selected PDF file.", false);
                                return;
                            }
                            BufferedInputStream fileIn = new BufferedInputStream(rawIn, UPLOAD_BUFFER_BYTES);
                            byte[] buffer = new byte[UPLOAD_BUFFER_BYTES];
                            int bytesRead;
                            while ((bytesRead = fileIn.read(buffer)) != -1) {
                                out.write(buffer, 0, bytesRead);
                            }
                        }
                        out.write(fileTrailerBytes);
                    }

                    out.write(closingBytes);
                    out.flush();
                }

                int code = conn.getResponseCode();
                InputStream stream = (code >= 200 && code < 300)
                        ? conn.getInputStream()
                        : conn.getErrorStream();
                String raw = readStream(stream);

                JSONObject json = new JSONObject(raw);
                boolean ok = json.optBoolean("success", false);
                String message = json.optString("message", "Operation completed.");

                if (code >= 200 && code < 300 && ok) {
                    JSONObject data = json.optJSONObject("data");
                    JSONObject jobObj = data != null ? data.optJSONObject("job") : null;
                    PrintJob job = jobObj != null ? PrintJob.fromJson(jobObj) : null;
                    postSuccess(callback, job, message);
                } else {
                    postError(callback, message, false);
                }
            } catch (IOException e) {
                postError(callback, "Cannot reach server while uploading PDF. Check your internet connection.", true);
            } catch (Exception e) {
                postError(callback, "Failed to upload print job: " + e.getMessage(), false);
            } finally {
                if (conn != null) {
                    conn.disconnect();
                }
            }
        });
    }

    public static class FileMetadata {
        public final String displayName;
        public final long sizeBytes;

        public FileMetadata(String displayName, long sizeBytes) {
            this.displayName = displayName;
            this.sizeBytes = sizeBytes;
        }
    }

    public static FileMetadata queryFileMetadata(ContentResolver resolver, Uri uri) {
        String name = "document.pdf";
        long size = -1L;
        try (Cursor cursor = resolver.query(uri, new String[]{OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE}, null, null, null)) {
            if (cursor != null && cursor.moveToFirst()) {
                int nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME);
                if (nameIdx >= 0) {
                    String found = cursor.getString(nameIdx);
                    if (found != null && !found.trim().isEmpty()) {
                        name = found.trim();
                    }
                }
                int sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE);
                if (sizeIdx >= 0 && !cursor.isNull(sizeIdx)) {
                    size = cursor.getLong(sizeIdx);
                }
            }
        } catch (Exception ignored) {
        }
        return new FileMetadata(name.replace("\"", ""), size);
    }

    private static long resolveExactFileLength(ContentResolver resolver, Uri uri) {
        try (AssetFileDescriptor afd = resolver.openAssetFileDescriptor(uri, "r")) {
            if (afd != null && afd.getLength() > 0) {
                return afd.getLength();
            }
        } catch (Exception ignored) {
        }
        return -1L;
    }

    public static String queryDisplayName(ContentResolver resolver, Uri uri) {
        return queryFileMetadata(resolver, uri).displayName;
    }

    public static long queryFileSize(ContentResolver resolver, Uri uri) {
        return queryFileMetadata(resolver, uri).sizeBytes;
    }

    private String readStream(InputStream stream) throws IOException {
        if (stream == null) {
            return "{}";
        }
        ByteArrayOutputStream result = new ByteArrayOutputStream();
        byte[] buffer = new byte[16384];
        int length;
        while ((length = stream.read(buffer)) != -1) {
            result.write(buffer, 0, length);
        }
        return result.toString(StandardCharsets.UTF_8.name());
    }

    private String parseServerError(String raw, String fallback) {
        try {
            JSONObject obj = new JSONObject(raw);
            String msg = obj.optString("message", "");
            return msg.isEmpty() ? fallback : msg;
        } catch (Exception e) {
            return fallback;
        }
    }

    /**
     * Appends the bearer token as a query fallback for shared hosts (e.g. AwardSpace)
     * whose Apache/CGI layer strips the HTTP Authorization header before PHP runs.
     */
    private String buildAuthenticatedUrl(String path, String token) {
        String base = sessionManager.getApiBaseUrl() + path;
        if (token == null || token.isEmpty()) {
            return base;
        }
        try {
            String separator = base.contains("?") ? "&" : "?";
            return base + separator + "token=" + URLEncoder.encode(token, StandardCharsets.UTF_8.name());
        } catch (Exception e) {
            return base;
        }
    }

    private <T> void postSuccess(ApiCallback<T> callback, T result, String message) {
        mainHandler.post(() -> callback.onSuccess(result, message));
    }

    private <T> void postError(ApiCallback<T> callback, String error, boolean isConnectionError) {
        mainHandler.post(() -> callback.onError(error, isConnectionError));
    }
}
