package com.neon.survivor;

public interface GameScreen {
    void onResumeGame();

    void onPauseGame();

    boolean handleBack();
}
