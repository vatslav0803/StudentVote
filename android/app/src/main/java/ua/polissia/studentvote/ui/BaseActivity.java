package ua.polissia.studentvote.ui;

import android.content.Intent;
import android.graphics.Typeface;
import android.os.Bundle;
import android.util.TypedValue;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;

import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;

import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.card.MaterialCardView;
import com.google.android.material.snackbar.Snackbar;

import ua.polissia.studentvote.R;
import ua.polissia.studentvote.data.ApiClient;
import ua.polissia.studentvote.data.ApiException;
import ua.polissia.studentvote.data.Session;

/** Базовий екран: доступ до API і сесії, обробка помилок, побудова простих елементів інтерфейсу. */
public abstract class BaseActivity extends AppCompatActivity {
    protected Session session;
    protected ApiClient api;

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        session = new Session(this);
        api = new ApiClient(session);
    }

    protected void setupToolbar(String title, boolean back) {
        MaterialToolbar toolbar = findViewById(R.id.toolbar);
        setSupportActionBar(toolbar);
        if (getSupportActionBar() != null) {
            getSupportActionBar().setTitle(title);
            getSupportActionBar().setDisplayHomeAsUpEnabled(back);
        }
        if (back) toolbar.setNavigationOnClickListener(v -> finish());
    }

    /** 401 — сесія недійсна: повертаємо на вхід. Інші помилки показуємо повідомленням. */
    protected void showError(ApiException e) {
        showProgress(false);
        if (e.getStatus() == 401) {
            session.clear();
            Intent i = new Intent(this, LoginActivity.class);
            i.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
            startActivity(i);
            return;
        }
        Snackbar.make(findViewById(android.R.id.content), e.getMessage(), Snackbar.LENGTH_LONG).show();
    }

    protected void toast(String message) {
        Snackbar.make(findViewById(android.R.id.content), message, Snackbar.LENGTH_LONG).show();
    }

    protected void showProgress(boolean show) {
        ProgressBar p = findViewById(R.id.progress);
        if (p != null) p.setVisibility(show ? View.VISIBLE : View.GONE);
    }

    /** Скорочений колбек: помилки обробляються стандартно. */
    protected abstract class Ok<T> implements ApiClient.Callback<T> {
        @Override
        public void onError(ApiException error) {
            showError(error);
        }
    }

    // ----------------------------------------------------------------- побудова інтерфейсу з коду
    protected int dp(int v) {
        return (int) TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v, getResources().getDisplayMetrics());
    }

    protected TextView text(ViewGroup parent, String value, int sp, boolean bold, int colorRes) {
        TextView t = new TextView(this);
        t.setText(value);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp);
        if (bold) t.setTypeface(Typeface.DEFAULT_BOLD);
        t.setTextColor(ContextCompat.getColor(this, colorRes));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dp(6);
        parent.addView(t, lp);
        return t;
    }

    protected TextView title(ViewGroup parent, String value) {
        return text(parent, value, 20, true, android.R.color.black);
    }

    protected TextView body(ViewGroup parent, String value) {
        return text(parent, value, 15, false, android.R.color.black);
    }

    protected TextView muted(ViewGroup parent, String value) {
        return text(parent, value, 14, false, R.color.muted);
    }

    protected TextView section(ViewGroup parent, String value) {
        TextView t = text(parent, value, 16, true, R.color.primary);
        ((LinearLayout.LayoutParams) t.getLayoutParams()).topMargin = dp(18);
        return t;
    }

    protected TextView notice(ViewGroup parent, String value) {
        TextView t = text(parent, value, 13, false, android.R.color.black);
        t.setBackgroundResource(R.drawable.bg_demo);
        t.setPadding(dp(10), dp(8), dp(10), dp(8));
        return t;
    }

    protected MaterialButton button(ViewGroup parent, String label, View.OnClickListener click) {
        MaterialButton b = new MaterialButton(this);
        b.setText(label);
        b.setOnClickListener(click);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dp(8);
        parent.addView(b, lp);
        return b;
    }

    protected MaterialButton outlinedButton(ViewGroup parent, String label, View.OnClickListener click) {
        MaterialButton b = new MaterialButton(this, null, com.google.android.material.R.attr.materialButtonOutlinedStyle);
        b.setText(label);
        b.setOnClickListener(click);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dp(4);
        parent.addView(b, lp);
        return b;
    }

    /** Картка з вертикальним вмістом. */
    protected LinearLayout card(ViewGroup parent) {
        MaterialCardView card = new MaterialCardView(this);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dp(8);
        parent.addView(card, lp);
        LinearLayout inner = new LinearLayout(this);
        inner.setOrientation(LinearLayout.VERTICAL);
        inner.setPadding(dp(14), dp(10), dp(14), dp(14));
        card.addView(inner);
        return inner;
    }

    protected LinearLayout content() {
        return findViewById(R.id.content);
    }
}
