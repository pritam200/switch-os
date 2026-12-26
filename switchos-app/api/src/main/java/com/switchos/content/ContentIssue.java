package com.switchos.content;

public record ContentIssue(Level level, String where, String message) {

    public enum Level { ERROR, WARNING }

    public static ContentIssue error(String where, String message) {
        return new ContentIssue(Level.ERROR, where, message);
    }

    public static ContentIssue warning(String where, String message) {
        return new ContentIssue(Level.WARNING, where, message);
    }

    @Override
    public String toString() {
        return level + " " + where + ": " + message;
    }
}
