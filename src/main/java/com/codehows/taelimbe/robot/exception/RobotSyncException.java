package com.codehows.taelimbe.robot.exception;

public class RobotSyncException extends RuntimeException {

    private final int partialCount;

    public RobotSyncException(String message, int partialCount, Throwable cause) {
        super(message, cause);
        this.partialCount = partialCount;
    }

    public int getPartialCount() {
        return partialCount;
    }
}
