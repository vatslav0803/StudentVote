package ua.polissia.studentvote.ui;

import android.content.Intent;
import android.os.Bundle;
import android.text.InputType;
import android.view.View;
import android.widget.EditText;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;

import org.json.JSONArray;
import org.json.JSONObject;

import ua.polissia.studentvote.R;
import ua.polissia.studentvote.data.ApiException;
import ua.polissia.studentvote.util.Formats;

/**
 * Екран авторизації: університетська пошта + код підтвердження,
 * а також демонстраційні імітатори Дії та BankID.
 */
public class LoginActivity extends BaseActivity {
    private TextInputEditText email;
    private TextInputEditText code;
    private TextInputLayout codeLayout;
    private MaterialButton emailButton;
    private View demoCodeView;
    private String challengeId;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (session.isLoggedIn()) {
            openMain();
            return;
        }
        setContentView(R.layout.activity_login);
        email = findViewById(R.id.email);
        code = findViewById(R.id.code);
        codeLayout = findViewById(R.id.codeLayout);
        emailButton = findViewById(R.id.emailButton);
        demoCodeView = findViewById(R.id.demoCode);

        emailButton.setOnClickListener(v -> {
            if (challengeId == null) requestCode(); else verifyCode();
        });
        findViewById(R.id.diiaButton).setOnClickListener(v -> demoLogin("DIIA_DEMO", "Дія (демо-імітація)"));
        findViewById(R.id.bankIdButton).setOnClickListener(v -> demoLogin("BANKID_DEMO", "BankID НБУ (демо-імітація)"));
        findViewById(R.id.serverButton).setOnClickListener(v -> serverSettings());
    }

    private void requestCode() {
        String value = email.getText() == null ? "" : email.getText().toString().trim();
        if (!Formats.looksLikeEmail(value)) {
            ((TextInputLayout) findViewById(R.id.emailLayout)).setError("Введіть коректну адресу пошти");
            return;
        }
        ((TextInputLayout) findViewById(R.id.emailLayout)).setError(null);
        showProgress(true);
        try {
            api.post("api/auth/email/request", new JSONObject().put("email", value), new Ok<JSONObject>() {
                @Override
                public void onSuccess(JSONObject r) {
                    showProgress(false);
                    challengeId = r.optString("challengeId");
                    codeLayout.setVisibility(View.VISIBLE);
                    email.setEnabled(false);
                    emailButton.setText("Увійти");
                    String demo = r.optString("demoCode", "");
                    if (!demo.isEmpty() && !"null".equals(demo)) {
                        demoCodeView.setVisibility(View.VISIBLE);
                        ((android.widget.TextView) demoCodeView).setText(
                                "Демо-режим сервера: лист не надсилається, код для входу — " + demo);
                    } else {
                        toast("Код надіслано на пошту " + value);
                    }
                    code.requestFocus();
                }
            });
        } catch (Exception e) {
            showError(new ApiException(0, "CLIENT", e.getMessage()));
        }
    }

    private void verifyCode() {
        String value = code.getText() == null ? "" : code.getText().toString().trim();
        if (value.length() != 6) {
            codeLayout.setError("Код має містити 6 цифр");
            return;
        }
        codeLayout.setError(null);
        showProgress(true);
        try {
            api.post("api/auth/email/verify", new JSONObject().put("challengeId", challengeId).put("code", value), loginCallback());
        } catch (Exception e) {
            showError(new ApiException(0, "CLIENT", e.getMessage()));
        }
    }

    /** Імітатор: показує перелік тестових осіб замість реального вікна Дії/BankID. */
    private void demoLogin(String provider, String title) {
        showProgress(true);
        api.getArray("api/auth/demo/" + provider + "/identities", new Ok<JSONArray>() {
            @Override
            public void onSuccess(JSONArray list) {
                showProgress(false);
                if (list.length() == 0) {
                    toast("Немає тестових осіб для цього імітатора");
                    return;
                }
                String[] names = new String[list.length()];
                for (int i = 0; i < list.length(); i++) {
                    JSONObject o = list.optJSONObject(i);
                    names[i] = o.optString("displayName") + "  (" + o.optString("subject") + ")";
                }
                new MaterialAlertDialogBuilder(LoginActivity.this)
                        .setTitle(title)
                        .setMessage(null)
                        .setItems(names, (d, which) -> {
                            showProgress(true);
                            try {
                                api.post("api/auth/demo/" + provider,
                                        new JSONObject().put("subject", list.optJSONObject(which).optString("subject")),
                                        loginCallback());
                            } catch (Exception e) {
                                showError(new ApiException(0, "CLIENT", e.getMessage()));
                            }
                        })
                        .setNegativeButton("Скасувати", null)
                        .show();
                toast(getString(R.string.demo_warning));
            }
        });
    }

    private Ok<JSONObject> loginCallback() {
        return new Ok<JSONObject>() {
            @Override
            public void onSuccess(JSONObject r) {
                showProgress(false);
                session.save(r);
                openMain();
            }
        };
    }

    private void serverSettings() {
        EditText input = new EditText(this);
        input.setInputType(InputType.TYPE_TEXT_VARIATION_URI);
        input.setText(session.getBaseUrl());
        int pad = dp(20);
        input.setPadding(pad, pad, pad, pad);
        new MaterialAlertDialogBuilder(this)
                .setTitle("Адреса сервера")
                .setMessage("Емулятор: http://10.0.2.2:8080/\nТелефон: https://адреса-сервера/")
                .setView(input)
                .setPositiveButton("Зберегти", (d, w) -> session.setBaseUrl(input.getText().toString()))
                .setNegativeButton("Скасувати", null)
                .show();
    }

    private void openMain() {
        startActivity(new Intent(this, MainActivity.class));
        finish();
    }
}
