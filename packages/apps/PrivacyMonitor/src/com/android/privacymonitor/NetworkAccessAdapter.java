package com.android.privacymonitor;

import android.privacy.NetworkAccessEvent;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.recyclerview.widget.RecyclerView;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

public class NetworkAccessAdapter extends RecyclerView.Adapter<NetworkAccessAdapter.ViewHolder> {

    private final List<NetworkAccessEvent> mData = new ArrayList<>();
    private final SimpleDateFormat mDateFormat = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault());
    private final boolean mHighlightAd;

    public NetworkAccessAdapter(boolean highlightAd) {
        mHighlightAd = highlightAd;
    }

    public void setData(List<NetworkAccessEvent> data) {
        mData.clear();
        if (data != null) {
            mData.addAll(data);
        }
        notifyDataSetChanged();
    }

    @Override
    public ViewHolder onCreateViewHolder(ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_network_access, parent, false);
        return new ViewHolder(view);
    }

    @Override
    public void onBindViewHolder(ViewHolder holder, int position) {
        NetworkAccessEvent event = mData.get(position);
        holder.tvPackage.setText(event.packageName != null ? event.packageName : String.valueOf(event.uid));

        StringBuilder hostText = new StringBuilder();
        if (event.hostname != null) {
            hostText.append(event.hostname);
        } else if (event.ipAddress != null) {
            hostText.append(event.ipAddress);
            if (event.port > 0) {
                hostText.append(":").append(event.port);
            }
        }
        if (event.isAdDomain && mHighlightAd) {
            hostText.append("  [AD]");
            holder.tvHost.setTextColor(0xFFFF4444);
        } else {
            holder.tvHost.setTextColor(0xFF000000);
        }
        holder.tvHost.setText(hostText.toString());

        holder.tvType.setText(event.eventType == NetworkAccessEvent.EVENT_TYPE_DNS ? "DNS" : "CONNECT");
        holder.tvTime.setText(mDateFormat.format(new Date(event.timestamp)));
    }

    @Override
    public int getItemCount() {
        return mData.size();
    }

    static class ViewHolder extends RecyclerView.ViewHolder {
        final TextView tvPackage;
        final TextView tvHost;
        final TextView tvType;
        final TextView tvTime;

        ViewHolder(View itemView) {
            super(itemView);
            tvPackage = itemView.findViewById(R.id.tv_package);
            tvHost = itemView.findViewById(R.id.tv_host);
            tvType = itemView.findViewById(R.id.tv_type);
            tvTime = itemView.findViewById(R.id.tv_time);
        }
    }
}
