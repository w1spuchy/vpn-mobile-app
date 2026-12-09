package com.example.vpnmobileservice.ui;

import android.content.res.ColorStateList;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.RecyclerView;

import com.example.vpnmobileservice.R;
import com.example.vpnmobileservice.model.VpnServer;
import com.google.android.material.card.MaterialCardView;

import java.util.List;

/**
 * Адаптер списка серверов с отображением выбранной локации, PRO-замка и удаления своих серверов.
 */
public class ServerAdapter extends RecyclerView.Adapter<ServerAdapter.ServerViewHolder> {

    public interface OnServerActionListener {
        void onServerClick(VpnServer server);
        void onDeleteCustomServer(VpnServer server);
    }

    private List<VpnServer> servers;
    private String selectedServerId;
    private boolean hasSubscription;
    private final OnServerActionListener listener;

    public ServerAdapter(
            List<VpnServer> servers,
            String selectedServerId,
            boolean hasSubscription,
            OnServerActionListener listener
    ) {
        this.servers = servers;
        this.selectedServerId = selectedServerId;
        this.hasSubscription = hasSubscription;
        this.listener = listener;
    }

    public void updateData(List<VpnServer> servers, String selectedServerId, boolean hasSubscription) {
        this.servers = servers;
        this.selectedServerId = selectedServerId;
        this.hasSubscription = hasSubscription;
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public ServerViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_server, parent, false);
        return new ServerViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull ServerViewHolder holder, int position) {
        VpnServer server = servers.get(position);
        boolean isSelected = server.getId().equals(selectedServerId);
        holder.bind(server, isSelected, hasSubscription, listener);
    }

    @Override
    public int getItemCount() {
        return servers.size();
    }

    static class ServerViewHolder extends RecyclerView.ViewHolder {

        private final MaterialCardView card;
        private final TextView tvName;
        private final TextView tvSubtitle;
        private final TextView tvBadge;
        private final ImageView ivStateIcon;
        private final ImageButton btnDeleteCustom;

        ServerViewHolder(@NonNull View itemView) {
            super(itemView);
            card = itemView.findViewById(R.id.cardServerItem);
            tvName = itemView.findViewById(R.id.tvItemServerName);
            tvSubtitle = itemView.findViewById(R.id.tvItemServerSubtitle);
            tvBadge = itemView.findViewById(R.id.tvItemServerBadge);
            ivStateIcon = itemView.findViewById(R.id.ivServerStateIcon);
            btnDeleteCustom = itemView.findViewById(R.id.btnDeleteCustom);
        }

        void bind(
                VpnServer server,
                boolean isSelected,
                boolean hasSubscription,
                OnServerActionListener listener
        ) {
            tvName.setText(server.getName());
            tvSubtitle.setText(server.getSubtitle());

            int strokeColor = ContextCompat.getColor(
                    itemView.getContext(),
                    isSelected ? R.color.vpn_accent : R.color.vpn_stroke
            );
            card.setStrokeColor(strokeColor);
            card.setStrokeWidth(isSelected ? 4 : 2);

            if (server.isPaid()) {
                tvBadge.setText(R.string.badge_pro);
                tvBadge.setTextColor(ContextCompat.getColor(itemView.getContext(), R.color.badge_paid_text));
                tvBadge.getBackground().setTint(
                        ContextCompat.getColor(itemView.getContext(), R.color.badge_paid_bg));
            } else if (server.isCustom()) {
                tvBadge.setText(R.string.badge_custom);
                tvBadge.setTextColor(ContextCompat.getColor(itemView.getContext(), R.color.badge_custom_text));
                tvBadge.getBackground().setTint(
                        ContextCompat.getColor(itemView.getContext(), R.color.badge_custom_bg));
            } else {
                tvBadge.setText(R.string.badge_free);
                tvBadge.setTextColor(ContextCompat.getColor(itemView.getContext(), R.color.badge_free_text));
                tvBadge.getBackground().setTint(
                        ContextCompat.getColor(itemView.getContext(), R.color.badge_free_bg));
            }

            if (server.isPaid() && !hasSubscription) {
                ivStateIcon.setVisibility(View.VISIBLE);
                ivStateIcon.setImageResource(R.drawable.ic_lock);
                ivStateIcon.setImageTintList(ColorStateList.valueOf(
                        ContextCompat.getColor(itemView.getContext(), R.color.badge_paid_text)));
            } else if (isSelected) {
                ivStateIcon.setVisibility(View.VISIBLE);
                ivStateIcon.setImageResource(R.drawable.ic_check);
                ivStateIcon.setImageTintList(ColorStateList.valueOf(
                        ContextCompat.getColor(itemView.getContext(), R.color.vpn_accent)));
            } else {
                ivStateIcon.setVisibility(View.INVISIBLE);
            }

            if (server.isCustom()) {
                btnDeleteCustom.setVisibility(View.VISIBLE);
                btnDeleteCustom.setOnClickListener(v -> listener.onDeleteCustomServer(server));
            } else {
                btnDeleteCustom.setVisibility(View.GONE);
            }

            card.setOnClickListener(v -> listener.onServerClick(server));
        }
    }
}
