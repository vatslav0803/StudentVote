package ua.polissia.studentvote.ui;

import android.content.ClipData;
import android.content.ClipboardManager;
import android.os.Bundle;
import android.view.WindowManager;
import android.widget.LinearLayout;
import android.widget.RadioButton;
import android.widget.RadioGroup;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import org.json.JSONArray;
import org.json.JSONObject;

import ua.polissia.studentvote.R;
import ua.polissia.studentvote.data.ApiException;

/** Електронний бюлетень: вибір кандидата, підтвердження, надсилання, квитанція. */
public class BallotActivity extends BaseActivity {
    private long electionId;
    private RadioGroup group;
    private MaterialButton submit;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        // Таємність: заборона знімків екрана й показу вмісту в списку недавніх застосунків.
        getWindow().setFlags(WindowManager.LayoutParams.FLAG_SECURE, WindowManager.LayoutParams.FLAG_SECURE);
        setContentView(R.layout.activity_scroll);
        setupToolbar("Бюлетень", true);
        electionId = getIntent().getLongExtra("id", -1);

        LinearLayout c = content();
        title(c, getIntent().getStringExtra("title"));
        notice(c, getString(R.string.ballot_warning));
        section(c, "Оберіть одного кандидата");

        group = new RadioGroup(this);
        c.addView(group);
        try {
            JSONArray candidates = new JSONArray(getIntent().getStringExtra("candidates"));
            for (int i = 0; i < candidates.length(); i++) {
                JSONObject cand = candidates.getJSONObject(i);
                RadioButton rb = new RadioButton(this);
                rb.setId((int) cand.getLong("id"));
                rb.setTag(cand.getString("fullName"));
                rb.setText(cand.getString("fullName"));
                rb.setTextSize(17);
                rb.setPadding(dp(8), dp(12), dp(8), dp(12));
                group.addView(rb);
            }
        } catch (Exception e) {
            toast("Не вдалося відкрити бюлетень");
        }
        submit = button(c, "Надіслати голос", v -> confirm());
        submit.setEnabled(false);
        group.setOnCheckedChangeListener((g, checkedId) -> submit.setEnabled(checkedId != -1));
    }

    private void confirm() {
        RadioButton selected = findViewById(group.getCheckedRadioButtonId());
        if (selected == null) return;
        new MaterialAlertDialogBuilder(this)
                .setTitle("Підтвердіть вибір")
                .setMessage("Ви голосуєте за: " + selected.getTag()
                        + "\n\nПісля надсилання змінити вибір буде неможливо.")
                .setPositiveButton("Підтверджую", (d, w) -> send(group.getCheckedRadioButtonId()))
                .setNegativeButton("Змінити вибір", null)
                .show();
    }

    private void send(long candidateId) {
        submit.setEnabled(false);
        showProgress(true);
        try {
            api.post("api/elections/" + electionId + "/vote", new JSONObject().put("candidateId", candidateId),
                    new Ok<JSONObject>() {
                        @Override
                        public void onSuccess(JSONObject r) {
                            showProgress(false);
                            showReceipt(r.optString("receipt"), r.optString("message"));
                        }

                        @Override
                        public void onError(ApiException error) {
                            submit.setEnabled(true);
                            showError(error);
                        }
                    });
        } catch (Exception e) {
            showError(new ApiException(0, "CLIENT", e.getMessage()));
        }
    }

    private void showReceipt(String receipt, String message) {
        // Після надсилання прибираємо вибір з екрана.
        group.clearCheck();
        group.setEnabled(false);
        new MaterialAlertDialogBuilder(this)
                .setTitle("Голос враховано ✓")
                .setMessage(message + "\n\nКод квитанції:\n" + receipt)
                .setCancelable(false)
                .setPositiveButton("Скопіювати код і закрити", (d, w) -> {
                    ClipboardManager cm = (ClipboardManager) getSystemService(CLIPBOARD_SERVICE);
                    if (cm != null) cm.setPrimaryClip(ClipData.newPlainText("StudentVote receipt", receipt));
                    finish();
                })
                .setNegativeButton("Закрити", (d, w) -> finish())
                .show();
    }
}
