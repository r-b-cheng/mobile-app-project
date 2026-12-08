package com.example.cloudprobe;

import android.app.Activity;
import android.os.Bundle;
import android.graphics.Color;
import android.view.Gravity;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;

public class MainActivity extends Activity {
    private int count;
    private TextView counter;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        count = state == null ? 0 : state.getInt("count");
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setGravity(Gravity.CENTER);
        root.setPadding(32, 32, 32, 32);
        root.setBackgroundColor(Color.WHITE);

        TextView title = new TextView(this);
        title.setText("Cloud Android Probe");
        title.setTextSize(22);
        title.setTextColor(Color.BLACK);
        root.addView(title);

        counter = new TextView(this);
        counter.setTextSize(28);
        counter.setTextColor(Color.BLACK);
        root.addView(counter);
        render();

        Button increment = new Button(this);
        increment.setAllCaps(false);
        increment.setText("Increment");
        increment.setOnClickListener(view -> {
            count++;
            render();
        });
        root.addView(increment);
        setContentView(root);
    }

    private void render() {
        counter.setText("Count: " + count);
    }

    @Override
    protected void onSaveInstanceState(Bundle state) {
        super.onSaveInstanceState(state);
        state.putInt("count", count);
    }
}
