package com.example.a24rp03303_practical_exam.ui.activity;

import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.graphics.ColorMatrix;
import android.graphics.ColorMatrixColorFilter;
import android.graphics.pdf.PdfRenderer;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.ParcelFileDescriptor;
import android.view.View;
import android.widget.ImageView;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.core.content.FileProvider;

import com.example.a24rp03303_practical_exam.R;
import com.example.a24rp03303_practical_exam.model.PrintJob;
import com.example.a24rp03303_practical_exam.network.ApiCallback;
import com.example.a24rp03303_practical_exam.network.ApiClient;
import com.google.android.material.button.MaterialButton;

import java.io.File;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;

public class PdfViewerActivity extends AppCompatActivity {

    public static final String EXTRA_REQUEST_ID = "extra_request_id";
    public static final String EXTRA_DOC_TITLE = "extra_doc_title";
    public static final String EXTRA_PRINT_MODE = "extra_print_mode";
    public static final String EXTRA_PRINT_MODE_LABEL = "extra_print_mode_label";
    public static final String EXTRA_FILE_NAME = "extra_file_name";

    private ApiClient apiClient;
    private int requestId;
    private String expectedFileName;
    private String printMode = PrintJob.MODE_COLOUR;
    private File downloadedPdf;

    private final ExecutorService renderExecutor = Executors.newSingleThreadExecutor();
    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private final AtomicInteger renderGeneration = new AtomicInteger(0);

    private ImageView ivPdfPage;
    private ProgressBar progressPdfPage;
    private TextView tvPdfModeBadge;
    private View layoutPdfLoading;
    private TextView tvPdfLoadingStatus;
    private View layoutPdfError;
    private TextView tvPdfError;
    private View layoutPdfControls;
    private TextView tvPageIndicator;
    private MaterialButton btnPrevPage;
    private MaterialButton btnNextPage;
    private MaterialButton btnOpenExternalPdf;

