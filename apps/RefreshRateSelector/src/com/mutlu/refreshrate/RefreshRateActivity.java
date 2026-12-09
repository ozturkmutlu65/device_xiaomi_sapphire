package com.mutlu.refreshrate;

import android.app.Activity;
import android.os.Bundle;
import android.widget.RadioButton;
import android.widget.RadioGroup;
import android.widget.TextView;
import android.widget.Toast;

public class RefreshRateActivity extends Activity {
    private RadioGroup mGroup;
    private boolean mUpdating;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_refresh_rate);
        mGroup = findViewById(R.id.rate_group);
        TextView note = findViewById(R.id.note);
        note.setText(R.string.rate_90_note);

        mGroup.setOnCheckedChangeListener((group, checkedId) -> {
            if (mUpdating) {
                return;
            }
            int hz = hzFor(checkedId);
            if (hz != 0 && !RefreshRate.set(this, hz)) {
                Toast.makeText(this, R.string.write_failed, Toast.LENGTH_SHORT).show();
                refresh();
            }
        });
    }

    @Override
    protected void onResume() {
        super.onResume();
        refresh();
    }

    private void refresh() {
        mUpdating = true;
        int checked;
        switch (RefreshRate.get(this)) {
            case 60:
                checked = R.id.rate_60;
                break;
            case 90:
                checked = R.id.rate_90;
                break;
            default:
                checked = R.id.rate_120;
                break;
        }
        ((RadioButton) findViewById(checked)).setChecked(true);
        mUpdating = false;
    }

    private static int hzFor(int id) {
        if (id == R.id.rate_60) return 60;
        if (id == R.id.rate_90) return 90;
        if (id == R.id.rate_120) return 120;
        return 0;
    }
}
