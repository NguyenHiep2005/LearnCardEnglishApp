package com.example.myapplication.ui.study;

import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AppCompatActivity;
import androidx.lifecycle.ViewModelProvider;

import com.example.myapplication.R;
import com.example.myapplication.data.model.Dtos.StudyCard;
import com.example.myapplication.ui.common.Speaker;
import com.example.myapplication.ui.common.UiUtils;
import com.google.android.material.progressindicator.LinearProgressIndicator;


/**
 * Màn ôn tập: chỉ vẽ theo StudyViewModel.State và chuyển thao tác cho ViewModel.
 * Hiệu ứng lật thẻ và phát âm (Speaker) là việc của giao diện nên nằm ở đây.
 */
public class StudyActivity extends AppCompatActivity {

    private static final String EXTRA_DECK_ID = "deck_id";
    private static final int[] RATE_IDS = {R.id.rateAgain, R.id.rateHard, R.id.rateGood, R.id.rateEasy};
    private static final int[] RATE_SUB_IDS = {R.id.subAgain, R.id.subHard, R.id.subGood, R.id.subEasy};

    public static void open(Context ctx, int deckId) {
        ctx.startActivity(new Intent(ctx, StudyActivity.class).putExtra(EXTRA_DECK_ID, deckId));
    }

    public static void openAllDue(Context ctx) {
        ctx.startActivity(new Intent(ctx, StudyActivity.class));
    }

