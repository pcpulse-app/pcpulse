package com.md.mread;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.ImageView;
import android.widget.TextView;

import java.util.List;

public class AppAdapter extends BaseAdapter {

    private final Context ctx;
    private final List<AppInfo> items;
    private final Prefs prefs;

    public AppAdapter(Context c, List<AppInfo> items) {
        this.ctx = c;
        this.items = items;
        this.prefs = Prefs.get(c);
    }

    @Override
    public int getCount() {
        return items.size();
    }

    @Override
    public AppInfo getItem(int position) {
        return items.get(position);
    }

    @Override
    public long getItemId(int position) {
        return position;
    }

    @Override
    public View getView(int position, View convertView, ViewGroup parent) {
        View v = convertView;
        if (v == null) {
            v = LayoutInflater.from(ctx).inflate(R.layout.item_app, parent, false);
        }
        final AppInfo item = getItem(position);
        ImageView icon = (ImageView) v.findViewById(R.id.appIcon);
        TextView label = (TextView) v.findViewById(R.id.appLabel);
        TextView pkg = (TextView) v.findViewById(R.id.appPkg);
        View check = v.findViewById(R.id.appCheck);

        if (item.icon != null) icon.setImageDrawable(item.icon);
        label.setText(item.label);
        pkg.setText(item.pkg);

        final boolean on = prefs.isSelected(item.pkg);
        check.setBackgroundResource(on ? R.drawable.bg_check_on : R.drawable.bg_check_off);

        return v;
    }
}
