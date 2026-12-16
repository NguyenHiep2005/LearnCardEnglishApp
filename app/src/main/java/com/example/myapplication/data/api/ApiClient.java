package com.example.myapplication.data.api;

import android.content.Context;
import android.content.Intent;
import android.os.Handler;
import android.os.Looper;
import android.widget.Toast;

import com.example.myapplication.BuildConfig;
import com.example.myapplication.R;
import com.example.myapplication.data.SessionManager;
import com.example.myapplication.ui.auth.LoginActivity;

import java.util.concurrent.TimeUnit;

import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.Response;
import okhttp3.logging.HttpLoggingInterceptor;
import retrofit2.Retrofit;
import retrofit2.converter.gson.GsonConverterFactory;

/** Tạo Retrofit một lần; tự gắn header Authorization và xử lý token hết hạn (401). */
public final class ApiClient {

    private static ApiService service;

    private ApiClient() {}

    public static synchronized ApiService get(Context ctx) {
        if (service == null) {
            Context app = ctx.getApplicationContext();
            SessionManager session = SessionManager.get(app);

            HttpLoggingInterceptor logging = new HttpLoggingInterceptor();
            logging.setLevel(BuildConfig.DEBUG
                    ? HttpLoggingInterceptor.Level.BODY : HttpLoggingInterceptor.Level.NONE);
            logging.redactHeader("Authorization");

            OkHttpClient http = new OkHttpClient.Builder()
                    .connectTimeout(10, TimeUnit.SECONDS)
                    .readTimeout(20, TimeUnit.SECONDS)
                    .addInterceptor(chain -> {
                        Request req = chain.request();
                        String token = session.token();
                        if (token != null) {
                            req = req.newBuilder().header("Authorization", "Bearer " + token).build();
                        }
                        Response res = chain.proceed(req);
                        // Token hết hạn / không hợp lệ -> đăng xuất và về màn hình đăng nhập
                        if (res.code() == 401 && token != null) {
                            session.clear();
                            new Handler(Looper.getMainLooper()).post(() -> {
                                Toast.makeText(app, R.string.session_expired, Toast.LENGTH_LONG).show();
                                Intent i = new Intent(app, LoginActivity.class);
                                i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
                                app.startActivity(i);
                            });
                        }
                        return res;
                    })
                    .addInterceptor(logging)
                    .build();

            service = new Retrofit.Builder()
                    .baseUrl(BuildConfig.BASE_URL)
                    .client(http)
                    .addConverterFactory(GsonConverterFactory.create())
                    .build()
                    .create(ApiService.class);
        }
        return service;
    }
}
