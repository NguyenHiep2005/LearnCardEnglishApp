package com.example.myapplication;

import android.os.Bundle;
import android.text.TextUtils;
import android.util.Log;
import android.util.Patterns;
import android.widget.Button;
import android.widget.EditText;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;

public class MainActivity extends AppCompatActivity {

    private static final String TAG = "MainActivity";
    private EditText etName, etAge, etEmail, etPassword, etRepeatPassword;
    private Button btnSignUp;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_main);

        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });

        // Ánh xạ các thành phần giao diện
        initViews();

        // Xử lý sự kiện khi nhấn nút Đăng ký (SIGN UP)
        btnSignUp.setOnClickListener(v -> handleFormSubmission());
    }

    private void initViews() {
        etName = findViewById(R.id.etName);
        etAge = findViewById(R.id.etAge);
        etEmail = findViewById(R.id.etEmail);
        etPassword = findViewById(R.id.etPassword);
        etRepeatPassword = findViewById(R.id.etRepeatPassword);
        btnSignUp = findViewById(R.id.btnSignUp);
    }

    private void handleFormSubmission() {
        String name = etName.getText().toString().trim();
        String age = etAge.getText().toString().trim();
        String email = etEmail.getText().toString().trim();
        String password = etPassword.getText().toString().trim();
        String repeatPassword = etRepeatPassword.getText().toString().trim();

        // 1. Kiểm tra tất cả các trường không được để trống
        if (TextUtils.isEmpty(name)) {
            etName.setError("Vui lòng nhập Name!");
            etName.requestFocus();
            return;
        }

        if (TextUtils.isEmpty(age)) {
            etAge.setError("Vui lòng nhập Age!");
            etAge.requestFocus();
            return;
        }

        if (TextUtils.isEmpty(email)) {
            etEmail.setError("Vui lòng nhập Email!");
            etEmail.requestFocus();
            return;
        }

        if (TextUtils.isEmpty(password)) {
            etPassword.setError("Vui lòng nhập Password!");
            etPassword.requestFocus();
            return;
        }

        if (TextUtils.isEmpty(repeatPassword)) {
            etRepeatPassword.setError("Vui lòng nhập Repeat Password!");
            etRepeatPassword.requestFocus();
            return;
        }

        // 2. Kiểm tra định dạng Email
        if (!Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
            etEmail.setError("Email không đúng định dạng!");
            etEmail.requestFocus();
            return;
        }

        // 3. Kiểm tra độ dài Password (trong khoảng 6-30 ký tự)
        if (password.length() < 6 || password.length() > 30) {
            etPassword.setError("Password phải từ 6 đến 30 ký tự!");
            etPassword.requestFocus();
            return;
        }

        // 4. Kiểm tra Password và Repeat Password có khớp nhau không
        if (!password.equals(repeatPassword)) {
            etRepeatPassword.setError("Password và Repeat Password không khớp!");
            etRepeatPassword.requestFocus();
            return;
        }

        // 5. Khi tất cả dữ liệu hợp lệ -> Ghi dữ liệu vào file nhanvien.txt
        saveDataToFile(name, age, email, password);
    }

    private void saveDataToFile(String name, String age, String email, String password) {
        String dataToSave = "Name: " + name + " | Age: " + age + " | Email: " + email + " | Password: " + password + "\n";
        String fileName = "nhanvien.txt";

        try (FileOutputStream fos = openFileOutput(fileName, MODE_APPEND)) {
            fos.write(dataToSave.getBytes(StandardCharsets.UTF_8));
            Toast.makeText(this, "Đăng ký thành công! Đã ghi vào " + fileName, Toast.LENGTH_LONG).show();

            // Xóa nội dung form sau khi hoàn tất
            clearForm();
        } catch (IOException e) {
            Log.e(TAG, "Lỗi ghi file nhanvien.txt", e);
            Toast.makeText(this, "Lỗi khi ghi dữ liệu vào file: " + e.getMessage(), Toast.LENGTH_SHORT).show();
        }
    }

    private void clearForm() {
        etName.setText("");
        etAge.setText("");
        etEmail.setText("");
        etPassword.setText("");
        etRepeatPassword.setText("");
    }
}
