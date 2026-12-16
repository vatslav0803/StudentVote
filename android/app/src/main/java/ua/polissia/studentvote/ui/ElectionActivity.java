package ua.polissia.studentvote.ui;

import android.content.Intent;
import android.os.Bundle;
import android.widget.LinearLayout;

import org.json.JSONArray;
import org.json.JSONObject;

import ua.polissia.studentvote.R;
import ua.polissia.studentvote.util.Formats;

/** Голосування: опис, перелік кандидатів і їхні програми, перехід до бюлетеня чи результатів. */
public class ElectionActivity extends BaseActivity {
    private long electionId;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_scroll);
        setupToolbar("Голосування", true);
        electionId = getIntent().getLongExtra("id", -1);
    }

    @Override
    protected void onResume() {
        super.onResume();
        showProgress(true);
        api.getObject("api/elections/" + electionId, new Ok<JSONObject>() {
            @Override
            public void onSuccess(JSONObject d) {
                showProgress(false);
                render(d);
            }
        });
    }

    private void render(JSONObject d) {
        LinearLayout c = content();
        c.removeAllViews();
        JSONObject s = d.optJSONObject("summary");
        JSONArray candidates = d.optJSONArray("candidates");
        if (s == null || candidates == null) return;
        String phase = s.optString("phase");

        title(c, s.optString("title"));
        muted(c, Formats.period(s.optString("startsAt"), s.optString("endsAt")));
        text(c, ElectionAdapter.badges(s), 14, true, R.color.primary);
        if (!s.optString("description").isEmpty() && !"null".equals(s.optString("description"))) {
            body(c, s.optString("description"));
        }

        section(c, "Кандидати та програми");
        for (int i = 0; i < candidates.length(); i++) {
            JSONObject cand = candidates.optJSONObject(i);
            LinearLayout card = card(c);
            text(card, (i + 1) + ". " + cand.optString("fullName"), 16, true, android.R.color.black);
            String program = cand.optString("program");
            muted(card, program.isEmpty() || "null".equals(program) ? "Програму не подано" : program);
        }

        boolean staff = session.hasRole("ADMIN") || session.hasRole("COMMISSION");
        if ("ACTIVE".equals(phase)) {
            if (s.optBoolean("voted")) {
                notice(c, "Ви вже проголосували. Повторне голосування неможливе.");
            } else if (!s.optBoolean("eligible")) {
                notice(c, "Вас немає в реєстрі виборців цього голосування. Зверніться до адміністратора.");
            } else {
                button(c, "Перейти до бюлетеня", v -> {
                    Intent i = new Intent(this, BallotActivity.class);
                    i.putExtra("id", electionId);
                    i.putExtra("title", s.optString("title"));
                    i.putExtra("candidates", candidates.toString());
                    startActivity(i);
                });
            }
        } else if ("UPCOMING".equals(phase)) {
            notice(c, "Голосування ще не розпочалося. Бюлетень стане доступним " + Formats.dateTime(s.optString("startsAt")) + ".");
        } else if ("FINISHED".equals(phase)) {
            if (s.optBoolean("resultsPublished") || staff) {
                button(c, "Результати голосування", v -> {
                    Intent i = new Intent(this, ResultsActivity.class);
                    i.putExtra("id", electionId);
                    startActivity(i);
                });
            } else {
                notice(c, "Голосування завершено. Результати ще не оприлюднено.");
            }
        }
    }
}
