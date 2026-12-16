package ua.polissia.studentvote.ui;

import android.content.Intent;
import android.os.Bundle;
import android.widget.LinearLayout;

import org.json.JSONArray;
import org.json.JSONObject;

import ua.polissia.studentvote.R;
import ua.polissia.studentvote.util.Formats;

/** Панель адміністратора: перелік усіх голосувань, зокрема чернеток. */
public class AdminActivity extends BaseActivity {

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_scroll);
        setupToolbar("Панель адміністратора", true);
    }

    @Override
    protected void onResume() {
        super.onResume();
        showProgress(true);
        api.getArray("api/elections", new Ok<JSONArray>() {
            @Override
            public void onSuccess(JSONArray list) {
                showProgress(false);
                LinearLayout c = content();
                c.removeAllViews();
                button(c, "+ Нове голосування", v -> startActivity(new Intent(AdminActivity.this, AdminElectionActivity.class)));
                section(c, "Усі голосування");
                for (int i = 0; i < list.length(); i++) {
                    JSONObject e = list.optJSONObject(i);
                    LinearLayout card = card(c);
                    text(card, e.optString("title"), 16, true, android.R.color.black);
                    muted(card, Formats.phase(e.optString("phase")) + " · " + Formats.period(e.optString("startsAt"), e.optString("endsAt")));
                    outlinedButton(card, "Керувати", v -> {
                        Intent intent = new Intent(AdminActivity.this, AdminElectionActivity.class);
                        intent.putExtra("id", e.optLong("id"));
                        startActivity(intent);
                    });
                }
            }
        });
    }
}
