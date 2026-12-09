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
 * Экран входа в существующий аккаунт с кнопкой перехода к регистрации.
 */
public class LoginActivity extends AppCompatActivity {

    private AuthManager authManager;
    private TextInputEditText etLogin;
    private TextInputEditText etPassword;
    private TextView tvLoginError;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        authManager = new AuthManager(this);

        if (authManager.isLoggedIn()) {
            openMainScreen();
            return;
        }

        setContentView(R.layout.activity_login);
        etLogin = findViewById(R.id.etLogin);
        etPassword = findViewById(R.id.etPassword);
        tvLoginError = findViewById(R.id.tvLoginError);

        findViewById(R.id.btnSignIn).setOnClickListener(v -> attemptSignIn());
        findViewById(R.id.btnGoToRegister).setOnClickListener(v -> openRegisterScreen());
    }

    private void attemptSignIn() {
        String login = etLogin.getText() == null ? "" : etLogin.getText().toString();
        String password = etPassword.getText() == null ? "" : etPassword.getText().toString();

        AuthManager.AuthResult result = authManager.login(login, password);
        switch (result) {
            case EMPTY_FIELDS:
                tvLoginError.setText(R.string.err_auth_empty);
                tvLoginError.setVisibility(View.VISIBLE);
                return;
            case INVALID_CREDENTIALS:
                tvLoginError.setText(R.string.err_auth_invalid_credentials);
                tvLoginError.setVisibility(View.VISIBLE);
                return;
            case SUCCESS:
                tvLoginError.setVisibility(View.GONE);
                new ConnectionLogRepository(this)
                        .addLog(getString(R.string.log_signed_in, authManager.getCurrentLogin()));
                openMainScreen();
                break;
            default:
                tvLoginError.setText(R.string.err_auth_invalid_credentials);
                tvLoginError.setVisibility(View.VISIBLE);
                break;
        }
    }

    private void openRegisterScreen() {
        Intent intent = new Intent(this, RegisterActivity.class);
        intent.putExtra(RegisterActivity.EXTRA_FORCE_SHOW, true);
        startActivity(intent);
        finish();
    }

    private void openMainScreen() {
        startActivity(new Intent(this, MainActivity.class));
        finish();
    }
}
