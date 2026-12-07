package com.example.a24rp03303_practical_exam.ui.activity;

import android.net.Uri;
import android.os.Bundle;
import android.view.View;
import android.widget.ProgressBar;
import android.widget.RadioButton;
import android.widget.RadioGroup;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;

import com.example.a24rp03303_practical_exam.R;
import com.example.a24rp03303_practical_exam.model.PrintJob;
import com.example.a24rp03303_practical_exam.network.ApiCallback;
import com.example.a24rp03303_practical_exam.network.ApiClient;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;

import java.util.Locale;

public class JobFormActivity extends AppCompatActivity {

    public static final String EXTRA_JOB = "extra_job";
    private static final long MAX_PDF_BYTES = 10L * 1024L * 1024L;

    private ApiClient apiClient;
    private PrintJob editingJob;
    private Uri selectedPdfUri;

    private TextInputLayout tilDocTitle;
    private TextInputLayout tilPageCount;
    private TextInputLayout tilCopies;
    private TextInputEditText etDocTitle;
    private TextInputEditText etPageCount;
    private TextInputEditText etCopies;
    private RadioGroup rgPrintMode;
    private RadioButton rbBlackWhite;
    private RadioButton rbColour;
    private TextView tvSelectedPdf;
    private TextView tvPdfHelperNote;
    private MaterialButton btnPickPdf;
    private MaterialButton btnSubmitForm;
    private ProgressBar progressForm;
    private View layoutFormError;
    private TextView tvFormError;

    private final ActivityResultLauncher<String[]> pdfPickerLauncher = registerForActivityResult(
            new ActivityResultContracts.OpenDocument(),
            uri -> {
                if (uri == null) {
                    return;
                }
                ApiClient.FileMetadata meta = ApiClient.queryFileMetadata(getContentResolver(), uri);
                long sizeBytes = meta.sizeBytes;
                String displayName = meta.displayName;

                if (sizeBytes > MAX_PDF_BYTES) {
                    showFormError("Selected PDF exceeds the 10 MB limit.");
                    return;
                }
                if (sizeBytes == 0) {
                    showFormError("Selected PDF file is empty.");
                    return;
                }

                selectedPdfUri = uri;
                layoutFormError.setVisibility(View.GONE);
                String sizeText = sizeBytes > 0
                        ? String.format(Locale.US, " (%.1f KB)", sizeBytes / 1024.0)
                        : "";
                tvSelectedPdf.setText(displayName + sizeText);
            }
    );

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_job_form);

        apiClient = new ApiClient(this);
        editingJob = (PrintJob) getIntent().getSerializableExtra(EXTRA_JOB);

        TextView tvFormHeader = findViewById(R.id.tvFormHeader);
        tilDocTitle = findViewById(R.id.tilDocTitle);
        tilPageCount = findViewById(R.id.tilPageCount);
        tilCopies = findViewById(R.id.tilCopies);
        etDocTitle = findViewById(R.id.etDocTitle);
        etPageCount = findViewById(R.id.etPageCount);
        etCopies = findViewById(R.id.etCopies);
        rgPrintMode = findViewById(R.id.rgPrintMode);
        rbBlackWhite = findViewById(R.id.rbBlackWhite);
        rbColour = findViewById(R.id.rbColour);
        tvSelectedPdf = findViewById(R.id.tvSelectedPdf);
        tvPdfHelperNote = findViewById(R.id.tvPdfHelperNote);
        btnPickPdf = findViewById(R.id.btnPickPdf);
        btnSubmitForm = findViewById(R.id.btnSubmitForm);
        progressForm = findViewById(R.id.progressForm);
        layoutFormError = findViewById(R.id.layoutFormError);
        tvFormError = findViewById(R.id.tvFormError);

        findViewById(R.id.btnBackForm).setOnClickListener(v -> finish());
        btnPickPdf.setOnClickListener(v -> pdfPickerLauncher.launch(new String[]{"application/pdf"}));
        btnSubmitForm.setOnClickListener(v -> validateAndSubmit());

        if (editingJob != null) {
            tvFormHeader.setText(R.string.edit_job_title);
            btnSubmitForm.setText("Save Changes");
            etDocTitle.setText(editingJob.getDocumentTitle());
            etPageCount.setText(String.valueOf(editingJob.getPageCount()));
            etCopies.setText(String.valueOf(editingJob.getCopies()));
            if (PrintJob.MODE_COLOUR.equals(editingJob.getPrintMode())) {
                rbColour.setChecked(true);
            } else {
                rbBlackWhite.setChecked(true);
            }
            tvSelectedPdf.setText("Current PDF: " + editingJob.getFileName());
            tvPdfHelperNote.setText("Optional: pick a new PDF only if you want to replace the current file.");
        } else {
            tvFormHeader.setText(R.string.submit_job_title);
        }
    }

    private void validateAndSubmit() {
        tilDocTitle.setError(null);
        tilPageCount.setError(null);
        tilCopies.setError(null);
        layoutFormError.setVisibility(View.GONE);

        String title = etDocTitle.getText() != null ? etDocTitle.getText().toString().trim() : "";
        String pagesStr = etPageCount.getText() != null ? etPageCount.getText().toString().trim() : "";
        String copiesStr = etCopies.getText() != null ? etCopies.getText().toString().trim() : "";

        boolean valid = true;
        if (title.length() < 2) {
            tilDocTitle.setError("Enter a document title (at least 2 characters)");
            valid = false;
        }

        int pages = parsePositiveInt(pagesStr);
        if (pages <= 0) {
            tilPageCount.setError("Enter a valid page count (1 or more)");
            valid = false;
        }

        int copies = parsePositiveInt(copiesStr);
        if (copies <= 0) {
            tilCopies.setError("Enter valid copies (1 or more)");
            valid = false;
        }

        if (editingJob == null && selectedPdfUri == null) {
            showFormError("Please select a PDF document to upload.");
            valid = false;
        }

        if (!valid) {
            return;
        }

        String printMode = rgPrintMode.getCheckedRadioButtonId() == R.id.rbColour
                ? PrintJob.MODE_COLOUR
                : PrintJob.MODE_BW;

        setLoading(true);
        ApiCallback<PrintJob> callback = new ApiCallback<PrintJob>() {
            @Override
            public void onSuccess(PrintJob result, String message) {
                setLoading(false);
                Toast.makeText(JobFormActivity.this, message, Toast.LENGTH_LONG).show();
                setResult(RESULT_OK);
                finish();
            }

            @Override
            public void onError(String errorMessage, boolean isConnectionError) {
                setLoading(false);
                showFormError(isConnectionError
                        ? getString(R.string.error_network_unreachable)
                        : errorMessage);
            }
        };

        if (editingJob != null) {
            apiClient.editJob(
                    editingJob.getRequestId(),
                    title,
                    pages,
                    copies,
                    printMode,
                    selectedPdfUri,
                    callback
            );
        } else {
            apiClient.submitJob(title, pages, copies, printMode, selectedPdfUri, callback);
        }
    }

    private int parsePositiveInt(String val) {
        try {
            int parsed = Integer.parseInt(val);
            return parsed > 0 ? parsed : -1;
        } catch (NumberFormatException e) {
            return -1;
        }
    }

    private void showFormError(String msg) {
        layoutFormError.setVisibility(View.VISIBLE);
        tvFormError.setText(msg);
    }

    private void setLoading(boolean loading) {
        btnSubmitForm.setEnabled(!loading);
        btnPickPdf.setEnabled(!loading);
        progressForm.setVisibility(loading ? View.VISIBLE : View.GONE);
    }
}
