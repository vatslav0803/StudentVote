package ua.polissia.studentvote.ui;

import android.content.Intent;
import android.os.Bundle;
import android.text.InputType;
import android.view.Menu;
import android.view.MenuItem;
import android.view.View;
import android.widget.EditText;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.tabs.TabLayout;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

import ua.polissia.studentvote.R;
import ua.polissia.studentvote.data.ApiException;
import ua.polissia.studentvote.util.Formats;

/** Головна сторінка: активні, майбутні й завершені голосування. */
public class MainActivity extends BaseActivity {
    private static final String[] TABS = {"Активні", "Майбутні", "Завершені"};
    private final List<JSONObject> all = new ArrayList<>();
    private ElectionAdapter adapter;
    private TabLayout tabs;
    private TextView empty;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);
        setupToolbar("Голосування", false);
        if (getSupportActionBar() != null) {
            getSupportActionBar().setSubtitle(session.getFullName()
                    + (session.isDemoIdentity() ? " · " + Formats.provider(session.getProvider()) : ""));
        }
        tabs = findViewById(R.id.tabs);
        for (String t : TABS) tabs.addTab(tabs.newTab().setText(t));
        tabs.addOnTabSelectedListener(new TabLayout.OnTabSelectedListener() {
            @Override public void onTabSelected(TabLayout.Tab tab) { render(); }
            @Override public void onTabUnselected(TabLayout.Tab tab) { }
            @Override public void onTabReselected(TabLayout.Tab tab) { }
        });
        empty = findViewById(R.id.empty);
        RecyclerView list = findViewById(R.id.list);
        list.setLayoutManager(new LinearLayoutManager(this));
        adapter = new ElectionAdapter(e -> {
            Intent i = new Intent(this, ElectionActivity.class);
            i.putExtra("id", e.optLong("id"));
            startActivity(i);
        });
        list.setAdapter(adapter);
    }

    @Override
    protected void onResume() {
        super.onResume();
        load();
    }

    private void load() {
        showProgress(true);
        api.getArray("api/elections", new Ok<JSONArray>() {
            @Override
            public void onSuccess(JSONArray arr) {
                showProgress(false);
                all.clear();
                for (int i = 0; i < arr.length(); i++) all.add(arr.optJSONObject(i));
                render();
            }
        });
    }

    private void render() {
        int tab = tabs.getSelectedTabPosition();
        List<JSONObject> shown = new ArrayList<>();
        for (JSONObject e : all) {
            String phase = e.optString("phase");
            boolean match = (tab == 0 && "ACTIVE".equals(phase))
                    || (tab == 1 && ("UPCOMING".equals(phase) || "DRAFT".equals(phase)))
                    || (tab == 2 && "FINISHED".equals(phase));
            if (match) shown.add(e);
        }
        adapter.submit(shown);
        empty.setVisibility(shown.isEmpty() ? View.VISIBLE : View.GONE);
        empty.setText(tab == 0 ? "Зараз немає активних голосувань" : tab == 1 ? "Немає запланованих голосувань" : "Немає завершених голосувань");
    }

    @Override
    public boolean onCreateOptionsMenu(Menu menu) {
        getMenuInflater().inflate(R.menu.main, menu);
        menu.findItem(R.id.menu_admin).setVisible(session.hasRole("ADMIN"));
        menu.findItem(R.id.menu_commission).setVisible(session.hasRole("COMMISSION"));
        return true;
    }

    @Override
    public boolean onOptionsItemSelected(@NonNull MenuItem item) {
        int id = item.getItemId();
        if (id == R.id.menu_refresh) load();
        else if (id == R.id.menu_profile) startActivity(new Intent(this, ProfileActivity.class));
        else if (id == R.id.menu_admin) startActivity(new Intent(this, AdminActivity.class));
        else if (id == R.id.menu_commission) startActivity(new Intent(this, CommissionActivity.class));
        else if (id == R.id.menu_receipt) checkReceipt();
        else if (id == R.id.menu_logout) logout();
        else return super.onOptionsItemSelected(item);
        return true;
    }

    private void checkReceipt() {
        EditText input = new EditText(this);
        input.setHint("XXXX-XXXX-XXXX");
        input.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_CHARACTERS);
        input.setPadding(dp(20), dp(20), dp(20), dp(20));
        new MaterialAlertDialogBuilder(this)
                .setTitle("Перевірка квитанції")
                .setMessage("Введіть код, отриманий після голосування. Перевірка покаже, чи є бюлетень у підрахунку, але не розкриє вибір.")
                .setView(input)
                .setPositiveButton("Перевірити", (d, w) -> {
                    try {
                        api.post("api/ballots/verify", new JSONObject().put("receipt", Formats.normalizeReceipt(input.getText().toString())),
                                new Ok<JSONObject>() {
                                    @Override
                                    public void onSuccess(JSONObject r) {
                                        new MaterialAlertDialogBuilder(MainActivity.this)
                                                .setTitle(r.optBoolean("counted") ? "Бюлетень враховано ✓" : "Бюлетень не знайдено")
                                                .setMessage(r.optBoolean("counted")
                                                        ? "Голосування: " + r.optString("electionTitle")
                                                        : "Перевірте правильність коду.")
                                                .setPositiveButton("OK", null).show();
                                    }
                                });
                    } catch (Exception e) {
                        showError(new ApiException(0, "CLIENT", e.getMessage()));
                    }
                })
                .setNegativeButton("Скасувати", null)
                .show();
    }

    private void logout() {
        api.post("api/auth/logout", null, new Ok<JSONObject>() {
            @Override
            public void onSuccess(JSONObject r) {
                finishLogout();
            }

            @Override
            public void onError(ApiException error) {
                finishLogout();
            }
        });
    }

    private void finishLogout() {
        session.clear();
        startActivity(new Intent(this, LoginActivity.class));
        finish();
    }
}
