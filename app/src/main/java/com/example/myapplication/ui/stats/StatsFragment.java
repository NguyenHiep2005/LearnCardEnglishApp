package com.example.myapplication.ui.stats;

import android.os.Bundle;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;

import com.example.myapplication.R;
import com.example.myapplication.ui.common.UiUtils;
import com.example.myapplication.ui.home.HomeFragment;
import com.google.android.material.progressindicator.CircularProgressIndicator;

import java.util.List;

/** Thống kê: vẽ StatsViewModel.StatsState (streak, biểu đồ 7 ngày, tỷ lệ nhớ). */
public class StatsFragment extends Fragment {

    private StatsViewModel vm;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_stats, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View v, @Nullable Bundle savedInstanceState) {
        vm = new ViewModelProvider(this).get(StatsViewModel.class);
        UiUtils.applyInsets(v.findViewById(R.id.content), true, false);
        vm.getState().observe(getViewLifecycleOwner(), s -> render(v, s));
        vm.getMessage().observe(getViewLifecycleOwner(), e -> {
            String m = e.consume();
            if (m != null) Toast.makeText(requireContext(), m, Toast.LENGTH_LONG).show();
        });
    }

    @Override
    public void onResume() {
        super.onResume();
        vm.load();
    }

    private void render(View v, StatsViewModel.StatsState s) {
        ((TextView) v.findViewById(R.id.tvStreak)).setText(getString(R.string.streak_title, s.streak));
        ((TextView) v.findViewById(R.id.tvBest)).setText(getString(R.string.streak_best, s.best));
        ((TextView) v.findViewById(R.id.tvTotal)).setText(String.valueOf(s.totalReviews));
        ((TextView) v.findViewById(R.id.tvAvg)).setText(String.valueOf(s.avgPerDay));

        CircularProgressIndicator ring = v.findViewById(R.id.ring);
        ring.setProgress(s.retentionPercent == null ? 0 : s.retentionPercent);
        ((TextView) v.findViewById(R.id.tvRetention)).setText(
                s.retentionPercent == null ? "–" : s.retentionPercent + "%");

        HomeFragment.bindTile(v.findViewById(R.id.lgNew), s.learned, R.string.state_learned, R.color.teal);
        HomeFragment.bindTile(v.findViewById(R.id.lgLearning), s.due, R.string.state_due, R.color.coral);
        HomeFragment.bindTile(v.findViewById(R.id.lgMastered), s.deckCount, R.string.my_decks, R.color.violet);

        buildWeekDots(v.findViewById(R.id.weekDots), s.days);
        buildBars(v.findViewById(R.id.bars), s.days, s.maxCount);
    }

    /** 7 vòng tròn trong thẻ streak: ngày có ôn bài có nền trắng. */
    private void buildWeekDots(LinearLayout row, List<StatsViewModel.DayBar> days) {
        row.removeAllViews();
        for (int i = 0; i < days.size(); i++) {
            StatsViewModel.DayBar d = days.get(i);
            TextView dot = new TextView(requireContext());
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, UiUtils.dp(row, 34), 1);
            if (i > 0) lp.setMarginStart(UiUtils.dp(row, 6));
            dot.setLayoutParams(lp);
            dot.setGravity(Gravity.CENTER);
            dot.setText(d.label);
            dot.setTextSize(12);
            boolean studied = d.count > 0;
            dot.setBackgroundResource(R.drawable.bg_pill);
            dot.setBackgroundTintList(ContextCompat.getColorStateList(requireContext(),
                    studied ? R.color.white : R.color.white_20));
            dot.setTextColor(ContextCompat.getColor(requireContext(),
                    studied ? R.color.coral_dark : R.color.white));
            row.addView(dot);
        }
    }

    /** Biểu đồ cột vẽ bằng View, không cần thư viện ngoài. */
    private void buildBars(LinearLayout container, List<StatsViewModel.DayBar> days, int max) {
        container.removeAllViews();
        int maxH = UiUtils.dp(container, 120);
        for (StatsViewModel.DayBar d : days) {
            LinearLayout col = new LinearLayout(requireContext());
            col.setOrientation(LinearLayout.VERTICAL);
            col.setGravity(Gravity.CENTER_HORIZONTAL | Gravity.BOTTOM);
            col.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1));

            TextView value = new TextView(requireContext());
            value.setText(d.count > 0 ? String.valueOf(d.count) : "");
            value.setTextSize(11);
            value.setTextColor(ContextCompat.getColor(requireContext(), R.color.ink_2));
            col.addView(value);

            View bar = new View(requireContext());
            int h = Math.max(UiUtils.dp(container, 6), d.count * maxH / max);
            LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(UiUtils.dp(container, 22), h);
            blp.topMargin = UiUtils.dp(container, 4);
            bar.setLayoutParams(blp);
            bar.setBackgroundResource(R.drawable.bg_rounded_12);
            int color = d.count == 0 ? R.color.line : (d.isToday ? R.color.coral : R.color.violet);
            bar.setBackgroundTintList(ContextCompat.getColorStateList(requireContext(), color));
            col.addView(bar);

            TextView label = new TextView(requireContext());
            label.setText(d.label);
            label.setTextSize(12);
            label.setPadding(0, UiUtils.dp(container, 6), 0, 0);
            label.setTextColor(ContextCompat.getColor(requireContext(), d.isToday ? R.color.ink : R.color.ink_3));
            col.addView(label);

            container.addView(col);
        }
    }
}
