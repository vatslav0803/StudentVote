package ua.polissia.studentvote.ui;

import android.app.DatePickerDialog;
import android.app.TimePickerDialog;
import android.content.Intent;
import android.os.Bundle;
import android.text.InputType;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import org.json.JSONArray;
import org.json.JSONObject;

import java.time.Instant;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.temporal.ChronoUnit;

import ua.polissia.studentvote.R;
import ua.polissia.studentvote.data.ApiException;
import ua.polissia.studentvote.util.Formats;

/**
 * Створення та керування голосуванням: строки, кандидати, реєстр виборців,
 * оприлюднення, дострокове завершення, публікація результатів.
 */
public class AdminElectionActivity extends BaseActivity {
    private static final ZoneId KYIV = ZoneId.of("Europe/Kiev");
    private long electionId;
    private ZonedDateTime start = ZonedDateTime.now(KYIV).plusHours(1).truncatedTo(ChronoUnit.HOURS);
    private ZonedDateTime end = start.plusDays(1);

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_scroll);
        electionId = getIntent().getLongExtra("id", -1);
        setupToolbar(electionId < 0 ? "Нове голосування" : "Керування голосуванням", true);
        if (electionId < 0) renderCreateForm(); else load();
    }

    // ------------------------------------------------------------------ створення
    private void renderCreateForm() {
        LinearLayout c = content();
        c.removeAllViews();
        EditText title = field(c, "Назва (наприклад, «Вибори голови студради»)", false);
        EditText description = field(c, "Опис і правила", true);
        TextView startView = body(c, "");
        TextView endView = body(c, "");
        Runnable refresh = () -> {
            startView.setText("Початок: " + Formats.dateTime(start.toInstant().toString()));
            endView.setText("Завершення: " + Formats.dateTime(end.toInstant().toString()));
        };
        refresh.run();
        outlinedButton(c, "Змінити початок", v -> pick(start, z -> { start = z; refresh.run(); }));
        outlinedButton(c, "Змінити завершення", v -> pick(end, z -> { end = z; refresh.run(); }));
        muted(c, "Правило підрахунку: проста більшість (один вибір у бюлетені).");
        button(c, "Створити чернетку", v -> {
            if (title.getText().toString().trim().isEmpty()) {
                title.setError("Вкажіть назву");
                return;
            }
            if (!end.isAfter(start)) {
                toast("Завершення має бути пізніше за початок");
                return;
            }
            try {
                JSONObject body = new JSONObject()
                        .put("title", title.getText().toString().trim())
                        .put("description", description.getText().toString().trim())
                        .put("startsAt", start.toInstant().toString())
                        .put("endsAt", end.toInstant().toString());
                showProgress(true);
                api.post("api/admin/elections", body, new Ok<JSONObject>() {
                    @Override
                    public void onSuccess(JSONObject r) {
                        showProgress(false);
                        electionId = r.optLong("id");
                        setupToolbar("Керування голосуванням", true);
                        toast("Чернетку створено. Додайте кандидатів і виборців.");
                        load();
                    }
                });
            } catch (Exception e) {
                showError(new ApiException(0, "CLIENT", e.getMessage()));
            }
        });
    }

    // ------------------------------------------------------------------ редагування
    /** Зміна назви, опису й строків — лише для чернетки та запланованого голосування (сервер перевіряє теж). */
    private void renderEditForm(JSONObject summary) {
        LinearLayout c = content();
        c.removeAllViews();
        title(c, "Редагування голосування");
        EditText title = field(c, "Назва", false);
        title.setText(summary.optString("title"));
        EditText description = field(c, "Опис і правила", true);
        String d = summary.optString("description");
        description.setText("null".equals(d) ? "" : d);
        try {
            start = ZonedDateTime.ofInstant(Instant.parse(summary.optString("startsAt")), KYIV);
            end = ZonedDateTime.ofInstant(Instant.parse(summary.optString("endsAt")), KYIV);
        } catch (Exception ignored) {
            // залишаємо значення за замовчуванням
        }
        TextView startView = body(c, "");
        TextView endView = body(c, "");
        Runnable refresh = () -> {
            startView.setText("Початок: " + Formats.dateTime(start.toInstant().toString()));
            endView.setText("Завершення: " + Formats.dateTime(end.toInstant().toString()));
        };
        refresh.run();
        outlinedButton(c, "Змінити початок", v -> pick(start, z -> { start = z; refresh.run(); }));
        outlinedButton(c, "Змінити завершення", v -> pick(end, z -> { end = z; refresh.run(); }));
        button(c, "Зберегти зміни", v -> {
            if (title.getText().toString().trim().isEmpty()) {
                title.setError("Вкажіть назву");
                return;
            }
            if (!end.isAfter(start)) {
                toast("Завершення має бути пізніше за початок");
                return;
            }
            try {
                JSONObject body = new JSONObject()
                        .put("title", title.getText().toString().trim())
                        .put("description", description.getText().toString().trim())
                        .put("startsAt", start.toInstant().toString())
                        .put("endsAt", end.toInstant().toString());
                showProgress(true);
                api.put("api/admin/elections/" + electionId, body, new Ok<JSONObject>() {
                    @Override
                    public void onSuccess(JSONObject r) {
                        toast("Зміни збережено");
                        load();
                    }
                });
            } catch (Exception e) {
                showError(new ApiException(0, "CLIENT", e.getMessage()));
            }
        });
        outlinedButton(c, "Скасувати", v -> load());
    }

    private interface OnPicked {
        void picked(ZonedDateTime value);
    }

    private void pick(ZonedDateTime initial, OnPicked cb) {
        new DatePickerDialog(this, (dp, y, m, d) ->
                new TimePickerDialog(this, (tp, h, min) ->
                        cb.picked(ZonedDateTime.of(y, m + 1, d, h, min, 0, 0, KYIV)),
                        initial.getHour(), initial.getMinute(), true).show(),
                initial.getYear(), initial.getMonthValue() - 1, initial.getDayOfMonth()).show();
    }

    // ------------------------------------------------------------------ керування
    private void load() {
        showProgress(true);
        api.getObject("api/elections/" + electionId, new Ok<JSONObject>() {
            @Override
            public void onSuccess(JSONObject d) {
                api.getObject("api/admin/elections/" + electionId + "/registry", new Ok<JSONObject>() {
                    @Override
                    public void onSuccess(JSONObject registry) {
                        showProgress(false);
                        render(d, registry);
                    }
                });
            }
        });
    }

    private void render(JSONObject d, JSONObject registry) {
        LinearLayout c = content();
        c.removeAllViews();
        JSONObject s = d.optJSONObject("summary");
        JSONArray candidates = d.optJSONArray("candidates");
        if (s == null || candidates == null) return;
        String phase = s.optString("phase");
        boolean editable = "DRAFT".equals(phase) || "UPCOMING".equals(phase);

        title(c, s.optString("title"));
        muted(c, Formats.phase(phase) + " · " + Formats.period(s.optString("startsAt"), s.optString("endsAt")));
        if (editable) {
            outlinedButton(c, "Змінити назву, опис і терміни", v -> renderEditForm(s));
        }

        section(c, "Кандидати / варіанти (" + candidates.length() + ")");
        for (int i = 0; i < candidates.length(); i++) {
            JSONObject cand = candidates.optJSONObject(i);
            LinearLayout card = card(c);
            text(card, cand.optString("fullName"), 15, true, android.R.color.black);
            String program = cand.optString("program");
            muted(card, program.isEmpty() || "null".equals(program) ? "—" : program);
            if (editable) {
                outlinedButton(card, "Вилучити", v -> call("DELETE",
                        "api/admin/elections/" + electionId + "/candidates/" + cand.optLong("id"), null, "Кандидата вилучено"));
            }
        }
        if (editable) {
            EditText name = field(c, "ПІБ кандидата або варіант відповіді", false);
            EditText program = field(c, "Програма / опис", true);
            EditText email = field(c, "Пошта кандидата (необов'язково)", false);
            outlinedButton(c, "Додати кандидата", v -> {
                if (name.getText().toString().trim().isEmpty()) {
                    name.setError("Обов'язкове поле");
                    return;
                }
                try {
                    call("POST", "api/admin/elections/" + electionId + "/candidates", new JSONObject()
                            .put("fullName", name.getText().toString().trim())
                            .put("program", program.getText().toString().trim())
                            .put("studentEmail", email.getText().toString().trim()), "Кандидата додано");
                } catch (Exception e) {
                    showError(new ApiException(0, "CLIENT", e.getMessage()));
                }
            });
        }

        section(c, "Реєстр виборців: " + registry.optLong("size") + " осіб");
        if (editable) {
            EditText emails = field(c, "Пошти студентів, кожна з нового рядка", true);
            outlinedButton(c, "Додати до реєстру", v -> {
                try {
                    JSONArray list = new JSONArray();
                    for (String line : emails.getText().toString().split("[\\n,; ]+")) {
                        if (!line.trim().isEmpty()) list.put(line.trim());
                    }
                    call("POST", "api/admin/elections/" + electionId + "/registry",
                            new JSONObject().put("emails", list).put("allActiveStudents", false), "Реєстр оновлено");
                } catch (Exception e) {
                    showError(new ApiException(0, "CLIENT", e.getMessage()));
                }
            });
            outlinedButton(c, "Додати всіх активних студентів", v -> {
                try {
                    call("POST", "api/admin/elections/" + electionId + "/registry",
                            new JSONObject().put("allActiveStudents", true), "Реєстр оновлено");
                } catch (Exception e) {
                    showError(new ApiException(0, "CLIENT", e.getMessage()));
                }
            });
        }

        section(c, "Дії");
        if ("DRAFT".equals(phase)) {
            button(c, "Оприлюднити голосування", v -> confirm("Після оприлюднення студенти побачать голосування. Продовжити?",
                    () -> call("POST", "api/admin/elections/" + electionId + "/open", null, "Голосування оприлюднено")));
        }
        if ("ACTIVE".equals(phase)) {
            MaterialButton b = button(c, "Завершити достроково", v -> confirm("Завершити голосування зараз? Подати голос буде неможливо.",
                    () -> call("POST", "api/admin/elections/" + electionId + "/close", null, "Голосування завершено")));
            b.setBackgroundColor(getColor(R.color.danger));
        }
        if ("FINISHED".equals(phase)) {
            if (!s.optBoolean("resultsPublished")) {
                button(c, "Оприлюднити результати", v -> confirm("Результати стануть доступні всім студентам. Продовжити?",
                        () -> call("POST", "api/admin/elections/" + electionId + "/publish", null, "Результати оприлюднено")));
            }
            outlinedButton(c, "Переглянути результати", v -> {
                Intent i = new Intent(this, ResultsActivity.class);
                i.putExtra("id", electionId);
                startActivity(i);
            });
        }
        if (!editable) muted(c, "Голосування розпочалося: кандидатів і реєстр змінювати не можна.");
    }

    private void confirm(String message, Runnable action) {
        new MaterialAlertDialogBuilder(this).setTitle("Підтвердження").setMessage(message)
                .setPositiveButton("Так", (d, w) -> action.run())
                .setNegativeButton("Скасувати", null).show();
    }

    private void call(String method, String path, JSONObject body, String success) {
        showProgress(true);
        Ok<JSONObject> cb = new Ok<JSONObject>() {
            @Override
            public void onSuccess(JSONObject r) {
                toast(success);
                load();
            }
        };
        if ("DELETE".equals(method)) api.delete(path, cb);
        else api.post(path, body, cb);
    }

    private EditText field(LinearLayout parent, String hint, boolean multiline) {
        EditText e = new EditText(this);
        e.setHint(hint);
        e.setInputType(multiline
                ? InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE
                : InputType.TYPE_CLASS_TEXT);
        if (multiline) e.setMinLines(3);
        parent.addView(e);
        return e;
    }
}