    private ParcelFileDescriptor fileDescriptor;
    private PdfRenderer pdfRenderer;
    private Bitmap currentBitmap;
    private int currentPageIndex = 0;
    private int totalPages = 0;
    private volatile boolean isDestroyedFlag = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_pdf_viewer);

        requestId = getIntent().getIntExtra(EXTRA_REQUEST_ID, 0);
        String docTitle = getIntent().getStringExtra(EXTRA_DOC_TITLE);
        String modeExtra = getIntent().getStringExtra(EXTRA_PRINT_MODE);
        String modeLabelExtra = getIntent().getStringExtra(EXTRA_PRINT_MODE_LABEL);
        expectedFileName = getIntent().getStringExtra(EXTRA_FILE_NAME);

        if (modeExtra != null && !modeExtra.isEmpty()) {
            printMode = modeExtra;
        }
        if (requestId <= 0) {
            finish();
            return;
        }

        apiClient = new ApiClient(this);

        TextView tvPdfTitle = findViewById(R.id.tvPdfTitle);
        tvPdfTitle.setText(docTitle != null && !docTitle.isEmpty() ? docTitle : "Request #" + requestId + " PDF");

        tvPdfModeBadge = findViewById(R.id.tvPdfModeBadge);
        ivPdfPage = findViewById(R.id.ivPdfPage);
        progressPdfPage = findViewById(R.id.progressPdfPage);
        layoutPdfLoading = findViewById(R.id.layoutPdfLoading);
        tvPdfLoadingStatus = findViewById(R.id.tvPdfLoadingStatus);
        layoutPdfError = findViewById(R.id.layoutPdfError);
        tvPdfError = findViewById(R.id.tvPdfError);
        layoutPdfControls = findViewById(R.id.layoutPdfControls);
        tvPageIndicator = findViewById(R.id.tvPageIndicator);
        btnPrevPage = findViewById(R.id.btnPrevPage);
        btnNextPage = findViewById(R.id.btnNextPage);
        btnOpenExternalPdf = findViewById(R.id.btnOpenExternalPdf);

        bindPrintModeBanner(modeLabelExtra);
        applyPrintModeColorFilter();

        findViewById(R.id.btnBackPdf).setOnClickListener(v -> finish());
        findViewById(R.id.btnRetryPdf).setOnClickListener(v -> fetchPdf());
        btnPrevPage.setOnClickListener(v -> showPageAsync(currentPageIndex - 1));
        btnNextPage.setOnClickListener(v -> showPageAsync(currentPageIndex + 1));
        btnOpenExternalPdf.setOnClickListener(v -> openInExternalApp());

        fetchPdf();
    }

    private void bindPrintModeBanner(String modeLabelExtra) {
        if (isBlackAndWhiteMode()) {
            tvPdfModeBadge.setText("Black & White Preview");
            tvPdfModeBadge.setBackgroundResource(R.drawable.bg_mode_bw);
            tvPdfModeBadge.setTextColor(ContextCompat.getColor(this, R.color.text_primary));
        } else {
            String label = (modeLabelExtra != null && !modeLabelExtra.isEmpty()) ? modeLabelExtra : "Colour";
            tvPdfModeBadge.setText(label + " Preview");
            tvPdfModeBadge.setBackgroundResource(R.drawable.bg_mode_colour);
            tvPdfModeBadge.setTextColor(ContextCompat.getColor(this, R.color.accent_indigo));
        }
    }

    private void applyPrintModeColorFilter() {
        if (isBlackAndWhiteMode()) {
            ColorMatrix cm = new ColorMatrix();
            cm.setSaturation(0f);
            ivPdfPage.setColorFilter(new ColorMatrixColorFilter(cm));
        } else {
            ivPdfPage.clearColorFilter();
        }
    }

    private boolean isBlackAndWhiteMode() {
        return PrintJob.MODE_BW.equals(printMode);
    }

    private void fetchPdf() {
        layoutPdfLoading.setVisibility(View.VISIBLE);
        tvPdfLoadingStatus.setText("Loading PDF document...");
        layoutPdfError.setVisibility(View.GONE);
        layoutPdfControls.setVisibility(View.GONE);
        progressPdfPage.setVisibility(View.GONE);

        apiClient.downloadJobPdf(requestId, expectedFileName, new ApiCallback<File>() {
            @Override
            public void onSuccess(File file, String message) {
                if (isDestroyedFlag) {
                    return;
                }
                downloadedPdf = file;
                tvPdfLoadingStatus.setText("Rendering first page...");
                openRendererAsync(file);
            }

            @Override
            public void onError(String errorMessage, boolean isConnectionError) {
                if (isDestroyedFlag) {
                    return;
                }
                layoutPdfLoading.setVisibility(View.GONE);
                layoutPdfError.setVisibility(View.VISIBLE);
                tvPdfError.setText(isConnectionError
                        ? getString(R.string.error_network_unreachable)
                        : errorMessage);
            }
        });
    }

    private void openRendererAsync(File file) {
        final int generation = renderGeneration.incrementAndGet();
        final int maxTargetWidth = Math.min(1080, Math.max(640, getResources().getDisplayMetrics().widthPixels));

        renderExecutor.execute(() -> {
            try {
                closeRendererSync();
                ParcelFileDescriptor pfd = ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY);
                PdfRenderer renderer = new PdfRenderer(pfd);
                int pageCount = renderer.getPageCount();
                if (pageCount <= 0) {
                    renderer.close();
                    pfd.close();
                    throw new IllegalStateException("PDF has 0 pages.");
                }

                Bitmap firstPageBitmap = renderPageBitmap(renderer, 0, maxTargetWidth);

                synchronized (this) {
                    if (isDestroyedFlag || generation != renderGeneration.get()) {
                        firstPageBitmap.recycle();
                        renderer.close();
                        pfd.close();
                        return;
                    }
                    fileDescriptor = pfd;
                    pdfRenderer = renderer;
                    totalPages = pageCount;
                    currentPageIndex = 0;
                }

                mainHandler.post(() -> {
                    if (isDestroyedFlag || generation != renderGeneration.get()) {
                        firstPageBitmap.recycle();
                        return;
                    }
                    swapDisplayedBitmap(firstPageBitmap);
                    layoutPdfLoading.setVisibility(View.GONE);
                    layoutPdfError.setVisibility(View.GONE);
                    layoutPdfControls.setVisibility(View.VISIBLE);
                    btnOpenExternalPdf.setVisibility(View.VISIBLE);
                    updatePageControls();
                });
            } catch (Exception e) {
                mainHandler.post(() -> {
                    if (isDestroyedFlag) {
                        return;
                    }
                    layoutPdfLoading.setVisibility(View.GONE);
                    layoutPdfError.setVisibility(View.VISIBLE);
                    tvPdfError.setText("Unable to render PDF on device: " + e.getMessage());
                });
            }
        });
    }

    private void showPageAsync(int index) {
        if (index < 0 || index >= totalPages) {
            return;
        }
        final int generation = renderGeneration.incrementAndGet();
        final int maxTargetWidth = Math.min(1080, Math.max(640, getResources().getDisplayMetrics().widthPixels));

        progressPdfPage.setVisibility(View.VISIBLE);
        btnPrevPage.setEnabled(false);
        btnNextPage.setEnabled(false);

        renderExecutor.execute(() -> {
            if (isDestroyedFlag || generation != renderGeneration.get()) {
                return;
            }
            Bitmap rendered;
            synchronized (this) {
                if (pdfRenderer == null || index < 0 || index >= pdfRenderer.getPageCount()) {
                    return;
                }
                rendered = renderPageBitmap(pdfRenderer, index, maxTargetWidth);
            }

            mainHandler.post(() -> {
                if (isDestroyedFlag || generation != renderGeneration.get()) {
                    rendered.recycle();
                    return;
                }
                currentPageIndex = index;
                swapDisplayedBitmap(rendered);
                progressPdfPage.setVisibility(View.GONE);
                updatePageControls();
            });
        });
    }

    private Bitmap renderPageBitmap(PdfRenderer renderer, int index, int maxTargetWidth) {
        try (PdfRenderer.Page page = renderer.openPage(index)) {
            int pageW = Math.max(1, page.getWidth());
            int pageH = Math.max(1, page.getHeight());
            float scale = Math.min(2.0f, (float) maxTargetWidth / pageW);
            int width = Math.max(320, Math.round(pageW * scale));
            int height = Math.max(320, Math.round(pageH * scale));
            Bitmap bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888);
            bitmap.eraseColor(Color.WHITE);
            page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY);
            return bitmap;
        }
    }

    private void swapDisplayedBitmap(Bitmap newBitmap) {
        Bitmap oldBitmap = currentBitmap;
        currentBitmap = newBitmap;
        ivPdfPage.setImageBitmap(newBitmap);
        if (oldBitmap != null && !oldBitmap.isRecycled()) {
            oldBitmap.recycle();
        }
    }

    private void updatePageControls() {
        tvPageIndicator.setText("Page " + (currentPageIndex + 1) + " of " + totalPages);
        btnPrevPage.setEnabled(currentPageIndex > 0);
        btnNextPage.setEnabled(currentPageIndex + 1 < totalPages);
    }

    private void openInExternalApp() {
        if (downloadedPdf == null || !downloadedPdf.exists()) {
            return;
        }
        try {
            Uri uri = FileProvider.getUriForFile(
                    this,
                    getPackageName() + ".fileprovider",
                    downloadedPdf
            );
            Intent intent = new Intent(Intent.ACTION_VIEW);
            intent.setDataAndType(uri, "application/pdf");
            intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            startActivity(Intent.createChooser(intent, "Open PDF with"));
        } catch (Exception e) {
            Toast.makeText(this, "No external PDF app installed; viewing in built-in viewer.", Toast.LENGTH_SHORT).show();
        }
    }

    private synchronized void closeRendererSync() {
        try {
            if (pdfRenderer != null) {
                pdfRenderer.close();
                pdfRenderer = null;
            }
            if (fileDescriptor != null) {
                fileDescriptor.close();
                fileDescriptor = null;
            }
        } catch (Exception ignored) {
        }
    }

    @Override
    protected void onDestroy() {
        isDestroyedFlag = true;
        renderGeneration.incrementAndGet();
        ivPdfPage.setImageDrawable(null);
        if (currentBitmap != null && !currentBitmap.isRecycled()) {
            currentBitmap.recycle();
            currentBitmap = null;
        }
        renderExecutor.execute(this::closeRendererSync);
        renderExecutor.shutdown();
        super.onDestroy();
    }
}
