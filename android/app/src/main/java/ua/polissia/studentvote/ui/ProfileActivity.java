package ua.polissia.studentvote.ui;

import android.os.Bundle;
import android.text.InputType;
import android.widget.EditText;
import android.widget.LinearLayout;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import org.json.JSONArray;
import org.json.JSONObject;

import ua.polissia.studentvote.R;
import ua.polissia.studentvote.data.ApiException;
import ua.polissia.studentvote.util.Formats;

/** Особистий кабінет: статус виборця й історія участі без розкриття таємного вибору. */
public class ProfileActivity extends BaseActivity {

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_scroll);
        setupToolbar("Особистий кабінет", true);
    }

    @Override
    protected void onResume() {
        super.onResume();
        load();
    }

    private void load() {
        showProgress(true);
        api.getObject("api/me", new Ok<JSONObject>() {
            @Override
            public void onSuccess(JSONObject me) {
                showProgress(false);
                render(me);
            }
        });
    }

    private void render(JSONObject me) {
        LinearLayout c = content();
        c.removeAllViews();
        title(c, me.optString("fullName"));
        muted(c, me.optString("email"));
        String faculty = me.optString("faculty");
        if (!faculty.isEmpty() && !"null".equals(faculty)) body(c, faculty + ", група " + me.optString("groupName"));

        section(c, "Статус виборця");
        boolean active = me.optBoolean("activeStudent");
        text(c, active ? "✓ Активний здобувач освіти" : "✗ Статус здобувача освіти неактивний", 15, true,
                active ? R.color.ok : R.color.danger);
        body(c, "Голосувань, у яких ви маєте право голосу: " + me.optLong("eligibleElections"));
        JSONArray roles = me.optJSONArray("roles");
        StringBuilder rs = new StringBuilder();
        if (roles != null) for (int i = 0; i < roles.length(); i++) rs.append(i > 0 ? ", " : "").append(role(roles.optString(i)));
        body(c, "Ролі: " + rs);

        section(c, "Способи входу, прив'язані до профілю");
        JSONArray providers = me.optJSONArray("linkedProviders");
        if (providers != null) for (int i = 0; i < providers.length(); i++) body(c, "• " + Formats.provider(providers.optString(i)));
        muted(c, "Поточний вхід: " + Formats.provider(session.getProvider()));

        section(c, "Історія участі");
        muted(c, "Показано лише факт участі. Зміст вашого голосу не зберігається разом з вашими даними.");
        JSONArray history = me.optJSONArray("history");
        if (history == null || history.length() == 0) {
            body(c, "Ви ще не брали участі в голосуваннях.");
        } else {
            for (int i = 0; i < history.length(); i++) {
                JSONObject h = history.optJSONObject(i);
                LinearLayout card = card(c);
                text(card, h.optString("electionTitle"), 15, true, android.R.color.black);
                muted(card, "Проголосовано: " + Formats.dateTime(h.optString("votedAt")));
            }
        }

        if (session.hasRole("CANDIDATE")) loadCandidacies(c);
        notice(c, getString(R.string.prototype_note));
    }

    private void loadCandidacies(LinearLayout c) {
        api.getArray("api/candidate/me", new Ok<JSONArray>() {
            @Override
            public void onSuccess(JSONArray list) {
                section(c, "Моя кандидатура");
                for (int i = 0; i < list.length(); i++) {
                    JSONObject cand = list.optJSONObject(i);
                    LinearLayout card = card(c);
                    text(card, cand.optString("fullName"), 15, true, android.R.color.black);
                    String program = cand.optString("program");
                    muted(card, program.isEmpty() || "null".equals(program) ? "Програму не подано" : program);
                    outlinedButton(card, "Редагувати програму", v -> editProgram(cand));
                }
            }
        });
    }

    private void editProgram(JSONObject cand) {
        EditText input = new EditText(this);
        input.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE);
        input.setMinLines(4);
        String program = cand.optString("program");
        input.setText("null".equals(program) ? "" : program);
        input.setPadding(dp(20), dp(20), dp(20), dp(20));
        new MaterialAlertDialogBuilder(this)
                .setTitle("Передвиборча програма")
                .setView(input)
                .setPositiveButton("Зберегти", (d, w) -> {
                    try {
                        api.put("api/candidate/" + cand.optLong("id") + "/program",
                                new JSONObject().put("program", input.getText().toString()), new Ok<JSONObject>() {
                                    @Override
                                    public void onSuccess(JSONObject r) {
                                        toast("Програму збережено");
                                        load();
                                    }
                                });
                    } catch (Exception e) {
                        showError(new ApiException(0, "CLIENT", e.getMessage()));
                    }
                })
                .setNegativeButton("Скасувати", null)
                .show();
    }

    static String role(String r) {
        switch (r) {
            case "STUDENT": return "студент";
            case "CANDIDATE": return "кандидат";
            case "ADMIN": return "адміністратор";
            case "COMMISSION": return "виборча комісія";
            default: return r;
        }
    }
}
