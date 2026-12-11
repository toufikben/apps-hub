package com.anydesk.anydesk;

import android.app.Activity;
import android.os.Bundle;
import android.widget.TextView;

public class FakeRatActivity extends Activity {
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        TextView tv = new TextView(this);
        tv.setText("FAKE RAT (test package) - foreground screen\nNot AnyDesk software");
        tv.setTextSize(20);
        setContentView(tv);
    }
}
