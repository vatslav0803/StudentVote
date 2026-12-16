package ua.polissia.studentvote.ui;

import android.content.Intent;
import android.os.Bundle;
import android.widget.LinearLayout;

import org.json.JSONArray;
import org.json.JSONObject;

import ua.polissia.studentvote.R;
import ua.polissia.studentvote.util.Formats;

/** Виборча комісія: перевірка журналу аудиту і протоколів без доступу до таємного вибору. */
public class CommissionActivity extends BaseActivity {

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_scroll);
        setupToolbar("Виборча комісія", true);
        load();
    }

    private void load() {
        LinearLayout c = content();
        c.removeAllViews();
        showProgress(true);
        api.getObject("api/commission/audit/verify", new Ok<JSONObject>() {
            @Override
            public void onSuccess(JSONObject v) {
                section(c, "Цілісність журналу аудиту");
                boolean ok = v.optBoolean("intact");
                text(c, ok ? "✓ Ланцюжок хешів цілий, записів: " + v.optInt("entries")
                        : "✗ Виявлено зміну запису №" + v.optLong("brokenEntryId"), 15, true, ok ? R.color.ok : R.color.danger);
                loadElections(c);
            }
        });
    }

    private void loadElections(LinearLayout c) {
        api.getArray("api/elections", new Ok<JSONArray>() {
            @Override
            public void onSuccess(JSONArray list) {
                section(c, "Протоколи завершених голосувань");
                boolean any = false;
                for (int i = 0; i < list.length(); i++) {
                    JSONObject e = list.optJSONObject(i);
                    if (!"FINISHED".equals(e.optString("phase"))) continue;
                    any = true;
                    outlinedButton(c, e.optString("title"), v -> {
                        Intent intent = new Intent(CommissionActivity.this, ResultsActivity.class);
                        intent.putExtra("id", e.optLong("id"));
                        startActivity(intent);
                    });
                }
                if (!any) muted(c, "Завершених голосувань немає");
                loadAudit(c);
            }
        });
    }

    private void loadAudit(LinearLayout c) {
        api.getArray("api/commission/audit", new Ok<JSONArray>() {
            @Override
            public void onSuccess(JSONArray log) {
                showProgress(false);
                section(c, "Журнал адміністративних дій");
                muted(c, "Журнал не містить даних про вибір виборців.");
                for (int i = log.length() - 1; i >= 0 && i >= log.length() - 50; i--) {
                    JSONObject e = log.optJSONObject(i);
                    LinearLayout card = card(c);
                    text(card, Formats.dateTime(e.optString("createdAt")) + " · " + e.optString("action"), 14, true, android.R.color.black);
                    muted(card, e.optString("actor") + " — " + e.optString("details"));
                    muted(card, "hash: " + e.optString("hash").substring(0, Math.min(16, e.optString("hash").length())) + "…");
                }
            }
        });
    }
}