    private StudyViewModel vm;
    private View cardFront, cardBack, btnShow, ratingRow, sessionView, doneView, loading;
    private TextView tvCounter, tvWord, tvPhonetic, tvBackWord, tvMeaning, tvExample;
    private LinearProgressIndicator progress;
    private Speaker speaker;
    /** Thẻ và mặt đang hiển thị, để biết khi nào cần chạy hiệu ứng lật. */
    private int shownCardId = -1;
    private int shownPosition = -1;
    private boolean shownFlipped = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_study);
        UiUtils.applyInsets(findViewById(R.id.root), true, true);

        cardFront = findViewById(R.id.cardFront);
        cardBack = findViewById(R.id.cardBack);
        btnShow = findViewById(R.id.btnShowAnswer);
        ratingRow = findViewById(R.id.ratingRow);
        sessionView = findViewById(R.id.session);
        doneView = findViewById(R.id.done);
        loading = findViewById(R.id.loading);
        tvCounter = findViewById(R.id.tvCounter);
        tvWord = findViewById(R.id.tvWord);
        tvPhonetic = findViewById(R.id.tvPhonetic);
        tvBackWord = findViewById(R.id.tvBackWord);
        tvMeaning = findViewById(R.id.tvMeaning);
        tvExample = findViewById(R.id.tvExample);
        progress = findViewById(R.id.progress);

        float distance = 8000 * getResources().getDisplayMetrics().density;
        cardFront.setCameraDistance(distance);
        cardBack.setCameraDistance(distance);

        vm = new ViewModelProvider(this).get(StudyViewModel.class);

        findViewById(R.id.btnClose).setOnClickListener(v -> finish());
        findViewById(R.id.flipArea).setOnClickListener(v -> vm.flip());
        btnShow.setOnClickListener(v -> vm.flip());
        findViewById(R.id.btnSpeak).setOnClickListener(v -> speak());
        for (int i = 0; i < RATE_IDS.length; i++) {
            String rating = StudyViewModel.RATINGS[i];
            findViewById(RATE_IDS[i]).setOnClickListener(v -> vm.rate(rating));
        }
        findViewById(R.id.btnHome).setOnClickListener(v -> finish());
        findViewById(R.id.btnAgain).setOnClickListener(v -> vm.restart());

        speaker = new Speaker(this, this);

        vm.getState().observe(this, this::render);
        vm.getFatal().observe(this, e -> {
            String m = e.consume();
            if (m == null) return;
            Toast.makeText(this, m, Toast.LENGTH_LONG).show();
            finish();
        });
        vm.getMessage().observe(this, e -> {
            String m = e.consume();
            if (m != null) Toast.makeText(this, m, Toast.LENGTH_LONG).show();
        });
        vm.start(getIntent().getIntExtra(EXTRA_DECK_ID, StudyViewModel.ALL_DUE));
    }

    private void render(StudyViewModel.State s) {
        loading.setVisibility(s.phase == StudyViewModel.Phase.LOADING ? View.VISIBLE : View.GONE);
        sessionView.setVisibility(s.phase == StudyViewModel.Phase.CARD ? View.VISIBLE : View.GONE);
        boolean finished = s.phase == StudyViewModel.Phase.DONE || s.phase == StudyViewModel.Phase.EMPTY;
        doneView.setVisibility(finished ? View.VISIBLE : View.GONE);

        if (finished) {
            boolean empty = s.phase == StudyViewModel.Phase.EMPTY;
            progress.setMax(1);
            progress.setProgressCompat(1, true);
            tvCounter.setText("");
            ((TextView) findViewById(R.id.tvDoneTitle)).setText(empty ? R.string.nothing_title : R.string.done_title);
            ((TextView) findViewById(R.id.tvDoneBody)).setText(empty
                    ? getString(R.string.nothing_body)
                    : getString(R.string.done_body, s.reviewed, s.good, s.again));
            findViewById(R.id.btnAgain).setVisibility(empty ? View.GONE : View.VISIBLE);
            shownCardId = -1;
            return;
        }
        if (s.phase != StudyViewModel.Phase.CARD) return;

        tvCounter.setText((s.position + 1) + "/" + s.total);
        progress.setMax(s.total);
        progress.setProgressCompat(s.position, true);

        boolean newCard = s.card.id != shownCardId || s.position != shownPosition;
        if (newCard) {
            bindCard(s.card);
            showFace(s.flipped, false);
        } else if (s.flipped && !shownFlipped) {
            showFace(true, true); // người dùng vừa lật -> chạy hiệu ứng
        }
        shownCardId = s.card.id;
        shownPosition = s.position;
        shownFlipped = s.flipped;

        btnShow.setVisibility(s.flipped ? View.GONE : View.VISIBLE);
        ratingRow.setVisibility(s.flipped ? View.VISIBLE : View.GONE);
        for (int i = 0; i < RATE_IDS.length; i++) {
            findViewById(RATE_IDS[i]).setEnabled(!s.sending);
            int days = s.intervals[i];
            ((TextView) findViewById(RATE_SUB_IDS[i])).setText(
                    days == 0 ? getString(R.string.interval_today) : getString(R.string.interval_days, days));
        }
        ratingRow.setAlpha(s.sending ? 0.5f : 1f);
    }

    private void bindCard(StudyCard c) {
        tvWord.setText(c.word);
        tvPhonetic.setText(c.phonetic == null ? "" : c.phonetic);
        tvBackWord.setText(c.word);
        tvMeaning.setText(c.meaning);
        tvExample.setText(c.example == null || c.example.isEmpty() ? "" : "“" + c.example + "”");
    }

    /** Hiện mặt trước/sau; animate = lật theo trục Y (trước quay tới 90°, sau quay từ -90° về 0). */
    private void showFace(boolean back, boolean animate) {
        cardFront.animate().cancel();
        cardBack.animate().cancel();
        if (!animate) {
            cardFront.setRotationY(0);
            cardBack.setRotationY(0);
            cardFront.setVisibility(back ? View.INVISIBLE : View.VISIBLE);
            cardBack.setVisibility(back ? View.VISIBLE : View.INVISIBLE);
            return;
        }
        cardFront.animate().rotationY(90).setDuration(160).withEndAction(() -> {
            cardFront.setVisibility(View.INVISIBLE);
            cardBack.setRotationY(-90);
            cardBack.setVisibility(View.VISIBLE);
            cardBack.animate().rotationY(0).setDuration(160).start();
        }).start();
    }

    private void speak() {
        StudyViewModel.State s = vm.getState().getValue();
        if (s != null && s.card != null) speaker.speak(s.card.word);
    }

}
