package com.android.privacymonitor;

import android.privacy.PrivacyAccessEvent;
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

public class PrivacyAccessAdapter extends RecyclerView.Adapter<PrivacyAccessAdapter.ViewHolder> {

    private final List<PrivacyAccessEvent> mData = new ArrayList<>();
    private final SimpleDateFormat mDateFormat = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault());

    public void setData(List<PrivacyAccessEvent> data) {
        mData.clear();
        if (data != null) {
            mData.addAll(data);
        }
        notifyDataSetChanged();
    }

    @Override
    public ViewHolder onCreateViewHolder(ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_privacy_access, parent, false);
        return new ViewHolder(view);
    }

    @Override
    public void onBindViewHolder(ViewHolder holder, int position) {
        PrivacyAccessEvent event = mData.get(position);
        holder.tvPackage.setText(event.packageName != null ? event.packageName : String.valueOf(event.uid));
        holder.tvApi.setText(event.apiName);
        holder.tvTime.setText(mDateFormat.format(new Date(event.timestamp)));
        if (event.callStack != null && !event.callStack.isEmpty()) {
            holder.tvStack.setText(event.callStack);
            holder.tvStack.setVisibility(View.GONE);
        } else {
            holder.tvStack.setVisibility(View.GONE);
        }

        holder.itemView.setOnClickListener(v -> {
            if (holder.tvStack.getVisibility() == View.GONE && event.callStack != null) {
                holder.tvStack.setVisibility(View.VISIBLE);
            } else {
                holder.tvStack.setVisibility(View.GONE);
            }
        });
    }

    @Override
    public int getItemCount() {
        return mData.size();
    }

    static class ViewHolder extends RecyclerView.ViewHolder {
        final TextView tvPackage;
        final TextView tvApi;
        final TextView tvTime;
        final TextView tvStack;

        ViewHolder(View itemView) {
            super(itemView);
            tvPackage = itemView.findViewById(R.id.tv_package);
            tvApi = itemView.findViewById(R.id.tv_api);
            tvTime = itemView.findViewById(R.id.tv_time);
            tvStack = itemView.findViewById(R.id.tv_stack);
        }
    }
}
