package ua.polissia.studentvote.ui;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

import ua.polissia.studentvote.R;
import ua.polissia.studentvote.util.Formats;

/** Список голосувань (картки). */
public class ElectionAdapter extends RecyclerView.Adapter<ElectionAdapter.Holder> {
    public interface OnClick {
        void open(JSONObject election);
    }

    private final List<JSONObject> items = new ArrayList<>();
    private final OnClick onClick;

    public ElectionAdapter(OnClick onClick) {
        this.onClick = onClick;
    }

    public void submit(List<JSONObject> data) {
        items.clear();
        items.addAll(data);
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public Holder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View v = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_election, parent, false);
        return new Holder(v);
    }

    @Override
    public void onBindViewHolder(@NonNull Holder h, int position) {
        JSONObject e = items.get(position);
        h.title.setText(e.optString("title"));
        h.period.setText(Formats.period(e.optString("startsAt"), e.optString("endsAt")));
        h.badges.setText(badges(e));
        h.itemView.setOnClickListener(v -> onClick.open(e));
    }

    static String badges(JSONObject e) {
        StringBuilder sb = new StringBuilder(Formats.phase(e.optString("phase")));
        String phase = e.optString("phase");
        if (e.optBoolean("voted")) sb.append(" · ✓ Ви проголосували");
        else if (!e.optBoolean("eligible")) sb.append(" · немає в реєстрі виборців");
        else if ("ACTIVE".equals(phase)) sb.append(" · можна голосувати");
        if ("FINISHED".equals(phase)) sb.append(e.optBoolean("resultsPublished") ? " · результати оприлюднено" : " · підрахунок");
        sb.append(" · кандидатів: ").append(e.optInt("candidatesCount"));
        return sb.toString();
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    static class Holder extends RecyclerView.ViewHolder {
        final TextView title, period, badges;

        Holder(View v) {
            super(v);
            title = v.findViewById(R.id.title);
            period = v.findViewById(R.id.period);
            badges = v.findViewById(R.id.badges);
        }
    }
}
