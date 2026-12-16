package com.example.myapplication.ui.auth;

import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.TextView;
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

/** Quên mật khẩu: bước 1 nhập email, bước 2 nhập mã và mật khẩu mới. */
public class ForgotPasswordActivity extends AppCompatActivity {

    private static final String EXTRA_EMAIL = "email";

    public static void open(Context ctx, String email) {
        ctx.startActivity(new Intent(ctx, ForgotPasswordActivity.class).putExtra(EXTRA_EMAIL, email));
    }

    private ForgotPasswordViewModel vm;
    private TextInputLayout tilEmail, tilCode, tilPassword, tilConfirm;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_forgot_password);
        UiUtils.applyInsets(findViewById(R.id.root), true, true);
        vm = new ViewModelProvider(this).get(ForgotPasswordViewModel.class);

        tilEmail = findViewById(R.id.tilEmail);
        tilCode = findViewById(R.id.tilCode);
        tilPassword = findViewById(R.id.tilPassword);
        tilConfirm = findViewById(R.id.tilConfirm);
        View stepEmail = findViewById(R.id.stepEmail);
        View stepCode = findViewById(R.id.stepCode);
        TextView tvSubtitle = findViewById(R.id.tvSubtitle);
        MaterialButton btnSend = findViewById(R.id.btnSend);
        MaterialButton btnReset = findViewById(R.id.btnReset);
        MaterialButton btnResend = findViewById(R.id.btnResend);

        if (savedInstanceState == null) {
            String email = getIntent().getStringExtra(EXTRA_EMAIL);
            if (email != null) tilEmail.getEditText().setText(email);
        }

        findViewById(R.id.btnBack).setOnClickListener(v -> finish());
        btnSend.setOnClickListener(v -> {
            tilEmail.setError(null);
            vm.sendCode(LoginActivity.text(tilEmail));
        });
        btnReset.setOnClickListener(v -> {
            for (TextInputLayout t : new TextInputLayout[]{tilCode, tilPassword, tilConfirm}) t.setError(null);
            vm.reset(LoginActivity.text(tilCode), LoginActivity.text(tilPassword), LoginActivity.text(tilConfirm));
        });
        btnResend.setOnClickListener(v -> vm.resend());
        findViewById(R.id.btnChangeEmail).setOnClickListener(v -> vm.backToEmail());

        vm.getStep().observe(this, s -> {
            boolean code = s == ForgotPasswordViewModel.Step.CODE;
            stepEmail.setVisibility(code ? View.GONE : View.VISIBLE);
            stepCode.setVisibility(code ? View.VISIBLE : View.GONE);
            tvSubtitle.setText(code ? getString(R.string.reset_subtitle, vm.email())
                    : getString(R.string.forgot_subtitle));
            if (code) tilCode.requestFocus();
        });
        vm.getLoading().observe(this, loading -> {
            btnSend.setEnabled(!loading);
            btnReset.setEnabled(!loading);
        });
        vm.getResendIn().observe(this, s -> {
            btnResend.setEnabled(s == 0);
            btnResend.setText(s == 0 ? getString(R.string.resend_code) : getString(R.string.resend_code_in, s));
        });
        vm.getFieldError().observe(this, e -> {
            FieldError<ForgotPasswordViewModel.Field> err = e.consume();
            if (err != null) fieldView(err.field).setError(err.message);
        });
        vm.getMessage().observe(this, e -> {
            String m = e.consume();
            if (m != null) Toast.makeText(this, m, Toast.LENGTH_LONG).show();
        });
        vm.getLoggedIn().observe(this, e -> {
            if (e.consume() == null) return;
            Intent i = new Intent(this, MainActivity.class);
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
            startActivity(i);
        });
    }

    private TextInputLayout fieldView(ForgotPasswordViewModel.Field f) {
        switch (f) {
            case EMAIL: return tilEmail;
            case CODE: return tilCode;
            case PASSWORD: return tilPassword;
            default: return tilConfirm;
        }
    }
}
