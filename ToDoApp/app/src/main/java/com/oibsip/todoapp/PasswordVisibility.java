package com.oibsip.todoapp;

import android.content.Context;
import android.graphics.drawable.Drawable;
import android.text.method.PasswordTransformationMethod;
import android.view.MotionEvent;
import android.widget.EditText;

final class PasswordVisibility {

    private PasswordVisibility() {
    }

    static void attach(final EditText field, final Context context) {
        final Drawable shown = context.getResources().getDrawable(R.drawable.ic_visibility, null);
        final Drawable hidden = context.getResources().getDrawable(R.drawable.ic_visibility_off, null);
        final boolean[] visible = {false};

        field.setCompoundDrawablesWithIntrinsicBounds(null, null, shown, null);
        field.setContentDescription(context.getString(R.string.password_hidden_desc));

        field.setOnTouchListener((view, event) -> {
            if (event.getAction() != MotionEvent.ACTION_UP) {
                return false;
            }
            Drawable[] drawables = field.getCompoundDrawables();
            Drawable end = drawables.length > 2 ? drawables[2] : null;
            if (end == null || event.getX() < field.getWidth() - field.getTotalPaddingRight()) {
                return false;
            }
            visible[0] = !visible[0];
            if (visible[0]) {
                field.setTransformationMethod(null);
                field.setCompoundDrawablesWithIntrinsicBounds(null, null, hidden, null);
                field.setContentDescription(context.getString(R.string.password_visible_desc));
            } else {
                field.setTransformationMethod(new PasswordTransformationMethod());
                field.setCompoundDrawablesWithIntrinsicBounds(null, null, shown, null);
                field.setContentDescription(context.getString(R.string.password_hidden_desc));
            }
            field.setSelection(field.getText().length());
            return true;
        });
    }
}
