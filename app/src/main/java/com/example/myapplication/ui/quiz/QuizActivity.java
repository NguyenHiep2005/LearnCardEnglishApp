package com.example.myapplication.ui.quiz;

import android.content.Context;
import android.content.Intent;
import android.content.res.ColorStateList;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.View;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.annotation.ColorRes;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.lifecycle.ViewModelProvider;

import com.example.myapplication.R;
import com.example.myapplication.ui.common.Speaker;
import com.example.myapplication.ui.common.UiUtils;
import com.example.myapplication.ui.quiz.QuizGenerator.Question;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.progressindicator.LinearProgressIndicator;

/** Màn trắc nghiệm: chỉ vẽ theo QuizViewModel.State và chuyển thao tác cho ViewModel. */
public class QuizActivity extends AppCompatActivity {

    private static final String EXTRA_DECK_ID = "deck_id";
    private static final int[] OPTION_IDS = {R.id.opt0, R.id.opt1, R.id.opt2, R.id.opt3};

    public static void open(Context ctx, int deckId) {
        ctx.startActivity(new Intent(ctx, QuizActivity.class).putExtra(EXTRA_DECK_ID, deckId));
    }

    private QuizViewModel vm;
    private Speaker speaker;
    private final MaterialButton[] options = new MaterialButton[OPTION_IDS.length];
    private View loading, session, done, btnSpeak;
    private MaterialButton btnNext;
    private TextView tvAsk, tvPrompt, tvPhonetic, tvScore;
    private LinearProgressIndicator progress;
    /** Câu đang hiển thị: đổi câu thì cuộn lên đầu. */
    private Question shown;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_quiz);
        UiUtils.applyInsets(findViewById(R.id.root), true, true);
        speaker = new Speaker(this, this);

        loading = findViewById(R.id.loading);
        session = findViewById(R.id.session);
        done = findViewById(R.id.done);
        btnSpeak = findViewById(R.id.btnSpeak);
        btnNext = findViewById(R.id.btnNext);
        tvAsk = findViewById(R.id.tvAsk);
        tvPrompt = findViewById(R.id.tvPrompt);
        tvPhonetic = findViewById(R.id.tvPhonetic);
        tvScore = findViewById(R.id.tvScore);
        progress = findViewById(R.id.progress);

        vm = new ViewModelProvider(this).get(QuizViewModel.class);
        for (int i = 0; i < OPTION_IDS.length; i++) {
            int option = i;
            options[i] = findViewById(OPTION_IDS[i]);
            options[i].setOnClickListener(v -> vm.answer(option));
        }
        findViewById(R.id.btnClose).setOnClickListener(v -> finish());
        findViewById(R.id.btnFinish).setOnClickListener(v -> finish());
        findViewById(R.id.btnRetry).setOnClickListener(v -> vm.restart());
        btnNext.setOnClickListener(v -> vm.next());
        btnSpeak.setOnClickListener(v -> { if (shown != null) speaker.speak(shown.card.word); });

        vm.getState().observe(this, this::render);
        vm.getClose().observe(this, e -> { if (e.consume() != null) finish(); });
        vm.getMessage().observe(this, e -> {
            String m = e.consume();
            if (m != null) Toast.makeText(this, m, Toast.LENGTH_LONG).show();
        });
        vm.start(getIntent().getIntExtra(EXTRA_DECK_ID, -1));
    }

    private void render(QuizViewModel.State s) {
        loading.setVisibility(s.loading ? View.VISIBLE : View.GONE);
        session.setVisibility(!s.loading && !s.finished ? View.VISIBLE : View.GONE);
        done.setVisibility(s.finished ? View.VISIBLE : View.GONE);
        tvScore.setVisibility(s.loading ? View.INVISIBLE : View.VISIBLE);
        tvScore.setText(getString(R.string.quiz_score, s.score));
        progress.setMax(Math.max(1, s.total));
        int answeredCount = s.index + (s.answered() ? 1 : 0);
        progress.setProgressCompat(s.finished ? s.total : answeredCount, true);

        if (s.finished) renderResult(s);
        else if (s.question != null) renderQuestion(s);
    }

    private void renderQuestion(QuizViewModel.State s) {
        Question q = s.question;
        if (q != shown) {
            shown = q;
            session.scrollTo(0, 0);
        }
        tvAsk.setText(q.askMeaning ? R.string.quiz_ask_meaning : R.string.quiz_ask_word);
        tvPrompt.setText(q.prompt());
        // Hiện phiên âm / nút đọc chỉ khi đề là từ tiếng Anh (không lộ đáp án)
        boolean showWord = q.askMeaning;
        String phon = q.card.phonetic;
        tvPhonetic.setVisibility(showWord && !TextUtils.isEmpty(phon) ? View.VISIBLE : View.GONE);
        tvPhonetic.setText(phon);
        btnSpeak.setVisibility(showWord || s.answered() ? View.VISIBLE : View.GONE);

        for (int i = 0; i < options.length; i++) {
            MaterialButton b = options[i];
            boolean exists = i < q.options.size();
            b.setVisibility(exists ? View.VISIBLE : View.GONE);
            if (!exists) continue;
            b.setText(q.options.get(i));
            b.setEnabled(!s.answered());
            if (s.answered() && i == q.correctIndex) paint(b, R.color.teal_soft, R.color.teal);
            else if (s.answered() && i == s.selected) paint(b, R.color.rose_soft, R.color.rose);
            else paint(b, R.color.surface, R.color.line);
        }
        btnNext.setVisibility(s.answered() ? View.VISIBLE : View.INVISIBLE);
        btnNext.setText(s.index + 1 >= s.total ? R.string.quiz_see_result : R.string.quiz_next);
    }

    private void paint(MaterialButton b, @ColorRes int bg, @ColorRes int stroke) {
        b.setBackgroundTintList(ColorStateList.valueOf(ContextCompat.getColor(this, bg)));
        b.setStrokeColor(ColorStateList.valueOf(ContextCompat.getColor(this, stroke)));
        // Nút bị vô hiệu hóa sẽ làm mờ chữ; giữ màu chữ rõ để đọc lại đáp án
        b.setTextColor(ContextCompat.getColor(this, R.color.ink));
    }

    private void renderResult(QuizViewModel.State s) {
        shown = null;
        int percent = s.total == 0 ? 0 : Math.round(100f * s.score / s.total);
        ((TextView) findViewById(R.id.tvResultPercent)).setText(percent + "%");
        ((TextView) findViewById(R.id.tvResultTitle)).setText(percent >= 90 ? R.string.quiz_result_great
                : percent >= 60 ? R.string.quiz_result_good : R.string.quiz_result_try);
        ((TextView) findViewById(R.id.tvResultBody)).setText(getString(R.string.quiz_result_body, s.score, s.total));

        StringBuilder sb = new StringBuilder();
        for (Question q : s.wrong) {
            if (sb.length() > 0) sb.append('\n');
            sb.append(getString(R.string.quiz_wrong_item, q.card.word, q.card.meaning));
        }
        boolean anyWrong = !s.wrong.isEmpty();
        findViewById(R.id.tvWrongTitle).setVisibility(anyWrong ? View.VISIBLE : View.GONE);
        TextView list = findViewById(R.id.tvWrongList);
        list.setVisibility(anyWrong ? View.VISIBLE : View.GONE);
        list.setText(sb);
    }
}
