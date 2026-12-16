package com.example.myapplication.ui.stats;

import android.app.Application;

import androidx.annotation.NonNull;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import com.example.myapplication.R;
import com.example.myapplication.data.model.Dtos.DailyCount;
import com.example.myapplication.data.model.Dtos.StatsOut;
import com.example.myapplication.ui.common.BaseViewModel;

import java.text.ParseException;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;
import java.util.Locale;

/** Thống kê: chuyển StatsOut thành dữ liệu sẵn để vẽ (nhãn ngày, %, trung bình). */
public class StatsViewModel extends BaseViewModel {

    private static final String[] DAYS = {"CN", "T2", "T3", "T4", "T5", "T6", "T7"};

    public static class DayBar {
        public final String label;
        public final int count;
        public final boolean isToday;

        DayBar(String label, int count, boolean isToday) {
            this.label = label; this.count = count; this.isToday = isToday;
        }
    }

    public static class StatsState {
        public int streak, best, totalReviews, avgPerDay, learned, due, deckCount;
        /** null = chưa ôn lần nào trong 30 ngày. */
        public Integer retentionPercent;
        /** 7 ngày gần nhất, phần tử cuối là hôm nay. */
        public final List<DayBar> days = new ArrayList<>();
        public int maxCount = 1;
    }

    private final MutableLiveData<StatsState> state = new MutableLiveData<>();

    public StatsViewModel(@NonNull Application app) { super(app); }

    public LiveData<StatsState> getState() { return state; }

    public void load() {
        run(repo.stats(), r -> {
            if (r.isSuccess()) state.setValue(toState(r.data));
            else toast(r.error);
        });
    }

    private StatsState toState(StatsOut s) {
        StatsState st = new StatsState();
        st.streak = s.currentStreak;
        st.best = s.longestStreak;
        st.totalReviews = s.totalReviews;
        st.learned = s.cardsLearned;
        st.due = s.cardsDueToday;
        st.deckCount = s.deckCount;
        st.retentionPercent = s.retentionRate == null ? null : (int) Math.round(s.retentionRate * 100);

        int week = 0;
        int last = s.last7Days.size() - 1;
        for (int i = 0; i <= last; i++) {
            DailyCount d = s.last7Days.get(i);
            week += d.count;
            st.maxCount = Math.max(st.maxCount, d.count);
            boolean today = i == last;
            st.days.add(new DayBar(today ? str(R.string.today) : dayLabel(d.date), d.count, today));
        }
        st.avgPerDay = Math.round(week / 7f);
        return st;
    }

    /** "2026-12-16" -> "T4" */
    private static String dayLabel(String isoDate) {
        try {
            Calendar c = Calendar.getInstance();
            c.setTime(new SimpleDateFormat("yyyy-MM-dd", Locale.US).parse(isoDate));
            return DAYS[c.get(Calendar.DAY_OF_WEEK) - 1];
        } catch (ParseException e) {
            return "";
        }
    }
}
