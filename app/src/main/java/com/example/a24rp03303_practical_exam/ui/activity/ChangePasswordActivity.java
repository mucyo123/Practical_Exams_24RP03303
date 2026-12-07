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

public class ChangePasswordActivity extends AppCompatActivity {

    private ApiClient apiClient;

    private TextInputLayout tilCurrentPassword;
    private TextInputLayout tilNewPassword;
    private TextInputLayout tilConfirmNewPassword;
    private TextInputEditText etCurrentPassword;
    private TextInputEditText etNewPassword;
    private TextInputEditText etConfirmNewPassword;
    private MaterialButton btnChangePasswordSubmit;
    private ProgressBar progressChangePassword;
    private View layoutChangePwdError;
    private TextView tvChangePwdError;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        SessionManager sessionManager = new SessionManager(this);
        User currentUser = sessionManager.getUser();
        if (!sessionManager.isLoggedIn() || currentUser == null) {
            finish();
            return;
        }

        setContentView(R.layout.activity_change_password);
        apiClient = new ApiClient(this);

        TextView tvAccountSummary = findViewById(R.id.tvChangePwdAccount);
        tvAccountSummary.setText(currentUser.getFullName() + " (" + currentUser.getRoleDisplayName() + ")");

        tilCurrentPassword = findViewById(R.id.tilCurrentPassword);
        tilNewPassword = findViewById(R.id.tilNewPassword);
        tilConfirmNewPassword = findViewById(R.id.tilConfirmNewPassword);
        etCurrentPassword = findViewById(R.id.etCurrentPassword);
        etNewPassword = findViewById(R.id.etNewPassword);
        etConfirmNewPassword = findViewById(R.id.etConfirmNewPassword);
        btnChangePasswordSubmit = findViewById(R.id.btnChangePasswordSubmit);
        progressChangePassword = findViewById(R.id.progressChangePassword);
        layoutChangePwdError = findViewById(R.id.layoutChangePwdError);
        tvChangePwdError = findViewById(R.id.tvChangePwdError);

        findViewById(R.id.btnBackChangePwd).setOnClickListener(v -> finish());
        btnChangePasswordSubmit.setOnClickListener(v -> submitPasswordChange());
    }

    private void submitPasswordChange() {
        tilCurrentPassword.setError(null);
        tilNewPassword.setError(null);
        tilConfirmNewPassword.setError(null);
        layoutChangePwdError.setVisibility(View.GONE);

        String current = etCurrentPassword.getText() != null ? etCurrentPassword.getText().toString() : "";
        String next = etNewPassword.getText() != null ? etNewPassword.getText().toString() : "";
        String confirm = etConfirmNewPassword.getText() != null ? etConfirmNewPassword.getText().toString() : "";

        boolean valid = true;
        if (current.isEmpty()) {
            tilCurrentPassword.setError("Enter your current password");
            valid = false;
        }
        if (next.length() < 6) {
            tilNewPassword.setError("New password must be at least 6 characters");
            valid = false;
        } else if (next.equals(current)) {
            tilNewPassword.setError("New password must differ from current password");
            valid = false;
        }
        if (!confirm.equals(next)) {
            tilConfirmNewPassword.setError("Passwords do not match");
            valid = false;
        }
        if (!valid) {
            return;
        }

        setLoading(true);
        apiClient.changePassword(current, next, confirm, new ApiCallback<Void>() {
            @Override
            public void onSuccess(Void result, String message) {
                setLoading(false);
                new AlertDialog.Builder(ChangePasswordActivity.this)
                        .setTitle("Password Updated")
                        .setMessage("Your password has been changed successfully. Use your new password next time you sign in.")
                        .setCancelable(false)
                        .setPositiveButton("Done", (d, w) -> finish())
                        .show();
            }

            @Override
            public void onError(String errorMessage, boolean isConnectionError) {
                setLoading(false);
                layoutChangePwdError.setVisibility(View.VISIBLE);
                tvChangePwdError.setText(isConnectionError
                        ? getString(R.string.error_network_unreachable)
                        : errorMessage);
            }
        });
    }

    private void setLoading(boolean loading) {
        btnChangePasswordSubmit.setEnabled(!loading);
        progressChangePassword.setVisibility(loading ? View.VISIBLE : View.GONE);
    }
}
