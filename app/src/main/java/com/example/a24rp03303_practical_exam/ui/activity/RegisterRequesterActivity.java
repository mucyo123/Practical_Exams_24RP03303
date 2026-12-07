package com.example.a24rp03303_practical_exam.ui.activity;

import android.os.Bundle;
import android.view.View;
import android.widget.ProgressBar;
import android.widget.TextView;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;

import com.example.a24rp03303_practical_exam.R;
import com.example.a24rp03303_practical_exam.model.User;
import com.example.a24rp03303_practical_exam.network.ApiCallback;
import com.example.a24rp03303_practical_exam.network.ApiClient;
import com.example.a24rp03303_practical_exam.network.SessionManager;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;

public class RegisterRequesterActivity extends AppCompatActivity {

    private ApiClient apiClient;

    private TextInputLayout tilRegFullName;
    private TextInputLayout tilRegUsername;
    private TextInputLayout tilRegPassword;
    private TextInputLayout tilRegConfirmPassword;
    private TextInputEditText etRegFullName;
    private TextInputEditText etRegUsername;
    private TextInputEditText etRegPassword;
    private TextInputEditText etRegConfirmPassword;
    private MaterialButton btnRegisterSubmit;
    private ProgressBar progressRegister;
    private View layoutRegError;
    private TextView tvRegError;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        SessionManager sessionManager = new SessionManager(this);
        User currentUser = sessionManager.getUser();
        if (currentUser == null || !currentUser.isPrintOperator()) {
            finish();
            return;
        }

        setContentView(R.layout.activity_register_requester);
        apiClient = new ApiClient(this);

        tilRegFullName = findViewById(R.id.tilRegFullName);
        tilRegUsername = findViewById(R.id.tilRegUsername);
        tilRegPassword = findViewById(R.id.tilRegPassword);
        tilRegConfirmPassword = findViewById(R.id.tilRegConfirmPassword);
        etRegFullName = findViewById(R.id.etRegFullName);
        etRegUsername = findViewById(R.id.etRegUsername);
        etRegPassword = findViewById(R.id.etRegPassword);
        etRegConfirmPassword = findViewById(R.id.etRegConfirmPassword);
        btnRegisterSubmit = findViewById(R.id.btnRegisterSubmit);
        progressRegister = findViewById(R.id.progressRegister);
        layoutRegError = findViewById(R.id.layoutRegError);
        tvRegError = findViewById(R.id.tvRegError);

        findViewById(R.id.btnBackRegister).setOnClickListener(v -> finish());
        btnRegisterSubmit.setOnClickListener(v -> submitRegistration());
    }

    private void submitRegistration() {
        tilRegFullName.setError(null);
        tilRegUsername.setError(null);
        tilRegPassword.setError(null);
        tilRegConfirmPassword.setError(null);
        layoutRegError.setVisibility(View.GONE);

        String fullName = etRegFullName.getText() != null ? etRegFullName.getText().toString().trim() : "";
        String username = etRegUsername.getText() != null ? etRegUsername.getText().toString().trim() : "";
        String password = etRegPassword.getText() != null ? etRegPassword.getText().toString() : "";
        String confirm = etRegConfirmPassword.getText() != null ? etRegConfirmPassword.getText().toString() : "";

        boolean valid = true;
        if (fullName.length() < 2) {
            tilRegFullName.setError("Enter full name (at least 2 characters)");
            valid = false;
        }
        if (!username.matches("^[a-zA-Z0-9_.-]{3,50}$")) {
            tilRegUsername.setError("Username must be 3-50 chars (letters, digits, _, ., -)");
            valid = false;
        }
        if (password.length() < 6) {
            tilRegPassword.setError("Password must be at least 6 characters");
            valid = false;
        }
        if (!confirm.equals(password)) {
            tilRegConfirmPassword.setError("Passwords do not match");
            valid = false;
        }
        if (!valid) {
            return;
        }

        setLoading(true);
        apiClient.registerRequester(fullName, username, password, new ApiCallback<User>() {
            @Override
            public void onSuccess(User user, String message) {
                setLoading(false);
                new AlertDialog.Builder(RegisterRequesterActivity.this)
                        .setTitle("Staff Requester Registered")
                        .setMessage("Account created for " + fullName + "\nUsername: " + username + "\nRole: Staff Requester")
                        .setCancelable(false)
                        .setPositiveButton("Done", (d, w) -> {
                            setResult(RESULT_OK);
                            finish();
                        })
                        .show();
            }

            @Override
            public void onError(String errorMessage, boolean isConnectionError) {
                setLoading(false);
                layoutRegError.setVisibility(View.VISIBLE);
                tvRegError.setText(isConnectionError
                        ? getString(R.string.error_network_unreachable)
                        : errorMessage);
            }
        });
    }

    private void setLoading(boolean loading) {
        btnRegisterSubmit.setEnabled(!loading);
        progressRegister.setVisibility(loading ? View.VISIBLE : View.GONE);
    }
}
