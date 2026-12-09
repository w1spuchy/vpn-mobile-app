package com.example.vpnmobileservice.ui;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;

import com.example.vpnmobileservice.R;
import com.example.vpnmobileservice.auth.AuthManager;
import com.example.vpnmobileservice.data.ConnectionLogRepository;
import com.google.android.material.textfield.TextInputEditText;

/**
 * Стартовый экран регистрации.
 * Открывается сразу при первом запуске (пока нет зарегистрированных аккаунтов)
 * или по кнопке перехода со страницы входа.
 */
public class RegisterActivity extends AppCompatActivity {

    public static final String EXTRA_FORCE_SHOW = "extra_force_show_register";

    private AuthManager authManager;
    private TextInputEditText etRegLogin;
    private TextInputEditText etRegPassword;
    private TextInputEditText etRegConfirmPassword;
    private TextView tvRegisterError;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        authManager = new AuthManager(this);

        if (authManager.isLoggedIn()) {
            openMainScreen();
            return;
        }

        boolean forceShow = getIntent().getBooleanExtra(EXTRA_FORCE_SHOW, false);
        if (!forceShow && authManager.hasRegisteredUsers()) {
            openLoginScreen();
            return;
        }

        setContentView(R.layout.activity_register);
        etRegLogin = findViewById(R.id.etRegLogin);
        etRegPassword = findViewById(R.id.etRegPassword);
        etRegConfirmPassword = findViewById(R.id.etRegConfirmPassword);
        tvRegisterError = findViewById(R.id.tvRegisterError);

        findViewById(R.id.btnRegisterSubmit).setOnClickListener(v -> attemptRegistration());
        findViewById(R.id.btnGoToLogin).setOnClickListener(v -> openLoginScreen());
    }

    private void attemptRegistration() {
        String login = textOf(etRegLogin);
        String password = textOf(etRegPassword);
        String confirm = textOf(etRegConfirmPassword);

        AuthManager.AuthResult result = authManager.register(login, password, confirm);
        switch (result) {
            case EMPTY_FIELDS:
                showError(R.string.err_auth_empty);
                return;
            case INVALID_EMAIL:
                showError(R.string.err_auth_invalid_email);
                return;
            case WEAK_PASSWORD:
                showError(R.string.err_auth_unsave_password);
                return;
            case PASSWORDS_DO_NOT_MATCH:
                showError(R.string.err_auth_password_mismatch);
                return;
            case USER_ALREADY_EXISTS:
                showError(R.string.err_auth_user_exists);
                return;
            case SUCCESS:
                tvRegisterError.setVisibility(View.GONE);
                new ConnectionLogRepository(this)
                        .addLog(getString(R.string.log_registered, authManager.getCurrentLogin()));
                openMainScreen();
                break;
            default:
                showError(R.string.err_auth_empty);
                break;
        }
    }

    private void showError(int messageResId) {
        tvRegisterError.setText(messageResId);
        tvRegisterError.setVisibility(View.VISIBLE);
    }

    private void openLoginScreen() {
        startActivity(new Intent(this, LoginActivity.class));
        finish();
    }

    private void openMainScreen() {
        startActivity(new Intent(this, MainActivity.class));
        finish();
    }

    private static String textOf(TextInputEditText editText) {
        return editText.getText() == null ? "" : editText.getText().toString();
    }
}
