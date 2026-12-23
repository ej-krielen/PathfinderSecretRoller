package nl.rekijan.pathfindersecretroller.feature.profile;

import static nl.rekijan.pathfindersecretroller.app.AppConstants.ROLE_GM;

import android.content.res.ColorStateList;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.color.MaterialColors;

import java.util.ArrayList;
import java.util.List;

import nl.rekijan.pathfindersecretroller.R;
import nl.rekijan.pathfindersecretroller.core.data.ProfileStore;
import nl.rekijan.pathfindersecretroller.core.model.ProfileModel;

/**
 * Shows the profiles on the start screen as cards: name, role, and for a GM profile with a
 * running session a green lamp with the code. Tapping a card opens the profile; the button on the
 * right opens its options.
 *
 * @author Erik-Jan Krielen rekijan.apps@gmail.com
 * @since 13-10-2026
 */
public class ProfileAdapter extends RecyclerView.Adapter<ProfileAdapter.ViewHolder> {
    ////////////////////////////////////////////////////////////////////////////////////////////////
    /// Callback interface
    ////////////////////////////////////////////////////////////////////////////////////////////////
    public interface Listener {
        void onOpen(@NonNull ProfileModel profile);

        void onOptions(@NonNull ProfileModel profile, @NonNull View anchor);
    }

    ////////////////////////////////////////////////////////////////////////////////////////////////
    /// Members
    ////////////////////////////////////////////////////////////////////////////////////////////////
    private final List<ProfileModel> mProfiles = new ArrayList<>();
    private final ProfileStore mStore;
    private final Listener mListener;

    ////////////////////////////////////////////////////////////////////////////////////////////////
    /// Constructor
    ////////////////////////////////////////////////////////////////////////////////////////////////
    public ProfileAdapter(@NonNull ProfileStore store, @NonNull Listener listener) {
        mStore = store;
        mListener = listener;
    }

    ////////////////////////////////////////////////////////////////////////////////////////////////
    /// Methods
    ////////////////////////////////////////////////////////////////////////////////////////////////
    /** Shows a copy of the given list; the list is small, so a full redraw is fine. */
    public void setProfiles(@NonNull List<ProfileModel> profiles) {
        mProfiles.clear();
        mProfiles.addAll(profiles);
        notifyDataSetChanged();
    }

    ////////////////////////////////////////////////////////////////////////////////////////////////
    /// Override methods
    ////////////////////////////////////////////////////////////////////////////////////////////////
    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_profile, parent, false);
        return new ViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        ProfileModel profile = mProfiles.get(position);
        boolean isGm = ROLE_GM.equals(profile.getRole());

        holder.name.setText(profile.getName());
        holder.role.setText(isGm ? R.string.nav_role_gm : R.string.nav_role_player);

        String sessionCode = isGm ? mStore.getSessionCode(profile.getId()) : null;
        boolean hasSession = sessionCode != null;
        holder.lamp.setVisibility(hasSession ? View.VISIBLE : View.GONE);
        holder.session.setVisibility(hasSession ? View.VISIBLE : View.GONE);
        if (hasSession) {
            holder.lamp.setBackgroundTintList(ColorStateList.valueOf(
                    MaterialColors.getColor(holder.lamp, R.attr.srColorSessionOnline)));
            holder.session.setText(holder.itemView.getContext().getString(R.string.profile_session_active, sessionCode));
        }

        holder.itemView.setOnClickListener(v -> mListener.onOpen(profile));
        holder.options.setOnClickListener(v -> mListener.onOptions(profile, v));
    }

    @Override
    public int getItemCount() {
        return mProfiles.size();
    }

    ////////////////////////////////////////////////////////////////////////////////////////////////
    /// View holder
    ////////////////////////////////////////////////////////////////////////////////////////////////
    static class ViewHolder extends RecyclerView.ViewHolder {
        final TextView name;
        final TextView role;
        final View lamp;
        final TextView session;
        final View options;

        ViewHolder(@NonNull View itemView) {
            super(itemView);
            name = itemView.findViewById(R.id.profile_name_textView);
            role = itemView.findViewById(R.id.profile_role_textView);
            lamp = itemView.findViewById(R.id.profile_session_lamp);
            session = itemView.findViewById(R.id.profile_session_textView);
            options = itemView.findViewById(R.id.profile_options_button);
        }
    }
}
