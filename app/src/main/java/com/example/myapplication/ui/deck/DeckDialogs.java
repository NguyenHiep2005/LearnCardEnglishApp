package com.example.myapplication.ui.deck;

import android.content.Context;
import android.content.DialogInterface;
import android.view.LayoutInflater;
import android.view.View;

import androidx.annotation.Nullable;

import com.example.myapplication.R;
import com.example.myapplication.data.model.Dtos.DeckOut;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.materialswitch.MaterialSwitch;
import com.google.android.material.textfield.TextInputLayout;

/** Hộp thoại nhập thông tin bộ thẻ. Chỉ là giao diện: dữ liệu trả qua callback cho ViewModel xử lý. */
public final class DeckDialogs {
    private DeckDialogs() {}

    public interface OnSubmit { void onSubmit(String title, String description, boolean isPublic); }

    /** existing = null để tạo mới. */
    public static void showDeckForm(Context ctx, @Nullable DeckOut existing, OnSubmit onSubmit) {
        View form = LayoutInflater.from(ctx).inflate(R.layout.dialog_new_deck, null);
        TextInputLayout tilName = form.findViewById(R.id.tilDeckName);
        TextInputLayout tilDesc = form.findViewById(R.id.tilDeckDesc);
        MaterialSwitch swPublic = form.findViewById(R.id.swPublic);
        if (existing != null) {
            tilName.getEditText().setText(existing.title);
            tilDesc.getEditText().setText(existing.description);
            swPublic.setChecked(existing.isPublic);
        }

        var dialog = new MaterialAlertDialogBuilder(ctx)
                .setTitle(existing == null ? R.string.new_deck : R.string.edit_deck)
                .setView(form)
                .setNegativeButton(R.string.cancel, null)
                .setPositiveButton(existing == null ? R.string.create : R.string.save, null)
                .create();
        dialog.setOnShowListener(d -> dialog.getButton(DialogInterface.BUTTON_POSITIVE).setOnClickListener(b -> {
            String name = tilName.getEditText().getText().toString().trim();
            if (name.isEmpty()) {
                tilName.setError(ctx.getString(R.string.err_required));
                return;
            }
            dialog.dismiss();
            onSubmit.onSubmit(name, tilDesc.getEditText().getText().toString().trim(), swPublic.isChecked());
        }));
        dialog.show();
    }
}
