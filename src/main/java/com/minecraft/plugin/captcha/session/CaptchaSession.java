package com.minecraft.plugin.captcha.session;

import org.bukkit.inventory.Inventory;

public class CaptchaSession {
    private String targetColor;
    private final int requiredAttempts, maxAttempts;
    private Inventory gui;
    private int correctAttempts, totalAttempts;

    public CaptchaSession(String targetColor, int requiredAttempts, int maxAttempts, Inventory gui) {
        this.targetColor = targetColor;
        this.requiredAttempts = requiredAttempts;
        this.maxAttempts = maxAttempts;
        this.gui = gui;
    }

    public String getTargetColor() { return targetColor; }
    public void setTargetColor(String targetColor) { this.targetColor = targetColor; }

    public Inventory getGui() { return gui; }
    public void setGui(Inventory gui) { this.gui = gui; }

    public void incrementAttempts(boolean correct) {
        totalAttempts++;
        if (correct) correctAttempts++;
    }

    public boolean isComplete() {
        return correctAttempts >= requiredAttempts;
    }

    public boolean hasFailed() {
        return totalAttempts - correctAttempts >= maxAttempts;
    }
}
