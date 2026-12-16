package ua.polissia.studentvote.ui;

import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.widget.LinearLayout;

import androidx.core.content.FileProvider;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.File;
import java.io.FileOutputStream;
import java.util.ArrayList;
import java.util.List;

import ua.polissia.studentvote.R;
import ua.polissia.studentvote.util.Formats;

/** Результати: діаграма, явка, перевірка цілісності, експорт протоколу PDF/CSV. */
public class ResultsActivity extends BaseActivity {
    private long electionId;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_scroll);
        setupToolbar("Результати", true);
        electionId = getIntent().getLongExtra("id", -1);
        showProgress(true);
        api.getObject("api/elections/" + electionId + "/results", new Ok<JSONObject>() {
            @Override
            public void onSuccess(JSONObject r) {
                showProgress(false);
                render(r);
            }
        });
    }

    private void render(JSONObject r) {
        LinearLayout c = content();
        c.removeAllViews();
        title(c, r.optString("title"));
        muted(c, Formats.period(r.optString("startsAt"), r.optString("endsAt")));

        JSONArray cands = r.optJSONArray("candidates");
        List<BarChartView.Bar> bars = new ArrayList<>();
        String winners = "";
        if (cands != null) {
            for (int i = 0; i < cands.length(); i++) {
                JSONObject x = cands.optJSONObject(i);
                bars.add(new BarChartView.Bar(x.optString("fullName"), x.optLong("votes"), x.optDouble("percent"), x.optBoolean("winner")));
                if (x.optBoolean("winner")) winners += (winners.isEmpty() ? "" : ", ") + x.optString("fullName");
            }
        }
        section(c, "Розподіл голосів");
        BarChartView chart = new BarChartView(this);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dp(8);
        c.addView(chart, lp);
        chart.setBars(bars);
        if (!winners.isEmpty()) {
            text(c, (winners.contains(",") ? "Однакова кількість голосів: " : "Найбільше голосів: ") + winners, 16, true, R.color.ok);
        }

        section(c, "Підсумки");
        body(c, "У реєстрі виборців: " + r.optLong("registered"));
        body(c, "Взяли участь: " + r.optLong("participated"));
        body(c, "Явка: " + Formats.percent(r.optDouble("turnoutPercent")));
        body(c, "Бюлетенів в урні: " + r.optLong("ballotsCount"));
        text(c, r.optBoolean("integrityOk")
                ? "✓ Перевірка цілісності: кількість бюлетенів дорівнює кількості учасників"
                : "✗ Розбіжність між кількістю бюлетенів і учасників!", 14, true,
                r.optBoolean("integrityOk") ? R.color.ok : R.color.danger);
        muted(c, "Контрольна сума SHA-256: " + r.optString("checksum"));

        section(c, "Підсумковий протокол");
        outlinedButton(c, "Експорт PDF", v -> export("pdf", "application/pdf"));
        outlinedButton(c, "Експорт CSV", v -> export("csv", "text/csv"));
    }

    private void export(String ext, String mime) {
        showProgress(true);
        api.download("api/elections/" + electionId + "/protocol." + ext, new Ok<byte[]>() {
            @Override
            public void onSuccess(byte[] bytes) {
                showProgress(false);
                try {
                    File dir = new File(getCacheDir(), "exports");
                    if (!dir.exists() && !dir.mkdirs()) throw new IllegalStateException("cache");
                    File f = new File(dir, "protocol-" + electionId + "." + ext);
                    try (FileOutputStream out = new FileOutputStream(f)) {
                        out.write(bytes);
                    }
                    Uri uri = FileProvider.getUriForFile(ResultsActivity.this, getPackageName() + ".files", f);
                    Intent send = new Intent(Intent.ACTION_SEND);
                    send.setType(mime);
                    send.putExtra(Intent.EXTRA_STREAM, uri);
                    send.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
                    startActivity(Intent.createChooser(send, "Протокол голосування"));
                } catch (Exception e) {
                    toast("Не вдалося зберегти файл");
                }
            }
        });
    }
}
