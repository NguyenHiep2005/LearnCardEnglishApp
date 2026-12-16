package com.example.myapplication.ui.profile;

import android.content.DialogInterface;
import android.content.Intent;
import android.os.Bundle;
import android.text.InputType;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AlertDialog;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;

import com.example.myapplication.R;
import com.example.myapplication.ui.auth.LoginActivity;
import com.example.myapplication.data.model.Accent;
import com.example.myapplication.reminder.ReminderScheduler;
import com.example.myapplication.ui.common.Speaker;
import com.example.myapplication.ui.common.UiUtils;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.materialswitch.MaterialSwitch;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;

public class ProfileFragment extends Fragment {

    private ProfileViewModel vm;
    private Speaker speaker;
    /** Hộp thoại đổi mật khẩu đang mở (để hiện lỗi / đóng khi thành công). */
    private AlertDialog passwordDialog;
    private TextInputLayout tilOldPw, tilNewPw;
    private MaterialSwitch swReminder;

    /** Xin quyền thông báo (Android 13+) khi bật nhắc học; bị từ chối thì tắt công tắc. */
    private final ActivityResultLauncher<String> notifPermission =
            registerForActivityResult(new ActivityResultContracts.RequestPermission(), granted -> {
                if (granted) return;
                if (swReminder != null) swReminder.setChecked(false);
                Toast.makeText(requireContext(), R.string.reminder_permission_denied, Toast.LENGTH_LONG).show();
            });

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_profile, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View v, @Nullable Bundle savedInstanceState) {
        vm = new ViewModelProvider(this).get(ProfileViewModel.class);
        speaker = new Speaker(requireContext(), getViewLifecycleOwner());
        UiUtils.applyInsets(v.findViewById(R.id.header), true, false);

        vm.getName().observe(getViewLifecycleOwner(), name -> {
            ((TextView) v.findViewById(R.id.tvAvatar)).setText(name.isEmpty() ? "?" : name.substring(0, 1).toUpperCase());
            ((TextView) v.findViewById(R.id.tvName)).setText(name);
        });
        vm.getEmail().observe(getViewLifecycleOwner(), e -> ((TextView) v.findViewById(R.id.tvEmail)).setText(e));
        vm.getStats().observe(getViewLifecycleOwner(), s -> {
            ((TextView) v.findViewById(R.id.tvDecks)).setText(String.valueOf(s.deckCount));
            ((TextView) v.findViewById(R.id.tvLearned)).setText(String.valueOf(s.cardsLearned));
            ((TextView) v.findViewById(R.id.tvBestStreak)).setText(String.valueOf(s.longestStreak));
        });
        TextView tvGoal = v.findViewById(R.id.tvGoal);
        vm.getDailyGoal().observe(getViewLifecycleOwner(), g -> tvGoal.setText(getString(R.string.goal_value, g)));

        v.findViewById(R.id.rowGoal).setOnClickListener(x -> pickGoal());

        swReminder = v.findViewById(R.id.swReminder);
        swReminder.setChecked(vm.reminderOn() && ReminderScheduler.hasPermission(requireContext()));
        swReminder.setOnCheckedChangeListener((b, on) -> {
            vm.setReminder(on);
            if (on && !ReminderScheduler.hasPermission(requireContext())) {
                notifPermission.launch(android.Manifest.permission.POST_NOTIFICATIONS);
            }
        });
        v.findViewById(R.id.rowReminder).setOnClickListener(x -> swReminder.toggle());

        MaterialSwitch swDark = v.findViewById(R.id.swDark);
        v.findViewById(R.id.rowDark).setOnClickListener(x -> swDark.toggle());
        swDark.setChecked(UiUtils.isNight(requireContext()));
        swDark.setOnCheckedChangeListener((b, on) -> vm.setDarkMode(on));
        TextView tvVoice = v.findViewById(R.id.tvVoice);
        vm.getAccent().observe(getViewLifecycleOwner(), a -> tvVoice.setText(a.name()));
        v.findViewById(R.id.rowVoice).setOnClickListener(x -> pickVoice());
        v.findViewById(R.id.btnEdit).setOnClickListener(x -> editName());
        v.findViewById(R.id.rowPassword).setOnClickListener(x -> changePassword());
        v.findViewById(R.id.btnLogout).setOnClickListener(x -> vm.logout());

        vm.getPasswordError().observe(getViewLifecycleOwner(), e -> {
            String m = e.consume();
            if (m == null || passwordDialog == null) return;
            (m.equals(getString(R.string.err_password_len)) ? tilNewPw : tilOldPw).setError(m);
        });
        vm.getPasswordChanged().observe(getViewLifecycleOwner(), e -> {
            if (e.consume() != null && passwordDialog != null) passwordDialog.dismiss();
        });
        vm.getMessage().observe(getViewLifecycleOwner(), e -> {
            String m = e.consume();
            if (m != null) Toast.makeText(requireContext(), m, Toast.LENGTH_LONG).show();
        });
        vm.getLoggedOut().observe(getViewLifecycleOwner(), e -> {
            if (e.consume() == null) return;
            Intent i = new Intent(requireContext(), LoginActivity.class);
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
            startActivity(i);
        });
    }

    @Override
    public void onResume() {
        super.onResume();
        vm.load();
    }

    /** Chọn giọng US/UK; chọn xong đọc thử một câu mẫu để nghe khác biệt. */
    private void pickVoice() {
        Accent[] options = Accent.values();
        String[] labels = {getString(R.string.voice_us), getString(R.string.voice_uk)};
        Accent current = vm.getAccent().getValue();
        new MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.voice)
                .setSingleChoiceItems(labels, current == null ? 0 : current.ordinal(), (d, which) -> {
                    vm.setAccent(options[which]);
                    speaker.speak(getString(R.string.voice_sample), options[which]);
                })
                .setPositiveButton(R.string.done, null)
                .show();
    }

    private void pickGoal() {
        int[] goals = ProfileViewModel.GOALS;
        String[] labels = new String[goals.length];
        int checked = 0;
        Integer current = vm.getDailyGoal().getValue();
        for (int i = 0; i < goals.length; i++) {
            labels[i] = getString(R.string.goal_option, goals[i]);
            if (current != null && goals[i] == current) checked = i;
        }
        new MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.daily_goal)
                .setSingleChoiceItems(labels, checked, (d, which) -> {
                    vm.setDailyGoal(goals[which]);
                    d.dismiss();
                })
                .show();
    }

    private void editName() {
        TextInputLayout til = field(R.string.hint_name, InputType.TYPE_TEXT_VARIATION_PERSON_NAME);
        til.getEditText().setText(vm.getName().getValue());
        new MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.edit_profile)
                .setView(wrap(til))
                .setNegativeButton(R.string.cancel, null)
                .setPositiveButton(R.string.save, (d, w) ->
                        vm.updateName(til.getEditText().getText().toString().trim()))
                .show();
    }

    private void changePassword() {
        tilOldPw = field(R.string.old_password, InputType.TYPE_TEXT_VARIATION_PASSWORD);
        tilNewPw = field(R.string.new_password, InputType.TYPE_TEXT_VARIATION_PASSWORD);
        passwordDialog = new MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.change_password)
                .setView(wrap(tilOldPw, tilNewPw))
                .setNegativeButton(R.string.cancel, null)
                .setPositiveButton(R.string.save, null)
                .create();
        passwordDialog.setOnShowListener(d -> passwordDialog.getButton(DialogInterface.BUTTON_POSITIVE)
                .setOnClickListener(b -> {
                    tilOldPw.setError(null);
                    tilNewPw.setError(null);
                    vm.changePassword(tilOldPw.getEditText().getText().toString(),
                            tilNewPw.getEditText().getText().toString());
                }));
        passwordDialog.setOnDismissListener(d -> passwordDialog = null);
        passwordDialog.show();
    }

    private TextInputLayout field(int hint, int variation) {
        TextInputLayout til = new TextInputLayout(requireContext());
        til.setHint(getString(hint));
        TextInputEditText et = new TextInputEditText(til.getContext());
        et.setInputType(InputType.TYPE_CLASS_TEXT | variation);
        til.addView(et);
        if (variation == InputType.TYPE_TEXT_VARIATION_PASSWORD) {
            til.setEndIconMode(TextInputLayout.END_ICON_PASSWORD_TOGGLE);
        }
        return til;
    }

    private View wrap(View... views) {
        LinearLayout box = new LinearLayout(requireContext());
        box.setOrientation(LinearLayout.VERTICAL);
        int pad = UiUtils.dp(requireView(), 24);
        box.setPadding(pad, UiUtils.dp(requireView(), 8), pad, 0);
        for (View view : views) {
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.bottomMargin = UiUtils.dp(requireView(), 12);
            box.addView(view, lp);
        }
        return box;
    }
}
