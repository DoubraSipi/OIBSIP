package com.oibsip.todoapp;

import android.app.Activity;
import android.app.DatePickerDialog;
import android.app.TimePickerDialog;
import android.content.Context;
import android.widget.DatePicker;
import android.widget.Toast;

import java.util.Calendar;
import java.util.Date;

/** Shared date/time picker and formatter for record reminders. */
public final class ReminderUi {

    public interface Callback {
        void onSelected(long timestamp);
    }

    private ReminderUi() {
    }

    public static void pick(Activity activity, long initial, Callback callback) {
        Calendar calendar = Calendar.getInstance();
        if (initial > 0) {
            calendar.setTimeInMillis(initial);
        }
        new DatePickerDialog(activity, (DatePicker view, int year, int month, int day) -> {
            Calendar selected = Calendar.getInstance();
            selected.set(year, month, day, calendar.get(Calendar.HOUR_OF_DAY),
                    calendar.get(Calendar.MINUTE), 0);
            selected.set(Calendar.MILLISECOND, 0);
            new TimePickerDialog(activity, (android.widget.TimePicker picker, int hour, int minute) -> {
                selected.set(Calendar.HOUR_OF_DAY, hour);
                selected.set(Calendar.MINUTE, minute);
                callback.onSelected(selected.getTimeInMillis());
                showPermissionNotice(activity);
            }, calendar.get(Calendar.HOUR_OF_DAY), calendar.get(Calendar.MINUTE), true).show();
        }, calendar.get(Calendar.YEAR), calendar.get(Calendar.MONTH),
                calendar.get(Calendar.DAY_OF_MONTH)).show();
    }

    public static String format(Context context, long timestamp) {
        return java.text.DateFormat.getDateTimeInstance(
                java.text.DateFormat.SHORT, java.text.DateFormat.SHORT)
                .format(new Date(timestamp));
    }

    public static void showPermissionNotice(Context context) {
        if (!ReminderPreferences.hasPermission(context)) {
            Toast.makeText(context, R.string.reminder_permission_needed, Toast.LENGTH_LONG).show();
        }
    }
}
