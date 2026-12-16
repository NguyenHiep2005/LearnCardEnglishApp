package com.example.myapplication.ui.auth;

import android.content.Intent;
import android.os.Bundle;
import android.widget.CheckBox;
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

public class RegisterActivity extends AppCompatActivity {

    private AuthViewModel vm;
    private TextInputLayout tilName, tilEmail, tilPassword, tilConfirm;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_register);
        UiUtils.applyInsets(findViewById(R.id.root), true, true);
        vm = new ViewModelProvider(this).get(AuthViewModel.class);

        tilName = findViewById(R.id.tilName);
        tilEmail = findViewById(R.id.tilEmail);
        tilPassword = findViewById(R.id.tilPassword);
        tilConfirm = findViewById(R.id.tilConfirm);
        CheckBox cbTerms = findViewById(R.id.cbTerms);
        MaterialButton btnRegister = findViewById(R.id.btnRegister);

        findViewById(R.id.btnBack).setOnClickListener(v -> finish());
        findViewById(R.id.tvGoLogin).setOnClickListener(v -> finish());
        btnRegister.setOnClickListener(v -> {
            for (TextInputLayout t : new TextInputLayout[]{tilName, tilEmail, tilPassword, tilConfirm}) {
                t.setError(null);
            }
            vm.register(LoginActivity.text(tilName), LoginActivity.text(tilEmail),
                    LoginActivity.text(tilPassword), LoginActivity.text(tilConfirm), cbTerms.isChecked());
        });

        vm.getLoading().observe(this, loading -> btnRegister.setEnabled(!loading));
        vm.getFieldError().observe(this, e -> {
            FieldError<AuthViewModel.Field> err = e.consume();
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

    private TextInputLayout fieldView(AuthViewModel.Field f) {
        switch (f) {
            case NAME: return tilName;
            case EMAIL: return tilEmail;
            case PASSWORD: return tilPassword;
            default: return tilConfirm;
        }
    }
}
