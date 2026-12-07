package com.game.buildingstory.service;

public record ActionResult(boolean succeeded, String message) {
    public static ActionResult success(String message) { return new ActionResult(true, message); }
    public static ActionResult failure(String message) { return new ActionResult(false, message); }
}
