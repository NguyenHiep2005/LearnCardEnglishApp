package com.example.myapplication.ui.auth;

import android.content.Intent;
import android.os.Bundle;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AppCompatActivity;
import androidx.lifecycle.ViewModelProvider;

import com.example.myapplication.MainActivity;
import com.example.myapplication.R;
import com.example.myapplication.ui.common.FieldError;
import com.example.myapplication.ui.common.UiUtils;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.textfield.TextInputLayout;

public class LoginActivity extends AppCompatActivity {

    private AuthViewModel vm;
    private TextInputLayout tilEmail, tilPassword;
    private MaterialButton btnLogin;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        vm = new ViewModelProvider(this).get(AuthViewModel.class);
        if (vm.hasSession()) { // đã đăng nhập trước đó
            goMain();
            return;
        }
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_login);
        UiUtils.lightStatusBar(this, false);
        UiUtils.applyInsets(findViewById(R.id.root), true, false);
        UiUtils.applyInsets(findViewById(R.id.sheet), false, true);

        tilEmail = findViewById(R.id.tilEmail);
        tilPassword = findViewById(R.id.tilPassword);
        btnLogin = findViewById(R.id.btnLogin);

        btnLogin.setOnClickListener(v -> {
            tilEmail.setError(null);
            tilPassword.setError(null);
            vm.login(text(tilEmail), text(tilPassword));
        });
        findViewById(R.id.btnGoogle).setOnClickListener(v ->
                Toast.makeText(this, R.string.coming_soon, Toast.LENGTH_SHORT).show());
        findViewById(R.id.tvForgot).setOnClickListener(v ->
                Toast.makeText(this, R.string.coming_soon, Toast.LENGTH_SHORT).show());
        findViewById(R.id.tvGoRegister).setOnClickListener(v ->
                startActivity(new Intent(this, RegisterActivity.class)));

        vm.getLoading().observe(this, loading -> {
            btnLogin.setEnabled(!loading);
            btnLogin.setText(loading ? R.string.logging_in : R.string.btn_login);
        });
        vm.getFieldError().observe(this, e -> {
            FieldError<AuthViewModel.Field> err = e.consume();
            if (err == null) return;
            (err.field == AuthViewModel.Field.EMAIL ? tilEmail : tilPassword).setError(err.message);
        });
        vm.getMessage().observe(this, e -> {
            String m = e.consume();
            if (m != null) Toast.makeText(this, m, Toast.LENGTH_LONG).show();
        });
        vm.getLoggedIn().observe(this, e -> { if (e.consume() != null) goMain(); });
    }

    private void goMain() {
        Intent i = new Intent(this, MainActivity.class);
        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(i);
        finish();
    }

    static String text(TextInputLayout til) {
        return til.getEditText() == null ? "" : til.getEditText().getText().toString().trim();
    }
}
