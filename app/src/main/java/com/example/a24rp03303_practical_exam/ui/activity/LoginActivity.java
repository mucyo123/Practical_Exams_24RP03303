package com.example.a24rp03303_practical_exam.ui.activity;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.example.a24rp03303_practical_exam.R;
import com.example.a24rp03303_practical_exam.model.User;
import com.example.a24rp03303_practical_exam.network.ApiCallback;
import com.example.a24rp03303_practical_exam.network.ApiClient;
import com.example.a24rp03303_practical_exam.network.SessionManager;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;

public class LoginActivity extends AppCompatActivity {

    private ApiClient apiClient;

    private TextInputLayout tilUsername;
    private TextInputLayout tilPassword;
    private TextInputEditText etUsername;
    private TextInputEditText etPassword;
    private MaterialButton btnLogin;
    private ProgressBar progressLogin;
    private View layoutLoginError;
    private TextView tvLoginError;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        SessionManager sessionManager = new SessionManager(this);
        if (sessionManager.isLoggedIn()) {
            navigateToDashboard();
            return;
        }

        setContentView(R.layout.activity_login);
        apiClient = new ApiClient(this);

        tilUsername = findViewById(R.id.tilUsername);
        tilPassword = findViewById(R.id.tilPassword);
        etUsername = findViewById(R.id.etUsername);
        etPassword = findViewById(R.id.etPassword);
        btnLogin = findViewById(R.id.btnLogin);
        progressLogin = findViewById(R.id.progressLogin);
        layoutLoginError = findViewById(R.id.layoutLoginError);
        tvLoginError = findViewById(R.id.tvLoginError);

        btnLogin.setOnClickListener(v -> attemptLogin());

        etPassword.setOnEditorActionListener((v, actionId, event) -> {
            if (actionId == EditorInfo.IME_ACTION_DONE) {
                attemptLogin();
                return true;
            }
            return false;
        });
    }

    private void attemptLogin() {
        tilUsername.setError(null);
        tilPassword.setError(null);
        layoutLoginError.setVisibility(View.GONE);

        String username = etUsername.getText() != null ? etUsername.getText().toString().trim() : "";
        String password = etPassword.getText() != null ? etPassword.getText().toString() : "";

        boolean valid = true;
        if (username.isEmpty()) {
            tilUsername.setError("Enter your username");
            valid = false;
        }
        if (password.isEmpty()) {
            tilPassword.setError("Enter your password");
            valid = false;
        }
        if (!valid) {
            return;
        }

        setLoading(true);
        apiClient.login(username, password, new ApiCallback<User>() {
            @Override
            public void onSuccess(User user, String message) {
                setLoading(false);
                Toast.makeText(LoginActivity.this, "Welcome, " + user.getFullName(), Toast.LENGTH_SHORT).show();
                navigateToDashboard();
            }

            @Override
            public void onError(String errorMessage, boolean isConnectionError) {
                setLoading(false);
                layoutLoginError.setVisibility(View.VISIBLE);
                tvLoginError.setText(isConnectionError
                        ? getString(R.string.error_network_unreachable)
                        : errorMessage);
            }
        });
    }

    private void setLoading(boolean loading) {
        btnLogin.setEnabled(!loading);
        progressLogin.setVisibility(loading ? View.VISIBLE : View.GONE);
    }

    private void navigateToDashboard() {
        Intent intent = new Intent(this, DashboardActivity.class);
        intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(intent);
        finish();
    }
}
