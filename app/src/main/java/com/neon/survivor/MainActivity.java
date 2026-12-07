package com.neon.survivor;

import android.app.Activity;
import android.os.Build;
import android.os.Bundle;
import android.view.View;
import android.view.WindowManager;
import android.widget.FrameLayout;

public class MainActivity extends Activity implements HubView.Launcher {
    private FrameLayout root;
    private GameScreen current;
    private boolean resumed = false;
    private boolean inHub = true;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        Store.init(this);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        if (Build.VERSION.SDK_INT >= 28) {
            WindowManager.LayoutParams lp = getWindow().getAttributes();
            lp.layoutInDisplayCutoutMode =
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES;
            getWindow().setAttributes(lp);
        }
        root = new FrameLayout(this);
        setContentView(root);
        hideBars();
        showHub();
    }

    private void swap(GameScreen next) {
        if (current != null) current.onPauseGame();
        root.removeAllViews();
        current = next;
        root.addView((View) next);
        if (resumed) current.onResumeGame();
    }

    private void showHub() {
        inHub = true;
        swap(new HubView(this, this));
    }

    @Override
    public void launch(int id) {
        GameScreen g;
        switch (id) {
            case 0:
                g = new GameView(this);
                break;
            case 1:
                g = new FootballView(this);
                break;
            case 2:
                g = new CityView(this);
                break;
            case 3:
                g = new Merge2048View(this);
                break;
            case 4:
                g = new SnakeView(this);
                break;
            case 5:
                g = new SpaceView(this);
                break;
            default:
                g = new HopView(this);
                break;
        }
        inHub = false;
        swap(g);
    }

    @SuppressWarnings("deprecation")
    private void hideBars() {
        getWindow().getDecorView().setSystemUiVisibility(
                View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                        | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
                        | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                        | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                        | View.SYSTEM_UI_FLAG_FULLSCREEN
                        | View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY);
    }

    @Override
    public void onWindowFocusChanged(boolean hasFocus) {
        super.onWindowFocusChanged(hasFocus);
        if (hasFocus) hideBars();
    }

    @Override
    protected void onResume() {
        super.onResume();
        resumed = true;
        if (current != null) current.onResumeGame();
    }

    @Override
    protected void onPause() {
        resumed = false;
        if (current != null) current.onPauseGame();
        super.onPause();
    }

    @Override
    @SuppressWarnings("deprecation")
    public void onBackPressed() {
        if (current != null && current.handleBack()) return;
        if (!inHub) {
            showHub();
        } else {
            super.onBackPressed();
        }
    }
}
