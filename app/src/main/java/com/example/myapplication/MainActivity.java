package com.example.myapplication;

import android.os.Bundle;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AppCompatActivity;
import androidx.fragment.app.Fragment;

import com.example.myapplication.data.SessionManager;
import com.example.myapplication.reminder.ReminderScheduler;
import com.example.myapplication.ui.common.UiUtils;
import android.Manifest;
import androidx.activity.result.contract.ActivityResultContracts;
import com.example.myapplication.ui.home.HomeFragment;
import com.example.myapplication.ui.library.LibraryFragment;
import com.example.myapplication.ui.profile.ProfileFragment;
import com.example.myapplication.ui.stats.StatsFragment;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.google.android.material.navigation.NavigationBarView;
import com.google.android.material.navigationrail.NavigationRailView;

/**
 * Màn hình chính chứa 4 tab: Trang chủ, Thư viện, Thống kê, Cá nhân.
 * Dọc: thanh điều hướng dưới đáy. Ngang (layout-land): thanh điều hướng dọc (rail) bên trái.
 */
public class MainActivity extends AppCompatActivity {

    private NavigationBarView nav;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_main);

        nav = findViewById(R.id.nav);
        if (nav instanceof NavigationRailView) setupRailInsets();
        nav.setOnItemSelectedListener(item -> {
            int id = item.getItemId();
            Fragment f;
            if (id == R.id.nav_library) f = new LibraryFragment();
            else if (id == R.id.nav_stats) f = new StatsFragment();
            else if (id == R.id.nav_profile) f = new ProfileFragment();
            else f = new HomeFragment();
            updateStatusBar(id);
            getSupportFragmentManager().beginTransaction()
                    .setCustomAnimations(android.R.anim.fade_in, android.R.anim.fade_out)
                    .replace(R.id.container, f)
                    .commit();
            return true;
        });
        if (savedInstanceState == null) {
            nav.setSelectedItemId(R.id.nav_home);
            setupReminder();
        }
    }

    /** Đặt lịch nhắc học; lần đầu vào app (Android 13+) thì xin quyền hiện thông báo. */
    private void setupReminder() {
        ReminderScheduler.sync(this);
        if (SessionManager.get(this).reminderOn() && !ReminderScheduler.hasPermission(this)) {
            registerForActivityResult(new ActivityResultContracts.RequestPermission(), granted -> { })
                    .launch(Manifest.permission.POST_NOTIFICATIONS);
        }
    }

    /**
     * Rail nằm sát mép trái nên nhận phần khuyết camera / thanh hệ thống bên trái;
     * nội dung bên phải rail thì không cần chừa lề trái nữa.
     */
    private void setupRailInsets() {
        int types = WindowInsetsCompat.Type.systemBars() | WindowInsetsCompat.Type.displayCutout();
        ViewCompat.setOnApplyWindowInsetsListener(nav, (v, insets) -> {
            Insets b = insets.getInsets(types);
            v.setPadding(b.left, b.top, 0, b.bottom);
            return insets;
        });
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.container), (v, insets) -> {
            Insets sys = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            Insets cut = insets.getInsets(WindowInsetsCompat.Type.displayCutout());
            return new WindowInsetsCompat.Builder(insets)
                    .setInsets(WindowInsetsCompat.Type.systemBars(),
                            Insets.of(0, sys.top, sys.right, sys.bottom))
                    .setInsets(WindowInsetsCompat.Type.displayCutout(),
                            Insets.of(0, cut.top, cut.right, cut.bottom))
                    .build();
        });
    }

    @Override
    protected void onPostCreate(Bundle savedInstanceState) {
        super.onPostCreate(savedInstanceState);
        updateStatusBar(nav.getSelectedItemId()); // tab đã được khôi phục ở bước này
    }

    /** Trang chủ và Cá nhân có header tím -> chữ thanh trạng thái màu trắng. */
    private void updateStatusBar(int tabId) {
        UiUtils.lightStatusBar(this, tabId == R.id.nav_library || tabId == R.id.nav_stats);
    }

    /** Cho phép fragment chuyển tab (vd. "Xem tất cả" -> Thư viện). */
    public void selectTab(int menuId) {
        nav.setSelectedItemId(menuId);
    }
}
