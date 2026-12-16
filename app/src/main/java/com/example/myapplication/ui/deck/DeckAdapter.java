package com.example.myapplication.ui.deck;

import android.content.res.ColorStateList;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.LayoutRes;
import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.RecyclerView;

import com.example.myapplication.R;
import com.example.myapplication.data.model.Dtos.DeckOut;
import com.example.myapplication.ui.common.DeckColors;
import com.google.android.material.card.MaterialCardView;
import com.google.android.material.progressindicator.LinearProgressIndicator;

import java.util.ArrayList;
import java.util.List;

/** Adapter bộ thẻ, dùng chung cho dạng cuộn ngang (Trang chủ) và lưới (Thư viện). */
public class DeckAdapter extends RecyclerView.Adapter<DeckAdapter.VH> {

    public interface OnDeckClick { void onClick(DeckOut deck); }

    private List<DeckOut> items = new ArrayList<>();
    @LayoutRes private final int layoutRes;
    private final OnDeckClick listener;

    public DeckAdapter(@LayoutRes int layoutRes, OnDeckClick listener) {
        this.layoutRes = layoutRes;
        this.listener = listener;
    }

    public void submit(List<DeckOut> newItems) {
        items = newItems == null ? new ArrayList<>() : newItems;
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        return new VH(LayoutInflater.from(parent.getContext()).inflate(layoutRes, parent, false));
    }

    @Override
    public void onBindViewHolder(@NonNull VH h, int position) {
        DeckOut d = items.get(position);
        var ctx = h.itemView.getContext();
        int color = ContextCompat.getColor(ctx, DeckColors.color(d.id));
        int soft = ContextCompat.getColor(ctx, DeckColors.soft(d.id));

        h.title.setText(d.title);
        h.initial.setText(d.initial());
        h.count.setText(d.isOwner
                ? ctx.getString(R.string.deck_cards_count, d.cardCount)
                : ctx.getString(R.string.deck_cards_by, d.cardCount, d.ownerName));
        h.percent.setText(d.progress() + "%");
        h.progress.setProgress(d.progress());

        if (h.band != null) {
            // Dạng lưới: dải màu nhạt phía trên, chữ cái màu đậm
            h.band.setBackgroundTintList(ColorStateList.valueOf(soft));
            h.initial.setTextColor(color);
            h.progress.setIndicatorColor(color);
            h.progress.setTrackColor(soft);
        } else {
            // Dạng cuộn ngang: nền thẻ màu đậm
            h.initial.setBackgroundTintList(ColorStateList.valueOf(0x33FFFFFF));
            ((MaterialCardView) h.itemView).setCardBackgroundColor(color);
        }
        if (h.due != null) {
            h.due.setVisibility(d.dueCount > 0 ? View.VISIBLE : View.GONE);
            h.due.setText(ctx.getString(R.string.deck_due, d.dueCount));
        }
        if (h.publicBadge != null) {
            h.publicBadge.setVisibility(d.isPublic ? View.VISIBLE : View.GONE);
        }
        h.itemView.setOnClickListener(v -> listener.onClick(d));
    }

    @Override
    public int getItemCount() { return items.size(); }

    static class VH extends RecyclerView.ViewHolder {
        final TextView title, initial, count, percent, due, publicBadge;
        final LinearProgressIndicator progress;
        final View band;

        VH(View v) {
            super(v);
            title = v.findViewById(R.id.tvTitle);
            initial = v.findViewById(R.id.tvInitial);
            count = v.findViewById(R.id.tvCount);
            percent = v.findViewById(R.id.tvPercent);
            due = v.findViewById(R.id.tvDue);
            publicBadge = v.findViewById(R.id.tvPublic);
            progress = v.findViewById(R.id.pbDeck);
            band = v.findViewById(R.id.band);
        }
    }
}
